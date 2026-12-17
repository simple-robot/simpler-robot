/*
 *     Copyright (c) 2022-2026. ForteScarlet.
 *
 *     Project    https://github.com/simple-robot/simpler-robot
 *     Email      ForteScarlet@163.com
 *
 *     This file is part of the Simple Robot Library (Alias: simple-robot, simbot, etc.).
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU Lesser General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     Lesser GNU General Public License for more details.
 *
 *     You should have received a copy of the Lesser GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 */

package love.forte.simbot.qguild.stdlib.internal

import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.websocket.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.utils.io.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import love.forte.simbot.common.atomic.AtomicLong
import love.forte.simbot.common.atomic.atomic
import love.forte.simbot.common.collection.ConcurrentQueue
import love.forte.simbot.common.collection.ExperimentalSimbotCollectionApi
import love.forte.simbot.common.collection.createConcurrentQueue
import love.forte.simbot.common.function.invokeWith
import love.forte.simbot.common.stageloop.loop
import love.forte.simbot.common.utils.runCatchingCancellable
import love.forte.simbot.common.weak.WeakRef
import love.forte.simbot.common.weak.weakRef
import love.forte.simbot.logger.Logger
import love.forte.simbot.logger.LoggerFactory
import love.forte.simbot.logger.isDebugEnabled
import love.forte.simbot.qguild.QQGuildApiException
import love.forte.simbot.qguild.QQGuildResultSerializationException
import love.forte.simbot.qguild.api.GatewayApis
import love.forte.simbot.qguild.api.GatewayInfo
import love.forte.simbot.qguild.api.app.AppAccessToken
import love.forte.simbot.qguild.api.app.GetAppAccessTokenApi
import love.forte.simbot.qguild.api.requestData
import love.forte.simbot.qguild.api.user.GetBotInfoApi
import love.forte.simbot.qguild.ed25519.*
import love.forte.simbot.qguild.ed25519.annotations.InternalEd25519Api
import love.forte.simbot.qguild.event.*
import love.forte.simbot.qguild.model.User
import love.forte.simbot.qguild.stdlib.*
import love.forte.simbot.qguild.stdlib.DisposableHandle
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource


