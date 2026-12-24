/*
 *     Copyright (c) 2024-2026. ForteScarlet.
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

package love.forte.simbot.component.onebot.v11.core.bot.internal

import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.modules.overwriteWith
import love.forte.simbot.annotations.FragileSimbotAPI
import love.forte.simbot.bot.InheritanceBotApi
import love.forte.simbot.bot.JobBasedBot
import love.forte.simbot.common.atomic.atomic
import love.forte.simbot.common.collectable.Collectable
import love.forte.simbot.common.collectable.flowCollectable
import love.forte.simbot.common.function.invokeWith
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.LongID.Companion.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.onebot.common.annotations.InternalForInheritanceOneBotBotApi
import love.forte.simbot.component.onebot.v11.core.OneBot11
import love.forte.simbot.component.onebot.v11.core.actor.OneBotFriend
import love.forte.simbot.component.onebot.v11.core.actor.OneBotGroup
import love.forte.simbot.component.onebot.v11.core.actor.OneBotMember
import love.forte.simbot.component.onebot.v11.core.actor.OneBotStranger
import love.forte.simbot.component.onebot.v11.core.actor.internal.toFriend
import love.forte.simbot.component.onebot.v11.core.actor.internal.toGroup
import love.forte.simbot.component.onebot.v11.core.actor.internal.toMember
import love.forte.simbot.component.onebot.v11.core.actor.internal.toStranger
import love.forte.simbot.component.onebot.v11.core.api.*
import love.forte.simbot.component.onebot.v11.core.bot.OneBotBot
import love.forte.simbot.component.onebot.v11.core.bot.OneBotBotConfiguration
import love.forte.simbot.component.onebot.v11.core.bot.OneBotBotFriendRelation
import love.forte.simbot.component.onebot.v11.core.bot.OneBotBotGroupRelation
import love.forte.simbot.component.onebot.v11.core.component.OneBot11Component
import love.forte.simbot.component.onebot.v11.core.event.*
import love.forte.simbot.component.onebot.v11.core.event.internal.message.*
import love.forte.simbot.component.onebot.v11.core.event.internal.meta.OneBotHeartbeatEventImpl
import love.forte.simbot.component.onebot.v11.core.event.internal.meta.OneBotLifecycleEventImpl
import love.forte.simbot.component.onebot.v11.core.event.internal.notice.*
import love.forte.simbot.component.onebot.v11.core.event.internal.request.OneBotFriendRequestEventImpl
import love.forte.simbot.component.onebot.v11.core.event.internal.request.OneBotGroupRequestEventImpl
import love.forte.simbot.component.onebot.v11.core.event.internal.stage.OneBotBotStartedEventImpl
import love.forte.simbot.component.onebot.v11.core.internal.message.OneBotMessageContentImpl
import love.forte.simbot.component.onebot.v11.core.utils.onEachErrorLog
import love.forte.simbot.component.onebot.v11.event.RawEvent
import love.forte.simbot.component.onebot.v11.event.UnknownEvent
import love.forte.simbot.component.onebot.v11.event.message.RawGroupMessageEvent
import love.forte.simbot.component.onebot.v11.event.message.RawPrivateMessageEvent
import love.forte.simbot.component.onebot.v11.event.meta.RawHeartbeatEvent
import love.forte.simbot.component.onebot.v11.event.meta.RawLifecycleEvent
import love.forte.simbot.component.onebot.v11.event.notice.*
import love.forte.simbot.component.onebot.v11.event.request.RawFriendRequestEvent
import love.forte.simbot.component.onebot.v11.event.request.RawGroupRequestEvent
import love.forte.simbot.component.onebot.v11.event.resolveEventSerializer
import love.forte.simbot.component.onebot.v11.event.resolveEventSubTypeFieldName
import love.forte.simbot.component.onebot.v11.message.OneBotMessageContent
import love.forte.simbot.event.Event
import love.forte.simbot.event.EventProcessor
import love.forte.simbot.event.EventResult
import love.forte.simbot.interception.InterceptorContainer
import love.forte.simbot.interception.InterceptorManager
import love.forte.simbot.logger.LoggerFactory
import love.forte.simbot.logger.isDebugEnabled
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.math.max
import kotlin.properties.Delegates
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import love.forte.simbot.component.onebot.v11.event.RawEvent as OBRawEvent

/**
 * 可重试的连接。
 * 首次连接不占用重试次数。[maxRetries] 非正数表示无限重试。
 */
