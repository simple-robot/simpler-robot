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

package love.forte.simbot.qguild.stdlib.internal

import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import love.forte.simbot.logger.Logger
import love.forte.simbot.logger.isDebugEnabled
import love.forte.simbot.logger.isTraceEnabled
import love.forte.simbot.qguild.api.GatewayInfo
import love.forte.simbot.qguild.event.*
import love.forte.simbot.qguild.stdlib.internal.BotImpl.ClientImpl
import kotlin.math.max
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds


/**
 * 记录网关关闭连接的原因，用来决定是否重连以及能否继续使用原会话。
 */
internal class GatewayClosed(
    message: String,
    val resumable: Boolean,
    val forbidden: Boolean = false,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * 服务器要求重连或拒绝当前会话时，立即停止等待。
 */
private fun checkHandshakeOpcode(opcode: Int?): Int? {
    when (opcode) {
        Opcodes.Reconnect -> throw GatewayClosed("Gateway requested reconnect during handshake", resumable = true)
        Opcodes.InvalidSession -> throw GatewayClosed("Gateway rejected session during handshake", resumable = false)
    }
    return opcode
}

/**
 * 如果只有当前连接被取消，按断线处理。整个接收任务被取消时直接退出。
 */
private suspend fun DefaultClientWebSocketSession.nextFrame(): Frame {
    val result = incoming.receiveCatching()
    if (result.isSuccess) return result.getOrThrow()
    currentCoroutineContext().ensureActive()
    val reason = try {
        closeReason.await()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
        null
    }
    val code = reason?.code?.toInt()
    // 4006 和 4007 表示需要重新登录。4914 和 4915 分别表示机器人已下架和被封禁。
    throw GatewayClosed(
        "Gateway closed: $reason",
        resumable = code == null || code == 4008 || code == 4009,
        forbidden = code == 4914 || code == 4915,
        cause = result.exceptionOrNull()
    )
}

internal abstract class State : love.forte.simbot.common.stageloop.State<State>() {
    internal abstract val bot: BotImpl
    internal val logger: Logger get() = bot.logger
}

internal class Connect(
    override val bot: BotImpl,
    private val shard: Shard,
    private val gateway: GatewayInfo,
    private val connection: GatewayConnection,
) : State() {
    override suspend fun invoke(): State {
        val intents = bot.configuration.intents
        val properties = bot.configuration.clientProperties

        if (logger.isDebugEnabled) {
            var bitString = intents.value.toString(2)
            if (bitString.startsWith("-")) {
                bitString = bitString.substring(1)
            }
            if (bitString.length < 32) {
                bitString = "0".repeat(32 - bitString.length) + bitString
            }

            logger.debug("Connect intents   : {} (0x{})", intents, bitString)
            logger.debug("Connect properties: {}", properties)
        }

        val identify = Signal.Identify(
            Signal.Identify.Data(
                token = bot.qqBotToken,
                intents = intents,
                shard = shard,
                properties = properties,
            )
        )

        bot.logger.debug("Connect to ws with gateway {}", gateway)
        val session = connection.ws(gateway)

        // next: receive Hello
        return WaitingHello(bot, session) { hello ->
            WaitingReadyEvent(bot, identify, hello.data, session, connection)
        }
    }
}

internal class WaitingHello(
    override val bot: BotImpl,
    val session: DefaultClientWebSocketSession,
    val next: suspend WaitingHello.(Signal.Hello) -> State?
) : State() {
    override suspend fun invoke(): State? {
        while (true) {
            val frame = session.nextFrame() as? Frame.Text ?: continue
            val json = bot.eventDecoder.parseToJsonElement(frame.readText())
            if (checkHandshakeOpcode(json.getOpcode()) == Opcodes.Hello) {
                val hello = bot.eventDecoder.decodeFromJsonElement(Signal.Hello.serializer(), json)
                return next(this, hello)
            }
        }
    }
}

/**
 * 等待并接收 [Ready Event][Ready]
 *
 * [2.鉴权连接](https://bot.q.qq.com/wiki/develop/api/gateway/reference.html#_2-%E9%89%B4%E6%9D%83%E8%BF%9E%E6%8E%A5)
 */
internal class WaitingReadyEvent(
    override val bot: BotImpl,
    private val identify: Signal.Identify,
    private val hello: Signal.Hello.Data,
    private val session: DefaultClientWebSocketSession,
    private val connection: GatewayConnection,
) : State() {
    override suspend fun invoke(): State {
        // 发送 identify
        val identifyJson = bot.eventDecoder.encodeToString(Signal.Identify.serializer(), identify)
        session.send(identifyJson)
        logger.debug("Send identify Successfully.")

        // 等待ready
        logger.debug("Waiting for Signal ready...")
        while (true) {
            val frame = session.nextFrame() as? Frame.Text ?: continue
            val text = frame.readText()
            logger.debug("Waiting ready event : received frame {}", text)
            val json = bot.eventDecoder.parseToJsonElement(text)
            if (checkHandshakeOpcode(json.getOpcode()) == Opcodes.Dispatch) {
                val dispatchSerializer = resolveDispatchSerializer(json.jsonObject)
                    ?: continue

                val dispatch = bot.eventDecoder.decodeFromJsonElement(dispatchSerializer, json)

                if (dispatch is Ready) {
                    return HeartbeatJob(bot, hello, dispatch.data, session, connection, AtomicLongRef(dispatch.seq))
                }
            }
        }
    }
}


internal class HeartbeatJob(
    override val bot: BotImpl,
    private val hello: Signal.Hello.Data,
    private val readyData: Ready.Data,
    private val session: DefaultClientWebSocketSession,
    private val connection: GatewayConnection,
    private val seq: AtomicLongRef,
) : State() {
    override suspend fun invoke(): State {
        // 心跳随当前 WebSocket 会话退出，恢复时另行创建。
        createHeartbeatJob(seq)
        val sessionInfo = SessionInfo(seq, readyData)

        // next: process event
        return CreateClient(bot, sessionInfo, session, connection)
    }


    private fun createHeartbeatJob(seq: AtomicLongRef): Job {
        val heartbeatInterval = hello.heartbeatInterval

        fun getHelloInterval(): Duration {
            val r = Random.nextLong(5000)
            return if (r > heartbeatInterval) Duration.ZERO else (heartbeatInterval - r).milliseconds
        }

        // heartbeat Job
        return session.launch(CoroutineName("bot.${bot.ticket.appId}.heartbeat")) {
            val serializer = Signal.Heartbeat.serializer()
            while (isActive) {
                val timeMillis = getHelloInterval()
                if (logger.isTraceEnabled) {
                    logger.trace("Heartbeat next delay interval: {}", timeMillis.toString())
                }
                delay(timeMillis)
                val hb = Signal.Heartbeat(seq.value.takeIf { it >= 0 })
                session.send(bot.eventDecoder.encodeToString(serializer, hb))
            }
        }
    }
}


/**
 * 创建 [ClientImpl]
 */
internal class CreateClient(
    override val bot: BotImpl,
    private val botClientSession: SessionInfo,
    private val session: DefaultClientWebSocketSession,
    private val connection: GatewayConnection,
) : State() {
    override suspend fun invoke(): State {
        val client = bot.ClientImpl(
            botClientSession.readyData,
            botClientSession,
            session
        )

        logger.debug("Current client: {}", client)

        bot.publishClient(connection, client)

        // next: receive events
        return ReceiveEvent(bot, client)
    }
}

/**
 * 从 [session][BotImpl.ClientImpl.wsSession] 中尝试接收并处理下一个事件。
 */
internal class ReceiveEvent(
    override val bot: BotImpl,
    private val client: ClientImpl,
) : State() {
    // 收到明确的重连指令时，由外层循环释放旧请求后再获取网关。
    var resumeRequested = false
        private set

    @Suppress("ReturnCount")
    override suspend fun invoke(): State? {
        val session = client.wsSession
        val seq = client.sessionInfo.seq
        val frame = session.nextFrame()

        try {
            logger.trace("Received next frame: {}", frame)
            val raw = (frame as? Frame.Text)?.readText() ?: run {
                logger.debug("Not Text frame {}, skip.", frame)
                return this
            }
            logger.debug("Received text frame raw: {}", raw)
            val json = bot.eventDecoder.parseToJsonElement(raw)
            when (val opcode = json.getOpcode()) {
                Opcodes.Dispatch -> {
                    // event
                    val serializer = resolveDispatchSerializer(
                        json = json.jsonObject,
                        allowNameMissing = true
                    )

                    val dispatch = if (serializer != null) {
                        bot.eventDecoder.decodeFromJsonElement(serializer, json)
                    } else {
                        // 未知的事件类型
                        val disSeq = json.tryGetSeq() ?: seq.value
                        val id = json.tryGetId()

                        Signal.Dispatch.Unknown(id, disSeq, json, raw).also {
                            val t =
                                kotlin.runCatching {
                                    json.jsonObject[Signal.Dispatch.DISPATCH_CLASS_DISCRIMINATOR]
                                        ?.jsonPrimitive
                                        ?.content
                                }.getOrNull()

                            logger.warn("Unknown event type {}, decode it as Unknown event: {}", t, it)
                        }
                    }

                    logger.debug("Received dispatch: {}", dispatch)
                    val dispatchSeq = dispatch.seq

                    // 推送事件
                    bot.emitEvent(dispatch, raw)

                    // seq留下最大值
                    val currentSeq = seq.updateAndGet { pref -> max(pref, dispatchSeq) }
                    logger.trace("Current seq: {}", currentSeq)
                }

                Opcodes.Reconnect -> {
                    // 重新连接
                    logger.debug("Received reconnect signal. Do Resume.")
                    resumeRequested = true
                    return null
                }

                Opcodes.InvalidSession -> {
                    logger.warn("Gateway rejected the session. Reconnecting with identify.")
                    return null
                }

                else -> {
                    logger.debug("Received other signal with opcode: {}, raw: {}", opcode, raw)
                }
            }
        } catch (serEx: SerializationException) {
            logger.error("Serialization exception: {}", serEx.message, serEx)
        } catch (other: Throwable) {
            @Suppress("InstanceOfCheckForException")
            if (other is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            logger.error("Exception: {}", other.message, other)
        }

        // next: self
        return this
    }
}

/**
 * [恢复连接](https://bot.q.qq.com/wiki/develop/api/gateway/reference.html#_4-%E6%81%A2%E5%A4%8D%E8%BF%9E%E6%8E%A5)
 *
 * 有很多原因都会导致连接断开，断开之后短时间内重连会补发中间遗漏的事件，以保障业务逻辑的正确性。
 * 断开重连不需要发送Identify请求。在连接到 Gateway 之后，需要发送 Opcode 6 Resume消息
 *
 */
internal class Resume(
    override val bot: BotImpl,
    private val previous: SessionInfo,
    private val connection: GatewayConnection,
    private val gateway: GatewayInfo,
) : State() {
    override suspend fun invoke(): State {
        val newSession = connection.ws(gateway)

        return WaitingHello(bot, newSession) { hello ->
            val data = Signal.Resume.Data(bot.qqBotToken, previous.readyData.sessionId, previous.seq.value)
            val resumeSignal = Signal.Resume(data)
            session.send(bot.eventDecoder.encodeToString(Signal.Resume.serializer(), resumeSignal))
            HeartbeatJob(bot, hello.data, previous.readyData, session, connection, previous.seq)
        }
    }
}

private suspend fun GatewayConnection.ws(gateway: GatewayInfo): DefaultClientWebSocketSession {
    val ready = CompletableDeferred<DefaultClientWebSocketSession>()
    // 请求跟随网关任务运行，等待连接超时或 Bot 停止时都能清理它。
    val request = scope.launch {
        try {
            wsClient.webSocket({ url(gateway.url) }) {
                val sessionJob = this.coroutineContext[Job]!!
                try {
                    ready.complete(this)
                    // 断线后先处理已收到的消息，再结束请求。
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { sessionJob.cancelAndJoin() }
                }
            }
        } catch (failure: Throwable) {
            ready.completeExceptionally(failure)
        }
    }
    owner = request
    request.invokeOnCompletion { failure ->
        ready.completeExceptionally(failure ?: IllegalStateException("Gateway closed before session publication"))
    }
    return ready.await()
}