/**
 * implementation for [Bot].
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class, InternalEd25519Api::class)
internal class BotImpl(
    override val ticket: Bot.Ticket,
    override val configuration: BotConfiguration,
) : Bot {
    internal val logger = LoggerFactory.getLogger("love.forte.simbot.qguild.bot.${ticket.appId}")

    override val coroutineContext: CoroutineContext
    private val job: CompletableJob

    init {
        configCheck()

        val configContext = configuration.coroutineContext
        job = SupervisorJob(configContext[Job])
        coroutineContext = configContext.minusKey(Job) + job + CoroutineName("QGBot.${ticket.appId}")
    }

    private fun configCheck() {
        if (configuration.intents.value == 0) {
            logger.warn("Bot(appId={}) intents value is ZERO", ticket.appId)
        }

        checkTicketSecret()
    }

    private fun checkTicketSecret() {
        if (ticket.secret.isEmpty()) {
            logger.error(
                "The `ticket.secret` is empty. " +
                    "Since v4.0.0-beta6, the authentication logic within component " +
                    "has been migrated to new logic that requires the use of `secret`. " +
                    "If you do not configure the `ticket.secret`, " +
                    "it will most likely fail to start and throw an exception. " +
                    "See also: https://github.com/simple-robot/simbot-component-qq-guild/pull/163"
            )
        }
    }

    private lateinit var _ed25519PrivateKey: Ed25519PrivateKey
    private lateinit var _ed25519PublicKey: Ed25519PublicKey

    private val ed25519KeyPair: Deferred<Ed25519KeyPair> = async(start = CoroutineStart.LAZY) {
        genEd25519Keypair(ticket.secret.paddingEd25519Seed().toByteArray())
            .also { (val privateKey, val publicKey) ->
                _ed25519PrivateKey = privateKey
                _ed25519PublicKey = publicKey
            }
    }

    private suspend fun ed25519PrivateKey() =
        if (::_ed25519PrivateKey.isInitialized) {
            _ed25519PrivateKey
        } else {
            ed25519KeyPair.await().privateKey
        }

    private suspend fun ed25519PublicKey() =
        if (::_ed25519PublicKey.isInitialized) {
            _ed25519PublicKey
        } else {
            ed25519KeyPair.await().publicKey
        }

    internal val eventDecoder = Signal.Dispatch.dispatchJson {
        isLenient = true
        ignoreUnknownKeys = true
    }

    private val wsClient: HttpClient? = configuration.let {
        if (it.disableWs) return@let null

        val wsClientEngine = it.wsClientEngine
        val wsClientEngineFactory = it.wsClientEngineFactory

        when {
            wsClientEngine != null -> HttpClient(wsClientEngine) {
                configWsHttpClient()
            }

            wsClientEngineFactory != null -> HttpClient(wsClientEngineFactory) {
                configWsHttpClient()
            }

            else -> HttpClient {
                configWsHttpClient()
            }
        }
    }

    private fun HttpClientConfig<*>.configWsHttpClient() {
        WebSockets {
        }
    }

    override val apiClient: HttpClient = configuration.let {
        val apiClientEngine = it.apiClientEngine
        val apiClientEngineFactory = it.apiClientEngineFactory

        when {
            apiClientEngine != null -> HttpClient(apiClientEngine) {
                configApiHttpClient()
            }

            apiClientEngineFactory != null -> HttpClient(apiClientEngineFactory) {
                configApiHttpClient()
            }

            else -> HttpClient {
                configApiHttpClient()
            }
        }
    }

    private fun HttpClientConfig<*>.configApiHttpClient() {
        install(ContentNegotiation) {
            json(configuration.apiDecoder)
        }

        val apiHttpRequestTimeoutMillis = configuration.apiHttpRequestTimeoutMillis
        val apiHttpConnectTimeoutMillis = configuration.apiHttpConnectTimeoutMillis
        val apiHttpSocketTimeoutMillis = configuration.apiHttpSocketTimeoutMillis

        if (apiHttpRequestTimeoutMillis != null ||
            apiHttpConnectTimeoutMillis != null ||
            apiHttpSocketTimeoutMillis != null
        ) {
            install(HttpTimeout) {
                apiHttpRequestTimeoutMillis?.also { requestTimeoutMillis = it }
                apiHttpConnectTimeoutMillis?.also { connectTimeoutMillis = it }
                apiHttpSocketTimeoutMillis?.also { socketTimeoutMillis = it }
            }
        }

        configuration.apiClientAdditionalConfiguration.invokeWith(this)
    }

    /**
     * 令牌与有其效期。
     * 同时发布它们避免刷新时读到另一份令牌的到期时间。
     */
    private class Token(val value: String, val lifetime: Duration) {
        private val received = TimeSource.Monotonic.markNow()
        val remaining get() = lifetime - received.elapsedNow()
    }

    @Volatile
    private var currentToken: Token? = null

    override val accessToken: String
        get() = currentToken?.takeIf { it.remaining.isPositive() }?.value.orEmpty()

    override val apiServer: Url = configuration.serverUrl

    @Deprecated("Use qqBotToken", replaceWith = ReplaceWith("qqBotToken"))
    internal val botToken = "Bot ${ticket.appId}.${ticket.token}"

    internal val qqBotToken
        get() = "QQBot $accessToken"

    override val shard: Shard = configuration.shard
    override val apiDecoder: Json = configuration.apiDecoder

    internal val processorQueue: ConcurrentQueue<EventProcessor> = createConcurrentQueue()
    internal val preProcessorQueue: ConcurrentQueue<EventProcessor> = createConcurrentQueue()

    override fun subscribe(sequence: SubscribeSequence, processor: EventProcessor): DisposableHandle {
        return when (sequence) {
            SubscribeSequence.PRE -> {
                preProcessorQueue.add(processor)
                DisposableHandleImpl(preProcessorQueue, processor)
            }

            SubscribeSequence.NORMAL -> {
                processorQueue.add(processor)
                DisposableHandleImpl(processorQueue, processor)
            }
        }
    }

    private class DisposableHandleImpl(queue: ConcurrentQueue<EventProcessor>, subject: EventProcessor) :
        DisposableHandle {

        @Suppress("unused")
        private val disposed = atomic(false) // 0

        @Volatile
        private var queueRef: WeakRef<ConcurrentQueue<EventProcessor>>? = weakRef(queue)

        @Volatile
        private var subjectRef: WeakRef<EventProcessor>? = weakRef(subject)

        override fun dispose() {
            if (!disposed.compareAndSet(expect = false, value = true)) {
                return
            }

            val queue = queueRef?.let { ref ->
                ref.value.also {
                    ref.clear()
                    queueRef = null
                }
            }
            val subject = subjectRef?.let { ref ->
                ref.value.also {
                    ref.clear()
                    subjectRef = null
                }
            }

            if (queue == null || subject == null) {
                return
            }

            queue.remove(subject)
        }

        private companion object
    }

    /**
     * 用于 [start] 或内部重新连接的锁。
     */
    internal val startLock = Mutex()

    @Volatile
    private var stageLoopJob: Job? = null

    @Volatile
    private var flushAccessTokenJob: Job? = null

    private val clientLock = Mutex()

    @Volatile
    private var _client: ClientImpl? = null
    override val client: Bot.Client? get() = _client

    internal suspend inline fun updateClient(new: ClientImpl?) {
        clientLock.withLock {
            _client?.cancel()
            _client = new
        }
    }

    override suspend fun start() {
        start0 { requestData(GatewayApis.Normal) }
    }

    override suspend fun start(gateway: GatewayInfo) {
        start0 { gateway }
    }

    private suspend fun start0(gatewayFactory: suspend () -> GatewayInfo) {
        startLock.withLock {
            stageLoopJob?.cancel()
            stageLoopJob = null

            job.ensureActive()
            if (flushAccessTokenJob?.isActive != true || accessToken.isEmpty()) {
                flushAccessTokenJob?.cancelAndJoin()
                logger.debug("Initializing flush accessToken job")
                flushAccessTokenJob = initFlushAccessTokenJob()
            }

            if (wsClient != null) {
                val gateway = gatewayFactory()

                logger.debug("Request gateway {} by shard {}", gateway, shard)

                this.stageLoopJob = launchWsLoop(wsClient, gateway)
            } else {
                logger.debug("WsClient is null, will not connect to ws server.")
            }
        }
    }

    private suspend fun launchWsLoop(wsClient: HttpClient, gateway: GatewayInfo): Job {
        val state = Connect(this, shard, gateway, wsClient)

        logger.debug("Create state loop {}", state)

        var st: State? = state
        do {
            logger.debug("Current state: {}", st)
            st = st?.invoke()
        } while (st != null && st !is ReceiveEvent)

        if (st == null) {
            // 当前状态为空且尚未进入事件接收状态
            error("The current state is null and not yet in the event receiving state")
        }

        val stageLoopJob: Job = launch {
            st.loop()
        }

        stageLoopJob.invokeOnCompletion { reason ->
            reason?.also {
                logger.debug("StageLoopJob is on completion: {}", it.message, it)
            }
        }

        return stageLoopJob
    }

    private suspend fun initFlushAccessTokenJob(): Job {
        val api = GetAppAccessTokenApi.create(ticket.appId, ticket.secret)

        // 首次获取失败时让 start 直接报告错误。
        val initial = refreshAccessToken(api)
        return launch {
            var token = initial
            var backoff = 1.seconds
            var wait = token.lifetime * 0.9
            while (isActive) {
                delay(wait)
                try {
                    token = refreshAccessToken(api)
                    backoff = 1.seconds
                    wait = token.lifetime * 0.9
                } catch (failure: Exception) {
                    // 单次请求超时也可能抛出取消异常，仅在刷新任务本身取消时退出。
                    ensureActive()
                    val status = (failure as? QQGuildApiException)?.value
                    if (status == 401 || status == 403) {
                        currentToken = null
                        logger.error("Access token refresh rejected (HTTP {}). Check app credentials.", status, failure)
                        return@launch
                    }

                    // 到期前最晚在过期时重试，到期后继续退避以免空转。
                    val remaining = token.remaining
                    val retry = backoff * Random.nextDouble(0.5, 1.0)
                    wait = if (remaining.isPositive()) minOf(remaining, retry) else retry
                    backoff = minOf(backoff * 2, 60.seconds)
                    logger.warn("Access token refresh failed, retrying in {}", wait, failure)
                }
            }
        }
    }

    private suspend fun refreshAccessToken(api: GetAppAccessTokenApi): Token {
        val result = getNewAccessToken(api)
        currentCoroutineContext().ensureActive()
        job.ensureActive()
        check(result.expiresIn > 0 && result.accessToken.isNotBlank()) { "Invalid access token response" }
        return Token(result.accessToken, result.expiresIn.seconds).also { currentToken = it }
    }

    private suspend fun getNewAccessToken(api: GetAppAccessTokenApi): AppAccessToken =
        runCatchingCancellable {
            api.requestData(
                client = apiClient,
                token = null,
                server = null,
                appId = null
            )
        }.getOrElse { err ->
            when (err) {
                is SerializationException, is QQGuildResultSerializationException -> {
                    if (err is QQGuildApiException && err.value !in 200..299) throw err
                    var message = "Deserialize the result of GetAppAccessToken API failed."
                    if (ticket.secret.isEmpty()) {
                        message += " Did you forget to configure `ticket.secret`? It's required!"
                    }
                    throw IllegalStateException(message, err)
                }

                else -> throw err
            }
        }

    @Suppress("ReturnCount")
    @OptIn(InternalEd25519Api::class)
    override suspend fun emitEvent(
        payload: String,
        options: EmitEventOptions?,
    ): EmitResult {
        // CODE	名称	客户端行为	描述
        //  0	Dispatch	Receive	服务端进行消息推送
        //  13	回调地址验证	Receive	开放平台对机器人服务端进行验证
        logger.debug("Emit raw event with payload: {}", payload)

        suspend fun verifyIfNecessary() {
            val (signatureEd25519, signatureTimestamp) = options?.ed25519SignatureVerification ?: return
            logger.debug("`ed25519SignatureVerification` exists, verity the payload")

            val signatureBytes = signatureEd25519.hexToByteArray()

            check(Ed25519KeyPair.CRYPTO_SIGN_BYTES == signatureBytes.size) {
                "Invalid signature hex size, " +
                    "expect ${Ed25519KeyPair.CRYPTO_SIGN_BYTES}, " +
                    "actual ${signatureBytes.size}"
            }

            val and: UByte = signatureBytes[63].toUByte().and(224u)

            check(and == 0u.toUByte()) {
                "Invalid signature hex, " +
                    "expect signatureBytes[63] && 224 == 0, " +
                    "actual $and (0x${and.toHexString()})"
            }

            val msg = "$signatureTimestamp$payload"

            check(ed25519PublicKey().verify(signature = Signature(signatureBytes), data = msg.toByteArray())) {
                "Ed25519 verify failed"
            }
        }

        suspend fun signatureIfNecessary(verify: Signal.CallbackVerify): EmitResult {
            val (plainToken, eventTs) = verify.data
            val msg = "$eventTs$plainToken"

            val signature = ed25519PrivateKey().sign(msg.toByteArray())

            val verified = Signal.CallbackVerify.Verified(
                plainToken,
                signature.data.toHexString()
            )

            return EmitResult.Verified(verified)
        }

        // Verify payload
        verifyIfNecessary()

        val json = eventDecoder.parseToJsonElement(payload)

        when (val opcode = json.getOpcode()) {
            null -> {
                if (options?.ignoreMissingOpcode == true) return EmitResult.Nothing

                throw IllegalArgumentException("Required attribute `$.op` is missing")
            }

            Opcodes.Dispatch -> {
                val serializer = resolveDispatchSerializer(
                    json = json.jsonObject,
                    allowNameMissing = true
                )

                val dispatch = if (serializer != null) {
                    eventDecoder.decodeFromJsonElement(serializer, json)
                } else {
                    // Unknown
                    val disSeq = -1L
                    val id = json.tryGetId()

                    Signal.Dispatch.Unknown(id, disSeq, json, payload).also {
                        val t =
                            kotlin.runCatching {
                                json.jsonObject[Signal.Dispatch.DISPATCH_CLASS_DISCRIMINATOR]
                                    ?.jsonPrimitive
                                    ?.content
                            }.getOrNull()

                        logger.warn("Unknown event type {}, decode it as Unknown event: {}", t, it)
                    }
                }

                emitEvent(dispatch, payload)
                return EmitResult.Dispatched
            }

            Opcodes.CallbackVerify -> {
                val verify = eventDecoder.decodeFromJsonElement(Signal.CallbackVerify.serializer(), json)
                logger.debug("On Signal.CallbackVerify: {}", verify)
                return signatureIfNecessary(verify)
            }

            else -> {
                if (options?.ignoreUnknownOpcode == true) return EmitResult.Nothing

                throw IllegalArgumentException("Unknown opcode: $opcode, emitEvent can only support opcode in [0, 13]")
            }
        }
    }

    override fun cancel(reason: Throwable?) {
        if (!job.isActive) return

        job.cancel(reason?.let { CancellationException(it.message, it) })
    }

    override suspend fun join() {
        job.join()
    }


    internal inner class ClientImpl(
        val readyData: Ready.Data,
        val sessionInfo: SessionInfo,
        val wsSession: DefaultClientWebSocketSession,
    ) : Bot.Client {
        override val seq: Long get() = sessionInfo.seq.value
        override val isActive: Boolean get() = wsSession.isActive

        suspend fun cancelAndJoin(reason: Throwable? = null) {
            val cancel = reason?.let { CancellationException(it.message, it) }
            val sessionJob = wsSession.coroutineContext[Job]!!
            sessionJob.cancel(cancel)
            sessionJob.join()
        }

        fun cancel(reason: Throwable? = null) {
            val cancel = reason?.let { CancellationException(it.message, it) }
            val sessionJob = wsSession.coroutineContext[Job]!!
            sessionJob.cancel(cancel)
        }

        override fun toString(): String {
            return "ClientImpl(shard=$shard, session=$readyData, seq=$seq)"
        }
    }

    // // self api

    override suspend fun me(): User {
        return GetBotInfoApi.requestDataBy(this)
    }

}