internal suspend inline fun <T : Any> connectWithRetry(
    maxRetries: Int,
    retryDelay: Duration,
    onRetry: (Exception) -> Unit,
    connect: suspend () -> T
): T {
    var remaining = maxRetries
    while (true) {
        currentCoroutineContext().ensureActive()
        try {
            return connect()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (maxRetries > 0) {
                if (remaining == 0) {
                    throw IllegalStateException("WebSocket connection failed after $maxRetries retries", e)
                }
                remaining--
            }
            onRetry(e)
            // 同步失败且没有等待时间时，通过 yield 提供让其他协程有机会取消连接的行为。
            if (retryDelay > Duration.ZERO) {
                delay(retryDelay)
            } else {
                yield()
            }
        }
    }
}


/**
 * [OneBotBot] 的实现
 * @author ForteScarlet
 */
@OptIn(InheritanceBotApi::class, InternalForInheritanceOneBotBotApi::class)
internal class OneBotBotImpl(
    private val uniqueId: String,
    override val coroutineContext: CoroutineContext,
    override val job: Job,
    override val configuration: OneBotBotConfiguration,
    override val component: OneBot11Component,
    private val eventProcessor: EventProcessor,
    private val baseDecoderJson: Json,
    /**
     * 来自所属 Application 的消息发送拦截器容器。
     */
    internal val interceptorContainer: InterceptorContainer = InterceptorManager(),
) : OneBotBot, JobBasedBot() {
    companion object {
        private const val BASE_LOGGER_NAME =
            "love.forte.simbot.component.onebot.v11.core.bot.OneBotBot"
    }

    override val subContext = coroutineContext.minusKey(Job)

    internal val logger = LoggerFactory.getLogger("$BASE_LOGGER_NAME.$uniqueId")

    override lateinit var decoderJson: Json
        private set

    private var eventServerHost: Url? = null
    private var connectMaxRetryTimes by Delegates.notNull<Int>()
    private var connectRetryDelay by Delegates.notNull<Duration>()

    override lateinit var apiHost: Url
    override var apiAccessToken: String? = null
    override var eventAccessToken: String? = null

    override lateinit var apiClient: HttpClient
        private set

    private var wsClient: HttpClient? = null

    @ExperimentalCustomEventResolverApi
    internal lateinit var customEventResolvers: List<CustomEventResolver>

    private val initLock = Mutex()
    private val initialized = atomic(false)

    override val isInitialized: Boolean
        get() = initialized.value

    override val isInitializing: Boolean
        get() = !isInitialized && initLock.isLocked

    override suspend fun initConfiguration(): Boolean {
        if (initialized.value) {
            return false
        }

        initLock.withLock {
            if (initialized.value) {
                return false
            }

            initDecoderJson()
            initHostAndConnectAndToken()
            initClients()
            initJobCompletion()
            initCustomEventResolvers()

            initialized.value = true
        }

        return true
    }

    override val isConfigurationInitialized: Boolean
        get() = isInitialized

    override val isConfigurationInitializing: Boolean
        get() = isInitializing

    private fun initDecoderJson() {
        decoderJson = Json(baseDecoderJson) {
            configuration.serializersModule?.also { confMd ->
                serializersModule = serializersModule overwriteWith confMd
            }
        }
    }

    private fun initHostAndConnectAndToken() {
        this.eventServerHost = configuration.eventServerHost
        this.connectMaxRetryTimes = configuration.wsConnectMaxRetryTimes
        this.connectRetryDelay = max(configuration.wsConnectRetryDelayMillis, 0L).milliseconds
        this.apiHost = configuration.apiServerHost
        this.apiAccessToken = configuration.apiAccessToken
        this.eventAccessToken = configuration.eventAccessToken

    }

    private fun initClients() {
        this.apiClient = resolveHttpClient()
        this.wsClient = if (eventServerHost != null) {
            resolveWsClient()
        } else {
            null
        }
    }

    private fun initJobCompletion() {
        job.invokeOnCompletion {
            apiClient.close()
            wsClient?.close()
        }
    }

    @OptIn(ExperimentalCustomEventResolverApi::class)
    private fun initCustomEventResolvers() {
        this.customEventResolvers = configuration.customEventResolvers.toList()
    }

    private val wsEnabled: Boolean
        get() = wsClient != null

    private inline fun resolveHttpClient(crossinline block: HttpClientConfig<*>.() -> Unit = {}): HttpClient {
        val apiClientConfigurer = configuration.apiClientConfigurer

        val engine = configuration.apiClientEngine
        val engineFactory = configuration.apiClientEngineFactory
        // 不能二者都有
        require(!(engine != null && engineFactory != null)) {
            "`apiClientEngine` and `apiClientEngineFactory` can only have one that is not null."
        }

        return when {
            engine == null && engineFactory == null -> HttpClient {
                apiClientConfigurer?.invokeWith(this)
                block()
            }

            engine != null -> HttpClient(engine) {
                apiClientConfigurer?.invokeWith(this)
                block()
            }

            engineFactory != null -> HttpClient(engineFactory) {
                apiClientConfigurer?.invokeWith(this)
                block()
            }

            else ->
                throw IllegalArgumentException("`engine` and `engineFactory` only need one.")
        }
    }

    private inline fun resolveWsClient(
        crossinline wsConfig: WebSockets.Config.() -> Unit = {},
        crossinline block: HttpClientConfig<*>.() -> Unit = {}
    ): HttpClient {
        val engine = configuration.wsClientEngine
        val engineFactory = configuration.wsClientEngineFactory
        // 不能二者都有
        require(!(engine != null && engineFactory != null)) {
            "`wsClientEngine` and `wsClientEngineFactory` can only have one that is not null."
        }

        return when {
            engine == null && engineFactory == null -> HttpClient {
                WebSockets {
                    wsConfig()
                }
                block()
            }

            engine != null -> HttpClient(engine) {
                WebSockets {
                    wsConfig()
                }
                block()
            }

            engineFactory != null -> HttpClient(engineFactory) {
                WebSockets {
                    wsConfig()
                }
                block()
            }

            else ->
                throw IllegalArgumentException("`engine` and `engineFactory` only need one.")
        }
    }


    override val id: ID = uniqueId.ID

    @Volatile
    private var _loginInfoResult: GetLoginInfoResult? = null

    override suspend fun queryLoginInfo(): GetLoginInfoResult {
        val result = this.executeData(GetLoginInfoApi.create())
        _loginInfoResult = result
        return result
    }

    private val loginInfoResult: GetLoginInfoResult
        // LoginInfo尚未初始化
        get() = checkNotNull(_loginInfoResult) {
            "Login info has not been initialised"
        }

    override val userId: ID
        get() = loginInfoResult.userId

    override val name: String
        get() = loginInfoResult.nickname

    override fun isMe(id: ID): Boolean {
        if (id == this.id) return true
        return _loginInfoResult?.let { id == it.userId }
            ?: true
    }

    /**
     * 当前的 ws session
     *
     * 需要在 [startLock] 中进行修改
     */
    @Volatile
    private var wsSession: Job? = null
    private val startLock = Mutex()


    override suspend fun start() = startLock.withLock {
        ensureAlive()
        initConfiguration()

        // 更新个人信息
        val info = queryLoginInfo()
        logger.debug("Update bot login info: {}", info)

        if (wsEnabled) {
            val wsHost = eventServerHost!!
            val client = wsClient!!
            logger.debug("WebSocket connection is enabled to {} via client {}", wsHost, client)
            wsSession?.cancelAndJoin()
            wsSession = null
            wsSession = WsEventSession(client, wsHost).start()
        } else {
            logger.debug("WebSocket connection is disabled because of the `eventServerHost` is null")
        }

        if (!isStarted) {
            isStarted = true
            launch {
                eventProcessor
                    .push(OneBotBotStartedEventImpl(this@OneBotBotImpl))
                    .onEachErrorLog(logger)
                    .collect()
            }
        }
    }

    private inner class WsEventSession(
        val wsClient: HttpClient,
        val wsHost: Url
    ) {
        /**
         * 首次连接和重连由同一个 Bot 子任务负责，启动方等待首次连接成功。
         */
        suspend fun start(): Job {
            val connected = CompletableDeferred<Unit>()
            val worker = this@OneBotBotImpl.async {
                while (isActive) {
                    val session = createSessionWithRetry()
                    connected.complete(Unit)
                    receiveAndClose(session)
                }
            }
            worker.invokeOnCompletion { cause ->
                // 首连失败由 start 抛出。后台重连耗尽后，显式终止由 SupervisorJob 管理的 Bot。
                if (cause != null && !connected.completeExceptionally(cause) && cause !is CancellationException) {
                    logger.error("WebSocket event connection to {} terminated", wsHost, cause)
                    job.cancel("WebSocket event connection terminated", cause)
                }
            }
            try {
                connected.await()
                return worker
            } catch (e: Exception) {
                worker.cancel()
                throw e
            }
        }

        private suspend fun createSession(): DefaultWebSocketSession {
            return wsClient.webSocketSession {
                url {
                    takeFrom(wsHost)
                    eventAccessToken?.also { bearerAuth(it) }
                }
            }
        }

        private suspend fun createSessionWithRetry(): DefaultWebSocketSession =
            connectWithRetry(connectMaxRetryTimes, connectRetryDelay, ::logRetry) {
                logger.debug("Connect to ws server {}", wsHost)
                createSession().also { check(it.isActive) { "WebSocket session is already closed" } }
            }

        private fun logRetry(e: Exception) {
            if (logger.isWarnEnabled()) {
                logger.warn(
                    "Connect to ws server {} failed: {}, retry in {}...",
                    wsHost,
                    e.message,
                    connectRetryDelay.toString(),
                    e,
                )
            }
        }

        /**
         * 每次断线后先释放当前连接，再尝试重连。
         */
        private suspend fun receiveAndClose(currentSession: DefaultWebSocketSession) {
            logger.debug("Connected to ws server {}, session: {}", wsHost, currentSession)
            try {
                receiveEvent(currentSession)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                logger.error("Event reception is interrupted: {}", e.message, e)
            } finally {
                closeSession(currentSession)
            }
        }

        private suspend fun closeSession(currentSession: DefaultWebSocketSession) {
            try {
                // 关闭握手、等待关闭原因
                withTimeout(5.seconds) {
                    if (currentSession.isActive) {
                        currentSession.close()
                    }
                    val reason = currentSession.closeReason.await()
                    logger.debug("Session {} done. The reason: {}", currentSession, reason)
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                logger.debug("Failed to close session: {}", e.message, e)
            } finally {
                if (currentSession.isActive) {
                    currentSession.cancel()
                }
            }
        }

        @Suppress("LoopWithTooManyJumpStatements")
        private suspend fun receiveEvent(session: DefaultWebSocketSession) {
            with(session) {
                while (isActive && currentCoroutineContext().isActive) {
                    val frameResult = incoming.receiveCatching()

                    if (!frameResult.isSuccess) {
                        if (frameResult.isClosed) {
                            logger.debug("Session received Close frame result: {}", frameResult)
                            break
                        }
                        if (frameResult.isFailure) {
                            val ex = frameResult.exceptionOrNull()
                            logger.debug(
                                "Session received Failure frame result: {}, exception: {}",
                                frameResult,
                                ex,
                                ex
                            )

                            when (ex) {
                                is CancellationException -> break
                                else -> {
                                    continue
                                }
                            }
                        }

                        continue
                    }

                    val eventRaw = when (val frame = frameResult.getOrNull()) {
                        is Frame.Text -> frame.readText()
                        is Frame.Binary -> frame.readBytes().decodeToString()
                        else -> {
                            logger.debug(
                                "Received frame {}, but is not Text or Binary, skip resolve."
                            )

                            null
                        }
                    } ?: continue

                    logger.debug("Received raw event: {}", eventRaw)

                    val event = runCatching {
                        resolveEvent(eventRaw)
                    }.getOrElse { e ->
                        val exMsg = "Failed to resolve raw event $eventRaw, " +
                            "session and bot will be closed exceptionally"

                        val ex = IllegalStateException(
                            exMsg,
                            e
                        )

                        // 接收的事件解析出现错误，
                        // 这应该是预期外的情况，
                        // 直接终止 session, 但是不终止 Bot，
                        // 只有当重连次数用尽才考虑终止 Bot。
                        // TODO 终止session吗？
                        session.closeExceptionally(ex)
                        throw ex
                    }

                    pushEvent(event)
                        .launchIn(this@OneBotBotImpl)
                }
            }
        }
    }

    override val contactRelation: OneBotBotFriendRelation = FriendRelationImpl()

    private inner class FriendRelationImpl : OneBotBotFriendRelation {
        override val contacts: Collectable<OneBotFriend>
            get() = flowCollectable {
                val resultList = this@OneBotBotImpl.executeData(
                    GetFriendListApi.create()
                )

                for (result in resultList) {
                    emit(result.toFriend(this@OneBotBotImpl))
                }
            }

        override suspend fun stranger(id: ID): OneBotStranger =
            this@OneBotBotImpl
                .executeData(
                    GetStrangerInfoApi
                        .create(userId = id)
                )
                .toStranger(this@OneBotBotImpl)
    }

    // 与群聊相关的操作
    override val groupRelation: OneBotBotGroupRelation = GroupRelationImpl()

    private inner class GroupRelationImpl : OneBotBotGroupRelation {
        override val groups: Collectable<OneBotGroup>
            get() = flowCollectable {
                val resultList = this@OneBotBotImpl.executeData(
                    GetGroupListApi.create()
                )

                for (groupInfoResult in resultList) {
                    emit(
                        groupInfoResult.toGroup(
                            this@OneBotBotImpl,
                            // TODO owner?
                        )
                    )
                }

            }

        override suspend fun group(id: ID): OneBotGroup {
            val result = this@OneBotBotImpl.executeResult(
                GetGroupInfoApi.create(id)
            )

            // TODO 如何检测不存在？

            return result.dataOrThrow.toGroup(
                this@OneBotBotImpl,
                // TODO owner?
            )
        }

        override suspend fun member(groupId: ID, memberId: ID): OneBotMember {
            // TODO 如何检测不存在？
            return this@OneBotBotImpl.executeData(
                GetGroupMemberInfoApi.create(groupId, memberId)
            ).toMember(this@OneBotBotImpl)
        }
    }

    override suspend fun getCookies(domain: String?): GetCookiesResult =
        this.executeData(GetCookiesApi.create(domain))

    override suspend fun getCredentials(domain: String?): GetCredentialsResult =
        executeData(GetCredentialsApi.create(domain))

    override suspend fun getCsrfToken(): GetCsrfTokenResult =
        executeData(GetCsrfTokenApi.create())

    override suspend fun getMessageContent(messageId: ID): OneBotMessageContent {
        val result = this.executeData(GetMsgApi.create(messageId))
        return OneBotMessageContentImpl(
            result.messageId,
            result.message,
            this
        )
    }

    override suspend fun execute(api: BasicOneBotApi<*>): HttpResponse =
        api.request(
            client = this.apiClient,
            host = this.apiHost,
            accessToken = this.apiAccessToken
        )

    override suspend fun executeRaw(api: BasicOneBotApi<*>): String =
        api.requestRaw(
            client = this.apiClient,
            host = this.apiHost,
            accessToken = this.apiAccessToken
        )

    override suspend fun <T : Any> executeResult(api: BasicOneBotApi<T>): OneBotApiResult<T> =
        api.requestResult(
            client = this.apiClient,
            host = this.apiHost,
            accessToken = this.apiAccessToken,
            decoder = this.decoderJson
        )

    override suspend fun <T : Any> executeData(api: BasicOneBotApi<T>): T =
        api.requestData(
            client = this.apiClient,
            host = this.apiHost,
            accessToken = this.apiAccessToken,
            decoder = this.decoderJson
        )

    override fun push(rawEvent: String): Flow<EventResult> {
        val event = kotlin.runCatching {
            resolveEvent(rawEvent)
        }.getOrElse { e ->
            val exMsg = "Failed to resolve raw event $rawEvent, " +
                "session and bot will be closed exceptionally"

            throw IllegalArgumentException(exMsg, e)
        }

        return pushEvent(event)
    }

    internal fun pushEvent(event: Event): Flow<EventResult> {
        return eventProcessor
            .push(event)
            .onEachErrorLog(logger)
    }

    override fun toString(): String =
        "OneBotBot(uniqueId='$uniqueId', isStarted=$isStarted, isActive=$isActive)"
}

/**
 * 解析数据包为 Event。
 */
@OptIn(FragileSimbotAPI::class, ExperimentalCustomEventResolverApi::class)
internal fun OneBotBotImpl.resolveEvent(text: String): Event {
    val eventResolvedResult = resolveRawEvent(text)
    val rawEvent = eventResolvedResult.rawEvent

    var event: Event? = null
    var error: Throwable? = eventResolvedResult.reason?.let(::EventResolveException)

    if (customEventResolvers.isNotEmpty()) {
        val errors = mutableListOf<Throwable>()
        val context = CustomEventResolverContextImpl(this, OneBot11.DefaultJson, eventResolvedResult)

        for (resolver in customEventResolvers) {
            runCatching {
                event = resolver.resolve(context)
            }.onFailure { e ->
                errors.add(e)
            }

            if (event != null) {
                break
            }
        }

        if (errors.isNotEmpty()) {
            val newError = CustomEventResolveException("Some errors occurred while resolving custom events.")
            errors.forEach { newError.addSuppressed(it) }
            error = error?.also {
                it.addSuppressed(newError)
            } ?: newError
        }
    }

    if (event == null) {
        if (rawEvent != null) {
            logger.debug(
                "No custom event resolvers resolved this event '{}', use default resolver for raw event {}.",
                text,
                rawEvent
            )
            event = resolveRawEventToEvent(text, rawEvent)
        } else {
            logger.debug("No custom event resolvers resolved this event '{}', use unknown event.", text)
            event = OneBotUnknownEvent(
                sourceEventRaw = text,
                sourceEvent = UnknownEvent(
                    time = eventResolvedResult.time ?: 0L,
                    selfId = eventResolvedResult.selfId ?: 0L.ID,
                    postType = eventResolvedResult.postType,
                    raw = text,
                    rawJson = eventResolvedResult.json,
                    reason = error,
                )
            )
        }
    }

    if (error != null) {
        if (logger.isDebugEnabled) {
            logger.error("Something failed when resolving event", error)
        } else {
            logger.error("Something failed when resolving event. See DEBUG level log for more detail.", error)
        }
        logger.debug("Something failed when resolving event '{}'", text, error)
    }

    return event
}

@ExperimentalCustomEventResolverApi
private data class CustomEventResolverContextImpl(
    override val bot: OneBotBot,
    override val json: Json,
    override val rawEventResolveResult: RawEventResolveResult
) : CustomEventResolver.Context

/**
 * 解析数据包字符串为 [Event]。
 */
@ExperimentalCustomEventResolverApi
internal fun OneBotBotImpl.resolveRawEvent(text: String): RawEventResolveResult {
    val obj = OneBot11.DefaultJson.decodeFromString(JsonObject.serializer(), text)

    val postType = requireNotNull(obj["post_type"]?.jsonPrimitive?.content) {
        "Missing required event property 'post_type'"
    }

    val subTypeFieldName = resolveEventSubTypeFieldName(postType) ?: "${postType}_type"
    val subType = obj[subTypeFieldName]?.jsonPrimitive?.content

    val time = obj["time"]?.jsonPrimitive?.long
    val selfId = obj["self_id"]?.jsonPrimitive?.long?.ID

    fun toResult(rawEvent: RawEvent? = null, reason: Throwable? = null): RawEventResolveResult {
        return RawEventResolveResultImpl(
            text = text,
            json = obj,
            postType = postType,
            subType = subType,
            time = time,
            selfId = selfId,
            rawEvent = rawEvent,
            reason = reason,
        )
    }

    if (subType == null) {
        return toResult()
    }

    val deserializationStrategy: DeserializationStrategy<RawEvent>? = resolveEventSerializer(postType, subType)
    return if (deserializationStrategy != null) {
        try {
            val decodedRawEvent = OneBot11.DefaultJson.decodeFromJsonElement(deserializationStrategy, obj)
            toResult(rawEvent = decodedRawEvent)
        } catch (serEx: SerializationException) {
            logger.error(
                "Received raw event '{}' decode failed because of serialization: {}" +
                    "It will be pushed as an UnknownEvent",
                text,
                serEx.message,
                serEx
            )

            toResult(reason = serEx)
        }
    } else {
        toResult()
    }
}

@OptIn(FragileSimbotAPI::class)
internal fun OneBotBotImpl.resolveRawEventToEvent(raw: String, event: OBRawEvent): Event {
    val bot = this

    fun unsupported(): OneBotUnsupportedEvent =
        OneBotUnsupportedEvent(raw, event)

    return when (event) {
        //region 消息事件
        // 群消息、匿名消息、系统消息
        is RawGroupMessageEvent -> when (event.subType) {
            RawGroupMessageEvent.SUB_TYPE_NORMAL ->
                OneBotNormalGroupMessageEventImpl(raw, event, bot)

            RawGroupMessageEvent.SUB_TYPE_ANONYMOUS ->
                OneBotAnonymousGroupMessageEventImpl(raw, event, bot)

            RawGroupMessageEvent.SUB_TYPE_NOTICE ->
                OneBotNoticeGroupMessageEventImpl(raw, event, bot)

            else -> OneBotDefaultGroupMessageEventImpl(raw, event, bot)
        }

        // 好友私聊消息、成员临时会话
        is RawPrivateMessageEvent -> when (event.subType) {
            RawPrivateMessageEvent.SUB_TYPE_FRIEND ->
                OneBotFriendMessageEventImpl(raw, event, bot)

            RawPrivateMessageEvent.SUB_TYPE_GROUP ->
                OneBotGroupPrivateMessageEventImpl(raw, event, bot)

            else -> OneBotDefaultPrivateMessageEventImpl(raw, event, bot)
        }
        //endregion

        //region 元事件
        is RawLifecycleEvent -> OneBotLifecycleEventImpl(raw, event, bot)
        is RawHeartbeatEvent -> OneBotHeartbeatEventImpl(raw, event, bot)
        //endregion

        //region 申请事件
        is RawFriendRequestEvent -> OneBotFriendRequestEventImpl(raw, event, bot)
        is RawGroupRequestEvent -> OneBotGroupRequestEventImpl(raw, event, bot)
        //endregion

        //region notice events
        is RawFriendAddEvent -> OneBotFriendAddEventImpl(raw, event, bot)
        is RawFriendRecallEvent -> OneBotFriendRecallEventImpl(raw, event, bot)
        is RawGroupAdminEvent -> OneBotGroupAdminEventImpl(raw, event, bot)
        is RawGroupBanEvent -> OneBotGroupBanEventImpl(raw, event, bot)
        is RawGroupIncreaseEvent -> OneBotGroupMemberIncreaseEventImpl(raw, event, bot)
        is RawGroupDecreaseEvent -> OneBotGroupMemberDecreaseEventImpl(raw, event, bot)
        is RawGroupRecallEvent -> OneBotGroupRecallEventImpl(raw, event, bot)
        is RawGroupUploadEvent -> OneBotGroupUploadEventImpl(raw, event, bot)
        is RawNotifyEvent -> when (event.subType) {
            RawNotifyEvent.SUB_TYPE_HONOR -> OneBotHonorEventImpl(raw, event, bot)
            RawNotifyEvent.SUB_TYPE_LUCKY_KING -> OneBotLuckyKingEventImpl(raw, event, bot)
            RawNotifyEvent.SUB_TYPE_POKE -> when {
                event.groupId == null -> OneBotPrivatePokeEventImpl(raw, event, bot)
                event.selfId.value == event.targetId?.value ->
                    OneBotBotSelfPokeEventImpl(raw, event, bot)

                else -> OneBotMemberPokeEventImpl(raw, event, bot)
            }

            // Unsupported
            else -> unsupported()
        }

        //endregion
        is UnknownEvent -> OneBotUnknownEvent(raw, event)
        else -> unsupported()
    }
}
