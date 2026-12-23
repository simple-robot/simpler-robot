/*
 *     Copyright (c) 2023-2026. ForteScarlet.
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

package love.forte.simbot.kook.stdlib.internal

import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import love.forte.simbot.common.collection.ConcurrentQueue
import love.forte.simbot.common.collection.ExperimentalSimbotCollectionApi
import love.forte.simbot.common.collection.createConcurrentQueue
import love.forte.simbot.kook.api.ApiRateLimitException
import love.forte.simbot.kook.api.ApiResponseException
import love.forte.simbot.kook.api.user.GetMeApi
import love.forte.simbot.kook.api.user.Me
import love.forte.simbot.kook.api.user.OfflineApi
import love.forte.simbot.kook.event.Signal
import love.forte.simbot.kook.stdlib.*
import love.forte.simbot.logger.LoggerFactory
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class)
internal class BotImpl(
    override val ticket: Ticket,
    override val configuration: BotConfiguration
) : Bot {
    private val botLogger = LoggerFactory.getLogger("love.forte.simbot.kook.bot.${ticket.clientId}")
    internal val eventLogger = LoggerFactory.getLogger("love.forte.simbot.kook.event.${ticket.clientId}")

    // TODO 异常处理器?

    internal val authorization: String = "${ticket.type.prefix} ${ticket.token}"

    private val queueMap = ActualEnumMap.create<SubscribeSequence, ConcurrentQueue<EventProcessor>> {
        createConcurrentQueue()
    }

    override fun subscribe(subscribeSequence: SubscribeSequence, processor: EventProcessor) {
        queueMap[subscribeSequence].add(processor)
    }

    private val job = SupervisorJob(configuration.coroutineContext[Job])
    override val coroutineContext: CoroutineContext = configuration.coroutineContext.minusKey(Job) + job

    override val apiClient: HttpClient = resolveHttpClient(
        configuration,
        configuration.clientEngine,
        configuration.clientEngineFactory,
        configuration.clientEngineConfig
    ).also(::closeOnBotClosed)

    internal val wsClient: HttpClient = resolveWsClient(
        configuration.wsEngine,
        configuration.wsEngineFactory,
        configuration.wsEngineConfig
    ).also(::closeOnBotClosed)

    private fun resolveHttpClient(
        configuration: BotConfiguration,
        engine: HttpClientEngine?,
        engineFactory: HttpClientEngineFactory<*>?,
        engineConfig: BotConfiguration.EngineConfiguration?,
    ): HttpClient = when {
        engine != null -> HttpClient(engine) {
            configApiHttpClient(configuration, engineConfig)
        }

        engineFactory != null -> HttpClient(engineFactory) {
            configApiHttpClient(configuration, engineConfig)
        }

        else -> HttpClient {
            configApiHttpClient(configuration, engineConfig)
        }
    }

    private fun HttpClientConfig<*>.configApiHttpClient(
        configuration: BotConfiguration, engineConfiguration: BotConfiguration.EngineConfiguration?
    ) {
        val apiHttpRequestTimeoutMillis = configuration.timeout?.requestTimeoutMillis
        val apiHttpConnectTimeoutMillis = configuration.timeout?.connectTimeoutMillis
        val apiHttpSocketTimeoutMillis = configuration.timeout?.socketTimeoutMillis

        if (
            apiHttpRequestTimeoutMillis != null ||
            apiHttpConnectTimeoutMillis != null ||
            apiHttpSocketTimeoutMillis != null
        ) {
            install(HttpTimeout) {
                apiHttpRequestTimeoutMillis?.also { requestTimeoutMillis = it }
                apiHttpConnectTimeoutMillis?.also { connectTimeoutMillis = it }
                apiHttpSocketTimeoutMillis?.also { socketTimeoutMillis = it }
            }
        }

        install(HttpRequestRetry) {
            maxRetries = 3
        }

        engineConfiguration?.also { ec ->
            engine {
                ec.pipelining?.also { pipelining = it }
            }
        }
    }

    private fun resolveWsClient(
        engine: HttpClientEngine?,
        engineFactory: HttpClientEngineFactory<*>?,
        engineConfig: BotConfiguration.EngineConfiguration?,
    ): HttpClient = when {
        engine != null -> HttpClient(engine) {
            configWsClient(engineConfig)
        }

        engineFactory != null -> HttpClient(engineFactory) {
            configWsClient(engineConfig)
        }

        else -> HttpClient {
            configWsClient(engineConfig)
        }
    }


    private fun HttpClientConfig<*>.configWsClient(
        engineConfiguration: BotConfiguration.EngineConfiguration?
    ) {
        install(HttpRequestRetry) {
            maxRetries = 3
        }

        // 保留 HTTP 状态码，方便判断服务器拒绝连接后是否值得重试。
        HttpResponseValidator {
            validateResponse { response ->
                if (response.status.value >= 400) throw ResponseException(response, "")
            }
        }

        WebSockets {
            pingInterval = 30.seconds
            // TODO for JVM:
            //  https://ktor.io/docs/server-websocket-deflate.html#installation
            // extensions {
            //    install(WebSocketDeflateExtension)
            // }
        }

        engineConfiguration?.also { ec ->
            engine {
                ec.pipelining?.also { pipelining = it }
            }
        }
    }

    private fun closeOnBotClosed(client: HttpClient) {
        job.invokeOnCompletion { client.close() }
    }

    override val isActive: Boolean
        get() = job.isActive

    @Volatile
    override var isStarted: Boolean = false

    @Volatile
    private lateinit var _me: Me

    override suspend fun me(): Me {
        return GetMeApi.requestDataBy(this).also {
            _me = it
        }
    }

    override val botUserInfo: Me
        get() = if (::_me.isInitialized) _me else error("Bot is not initialized.")

    override suspend fun offline() {
        OfflineApi.requestBy(this)
    }

    private val startLock = Mutex()

    @Volatile
    private var currentClientJob: Job? = null

    override suspend fun start(cancelBotOnFailure: Boolean) {
        startLock.withLock {
            // 如果调用方已经取消，就保留原连接，避免按启动失败处理而关闭 Bot。
            currentCoroutineContext().ensureActive()
            var candidate: Job? = null
            try {
                job.ensureActive()
                currentClientJob?.cancelAndJoin()
                currentClientJob = null
                job.ensureActive()

                val ready = CompletableDeferred<Unit>()
                candidate = launch {
                    try {
                        // 事件处理器可能会读取 Bot 的用户信息，先把它加载好。
                        me()
                        runGateway(ready)
                    } catch (failure: Error) {
                        if (!ready.completeExceptionally(failure)) {
                            this@BotImpl.cancel(failure)
                        }
                        throw failure
                    } catch (failure: Exception) {
                        ensureActive()
                        if (!ready.completeExceptionally(failure)) {
                            botLogger.error("Gateway stopped after startup", failure)
                            this@BotImpl.cancel(failure)
                        }
                    }
                }
                currentClientJob = candidate
                // Bot 可能在启动任务执行前就被关闭，此时也要通知等待启动结果的调用方。
                candidate.invokeOnCompletion { cause ->
                    if (cause != null) ready.completeExceptionally(cause)
                }
                ready.await()
                job.ensureActive()
            } catch (e: Throwable) {
                withContext(NonCancellable) { candidate?.cancelAndJoin() }
                if (currentClientJob === candidate) {
                    currentClientJob = null
                }
                // 关闭 Bot 时，连接可能先报错。此时应告诉调用方 Bot 已取消。
                job.ensureActive()
                if (cancelBotOnFailure) {
                    botLogger.error("Cancel bot on start failed", e)
                    cancel()
                }
                throw e
            }
        }
    }


    /**
     * 首次连接失败时通知调用方。启动成功后断线，由网关任务负责重连。
     */
    private suspend fun runGateway(ready: CompletableDeferred<Unit>) {
        val recovery = GatewayRecovery()
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                runGatewayStates(ready, recovery)
                error("Gateway state loop ended unexpectedly")
            } catch (failure: Exception) {
                // 单次连接也可能被取消。先检查整个网关任务是否已停止，再决定要不要重试。
                currentCoroutineContext().ensureActive()
                if (!ready.isCompleted || !shouldRetryGateway(failure)) {
                    throw failure
                }
                botLogger.warn("Gateway recovery failed, retrying", failure)
            }
        }
    }

    /**
     * 重试前，等旧连接关闭并且事件处理结束。
     */
    private suspend fun runGatewayStates(ready: CompletableDeferred<Unit>, recovery: GatewayRecovery) = coroutineScope {
        val connection = ConnectionResources(this)
        var state: State = Connect(
            this@BotImpl,
            botLogger,
            configuration.isCompress,
            connection,
            reconnect = recovery.pendingResume
        )
        try {
            while (true) {
                ensureActive()
                if (state is Connect && ready.isCompleted) {
                    connection.recovering = true
                    recovery.awaitRetry(state.reconnect)
                }
                val next = state() ?: break
                if (!state.isReceiving && next.isReceiving) {
                    ensureActive()
                    recovery.connected()
                    if (!ready.isCompleted) {
                        isStarted = true
                        botLogger.info("Bot(id={}, name={}) started", botUserInfo.id, botUserInfo.username)
                        ready.complete(Unit)
                    }
                }
                state = next
            }
        } finally {
            coroutineContext.cancelChildren()
            withContext(NonCancellable) { connection.close() }
        }
    }

    /**
     * 网关任务还在运行时，可以通过重连从请求超时或断线中恢复。
     */
    private fun shouldRetryGateway(failure: Exception): Boolean {
        if (configuration.gatewayFailurePolicy == GatewayFailurePolicy.ALWAYS_RETRY) return true
        return when (failure) {
            is ApiResponseException -> failure.response.status.value.isTemporaryStatus()
            is ResponseException -> failure.response.status.value.isTemporaryStatus()
            is IOException, is ApiRateLimitException, is CancellationException,
            is ClosedReceiveChannelException, is KookBotClientCloseException -> true

            else -> false
        }
    }

    private fun Int.isTemporaryStatus(): Boolean = this == 408 || this == 429 || this in 500..599

    /**
     * 连接稳定后才缩短重试间隔，避免刚连上又断开时频繁请求网关。
     */
    private class GatewayRecovery {
        // 重连成功前保留会话 ID 和事件序号，方便下次从断开的位置继续接收事件。
        var pendingResume: ReconnectInfo? = null
            private set

        private var connectedAt: TimeMark? = null
        private var ceiling = 1.seconds

        fun connected() {
            pendingResume = null
            connectedAt = TimeSource.Monotonic.markNow()
        }

        suspend fun awaitRetry(reconnect: ReconnectInfo?) {
            pendingResume = reconnect
            val since = connectedAt
            if (since != null && since.elapsedNow() >= 60.seconds) {
                ceiling = 1.seconds
            }
            connectedAt = null
            delay(
                Random.nextLong(
                    from = (ceiling / 2).inWholeMilliseconds,
                    until = ceiling.inWholeMilliseconds
                ).milliseconds
            )
            ceiling = (ceiling * 2).coerceAtMost(60.seconds)
        }
    }

    override suspend fun join() {
        job.join()
    }

    override fun cancel(reason: Throwable?) {
        job.cancel(reason?.let { CancellationException(it.message, it) })
    }

    internal suspend fun processEvent(event: Signal.Event<*>, raw: String) {
        val prepareProcessors = queueMap[SubscribeSequence.PREPARE]
        val normalProcessors = queueMap[SubscribeSequence.NORMAL]
        if (prepareProcessors.size == 0 && normalProcessors.size == 0) {
            eventLogger.trace("prepare processors and normal processors are both empty, skip.")
            return
        }

        val eventData = event.d
        prepareProcessors.forEach { processor ->
            currentCoroutineContext().ensureActive()
            try {
                processor.doInvoke(eventData, raw)
            } catch (e: Throwable) {
                currentCoroutineContext().ensureActive()
                eventLogger.error("Event prepare process failed. Enable debug level log for more information.", e)
                eventLogger.debug(
                    "Event prepare processor {} invoke failed. Event: {}, event.data: {}",
                    processor,
                    event,
                    eventData,
                    e
                )
            }
        }

        suspend fun doNormalProcess() {
            normalProcessors.forEach { processor ->
                currentCoroutineContext().ensureActive()
                try {
                    processor.doInvoke(eventData, raw)
                } catch (e: Throwable) {
                    currentCoroutineContext().ensureActive()
                    eventLogger.error("Event normal process failed. Enable debug level log for more information.", e)
                    eventLogger.debug(
                        "Event normal processor {} invoke failed. Event: {}, event.data: {}",
                        processor,
                        event,
                        eventData,
                        e
                    )
                }
            }
        }

        if (configuration.isNormalEventProcessAsync) {
            // 异步处理由 Bot 负责，提交前先确认当前连接没有被取消。
            currentCoroutineContext().ensureActive()
            launch {
                doNormalProcess()
            }
        } else {
            doNormalProcess()
        }


    }

    companion object {
        internal val defaultApiDecoder = Json {
            encodeDefaults = true
            isLenient = true
            allowSpecialFloatingPointValues = true
            prettyPrint = false
            useArrayPolymorphism = false
            ignoreUnknownKeys = true
        }
    }
}