internal class AtomicLongRef(initValue: Long = 0) {
    private val atomicValue: AtomicLong = atomic(initValue)
    var value: Long
        get() = atomicValue.value
        set(value) {
            atomicValue.value = value
        }

    fun updateAndGet(function: (Long) -> Long): Long {
        while (true) {
            val current = value
            val new = function(current)
            if (atomicValue.compareAndSet(current, new)) {
                return new
            }
        }
    }
}

internal data class SessionInfo(
    val session: DefaultClientWebSocketSession,
    val seq: AtomicLongRef,
    val heartbeatJob: Job,
    val logger: Logger,
    val readyData: Ready.Data,
)

@OptIn(ExperimentalSimbotCollectionApi::class)
internal suspend fun BotImpl.emitEvent(dispatch: Signal.Dispatch, raw: String) {
    logger.debug("Emit event {} from raw {}", dispatch, raw)
    // 先顺序地使用 preProcessor 处理
    preProcessorQueue.forEach { processor ->
        runCatching {
            processor.doInvoke(dispatch, raw)
        }.onFailure { e ->
            if (logger.isDebugEnabled) {
                logger.debug(
                    "Event pre-precess failure. raw: {}, event: {}",
                    raw,
                    dispatch
                )
            }
            logger.error("Event pre-precess failure.", e)
        }
    }

    // 然后异步地正常处理
    // TODO 同步异步 configurable?
    // bot launch or session launch?
    launch {
        processorQueue.forEach { processor ->
            runCatchingCancellable {
                processor.doInvoke(dispatch, raw)
            }.onFailure { e ->
                if (logger.isDebugEnabled) {
                    logger.debug(
                        "Event precess failure. raw: {}, event: {}",
                        raw,
                        dispatch
                    )
                }
                logger.error("Event precess failure.", e)
            }
        }
    }
}
