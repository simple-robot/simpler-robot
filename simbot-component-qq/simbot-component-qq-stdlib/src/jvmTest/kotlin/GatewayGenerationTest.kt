/*
 *     Copyright (c) 2026. ForteScarlet.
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

import io.ktor.client.engine.cio.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.websocket.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.server.websocket.WebSockets
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import love.forte.simbot.qguild.stdlib.*
import love.forte.simbot.qguild.stdlib.internal.BotImpl
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

/**
 * 检查重启和连接失败后是否正确关闭旧连接。
 */
class GatewayGenerationTest {
    /**
     * 连接时服务器返回 HTTP 503，重试后应继续收到事件。
     */
    @Test
    fun unavailableUpgradeRetries() {
        val requests = AtomicInteger()
        val received = CompletableDeferred<Unit>()
        testGateway({ index ->
            if (index == 0) {
                identify()
                send("""{"op":7,"d":null}""")
            } else {
                hello()
                sendEvent(2)
            }
        }, gatewayPath = {
            if (requests.incrementAndGet() == 2) "unavailable" else "gateway"
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> received.complete(Unit) }
            bot.start()
            received.await()
            assertEquals(3, requests.get())
        }
    }

    /**
     * 重连时服务器返回 HTTP 403，默认应关闭 Bot。
     */
    @Test
    fun forbiddenUpgradeStopsBot() {
        val requests = AtomicInteger()
        testGateway({
            identify()
            send("""{"op":7,"d":null}""")
        }, gatewayPath = {
            if (requests.incrementAndGet() == 1) "gateway" else "forbidden"
        }) { bot ->
            bot.start()
            bot.join()
            assertEquals(2, requests.get())
        }
    }

    /**
     * 获取重连地址时遇到一次 HTTP 503，重试后仍应携带断线前的会话和序号。
     */
    @Test
    fun transientGatewayFailurePreservesResumeSequence() {
        val requests = AtomicInteger()
        val resume = CompletableDeferred<JsonObject>()
        val received = CompletableDeferred<Unit>()
        testGateway({ index ->
            if (index == 0) {
                identify()
                sendEvent(41)
                send("""{"op":7,"d":null}""")
            } else {
                resume.complete(Json.parseToJsonElement(hello()).jsonObject)
                send("""{"op":0,"t":"RESUMED","s":42,"d":""}""")
                sendEvent(43)
            }
        }, gatewayStatus = {
            if (requests.incrementAndGet() == 2) HttpStatusCode.ServiceUnavailable else HttpStatusCode.OK
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> if (seq == 43L) received.complete(Unit) }
            bot.start()
            val request = resume.await()
            assertEquals(6, request.getValue("op").jsonPrimitive.int)
            val data = request.getValue("d").jsonObject
            assertEquals("session", data.getValue("session_id").jsonPrimitive.content)
            assertEquals(41L, data.getValue("seq").jsonPrimitive.long)
            received.await()
            assertEquals(3, requests.get())
        }
    }

    /**
     * 服务端拒绝继续连接时，默认终止 Bot。
     */
    @Test
    fun permanentCloseStopsBot() {
        val closeNow = CompletableDeferred<Unit>()
        testGateway({
            identify()
            closeNow.await()
            close(CloseReason(4914, "blocked"))
        }) { bot ->
            bot.start()
            closeNow.complete(Unit)
            bot.join()
            assertFalse(bot.isActive)
            assertNull(bot.client)
        }
    }

    /**
     * 开启持续重试后，即使服务器拒绝连接，Bot 也应重试并在登录成功后继续接收事件。
     */
    @Test
    fun retryPermanentClose() {
        val closeNow = CompletableDeferred<Unit>()
        val received = CompletableDeferred<Long>()
        testGateway({ index ->
            identify()
            if (index == 0) {
                closeNow.await()
                close(CloseReason(4915, "blocked"))
            } else {
                sendEvent(12)
            }
        }, configure = { gatewayFailurePolicy = GatewayFailurePolicy.ALWAYS_RETRY }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> received.complete(seq) }
            bot.start()
            closeNow.complete(Unit)
            assertEquals(12L, received.await())
            assertTrue(bot.isActive)
        }
    }

    /**
     * 单个会话被取消后，网关仍应恢复事件接收。
     */
    @Test
    fun sessionCancellationReconnects() {
        val received = CompletableDeferred<Long>()
        testGateway({ index ->
            if (index == 0) {
                identify()
            } else {
                val request = Json.parseToJsonElement(hello()).jsonObject
                if (request.getValue("op").jsonPrimitive.int == 6) {
                    send("""{"op":0,"t":"RESUMED","s":13,"d":""}""")
                } else {
                    ready()
                }
                sendEvent(14)
            }
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> if (seq == 14L) received.complete(seq) }
            bot.start()
            (bot.client as BotImpl.ClientImpl).wsSession.cancel()
            assertEquals(14L, received.await())
            assertTrue(bot.isActive)
        }
    }

    /**
     * 重启时应取消仍在等待服务器发来 HELLO 的连接，新连接应能收到事件。
     */
    @Test
    fun restartCancelsPendingReconnect() {
        val waiting = CompletableDeferred<Unit>()
        val disconnected = CompletableDeferred<Unit>()
        val received = CompletableDeferred<Long>()
        testGateway({ index ->
            when (index) {
                0 -> {
                    identify()
                    send("""{"op":7,"d":null}""")
                }
                1 -> {
                    waiting.complete(Unit)
                    awaitDisconnect(disconnected)
                }
                else -> {
                    identify()
                    sendEvent(15)
                }
            }
        }, configure = { wsHandshakeTimeoutMillis = null }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> received.complete(seq) }
            bot.start()
            waiting.await()
            bot.start()
            disconnected.await()
            assertEquals(15L, received.await())
        }
    }

    /**
     * 重连时一直收不到服务器的 HELLO，超时后应关闭连接并再次尝试。
     */
    @Test
    fun helloTimeoutDuringRecovery() {
        val disconnected = CompletableDeferred<Unit>()
        val received = CompletableDeferred<Unit>()
        testGateway({ index ->
            when (index) {
                0 -> {
                    identify()
                    send("""{"op":7,"d":null}""")
                }
                1 -> awaitDisconnect(disconnected)
                else -> {
                    hello()
                    send("""{"op":0,"t":"RESUMED","s":2,"d":""}""")
                    sendEvent(3)
                }
            }
        }, configure = { wsHandshakeTimeoutMillis = 2_000 }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> if (seq == 3L) received.complete(Unit) }
            bot.start()
            disconnected.await()
            received.await()
            assertTrue(bot.isActive)
        }
    }

    /**
     * 服务器一直没有确认登录成功（READY）时，Bot 应在超时后关闭连接并允许重试。
     */
    @Test
    fun readyTimeoutClosesSession() {
        val disconnected = CompletableDeferred<Unit>()
        testGateway({ index ->
            if (index == 0) {
                hello()
                awaitDisconnect(disconnected)
            } else {
                identify()
            }
        }, configure = { wsHandshakeTimeoutMillis = 2_000 }) { bot ->
            val failure = assertFailsWith<WebSocketException> { bot.start() }
            assertContains(failure.message.orEmpty(), "handshake timed out")
            disconnected.await()
            assertNull(bot.client)
            bot.start()
            assertTrue(bot.client!!.isActive)
        }
    }

    /**
     * 已取消的启动方不能中断原连接上的事件接收。
     */
    @Test
    fun cancelledCallerKeepsCurrentConnection() {
        val trigger = CompletableDeferred<Unit>()
        val received = CompletableDeferred<Long>()
        testGateway({
            identify()
            trigger.await()
            sendEvent(11)
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> received.complete(seq) }
            bot.start()
            val previous = bot.client!!
            launch {
                currentCoroutineContext().job.cancel()
                bot.start()
            }.join()
            trigger.complete(Unit)
            assertEquals(11L, received.await())
            assertSame(previous, bot.client)
        }
    }

    /**
     * 等旧连接上的回调退出后才能建立新连接。已取消的事件不会再传给后续处理器。
     */
    @Test
    fun restartWaitsForPreviousGeneration() {
        val processing = CompletableDeferred<Unit>()
        val cleaning = CompletableDeferred<Unit>()
        val staleDelivery = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val connections = AtomicInteger()
        testGateway({ index ->
            connections.incrementAndGet()
            identify()
            if (index == 0) sendEvent(11)
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ ->
                processing.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        cleaning.complete(Unit)
                        release.await()
                    }
                }
            }
            bot.subscribe(SubscribeSequence.PRE) { _ -> staleDelivery.complete(Unit) }
            bot.subscribe(SubscribeSequence.NORMAL) { _ -> staleDelivery.complete(Unit) }
            bot.start()
            processing.await()
            val previous = bot.client!!
            val restarts = List(2) { async { bot.start() } }
            try {
                cleaning.await()
                assertEquals(1, connections.get())
                assertTrue(restarts.none { it.isCompleted })
            } finally {
                release.complete(Unit)
            }
            restarts.awaitAll()
            assertFalse(staleDelivery.isCompleted)
            assertEquals(3, connections.get())
            assertFalse(previous.isActive)
            assertTrue(bot.client!!.isActive)
        }
    }

    /**
     * 收到服务器的 HELLO 前关闭 Bot，应同时结束启动任务并关闭连接。
     */
    @Test
    fun botCancellationStopsHandshake() {
        val connected = CompletableDeferred<Unit>()
        val disconnected = CompletableDeferred<Unit>()
        testGateway({
            connected.complete(Unit)
            awaitDisconnect(disconnected)
        }) { bot ->
            val start = async { bot.start() }
            connected.await()
            bot.cancel()
            assertFailsWith<CancellationException> { start.await() }
            disconnected.await()
            assertNull(bot.client)
        }
    }

    /**
     * 等待服务器确认登录成功（READY）时取消启动，应关闭已经建立的连接。
     */
    @Test
    fun callerCancellationStopsHandshake() {
        val identified = CompletableDeferred<Unit>()
        val disconnected = CompletableDeferred<Unit>()
        testGateway({
            hello()
            identified.complete(Unit)
            awaitDisconnect(disconnected)
        }) { bot ->
            val start = launch { bot.start() }
            identified.await()
            start.cancelAndJoin()
            disconnected.await()
            assertTrue(bot.isActive)
            assertNull(bot.client)
        }
    }

    /**
     * Bot 取消时，首次令牌请求和等待它的启动方均应退出。
     */
    @Test
    fun cancellationStopsInitialTokenRequest() = cancelInitialTokenRequest(cancelBot = true)

    /**
     * 取消启动方后，首次令牌请求随之结束，Bot 可继续使用。
     */
    @Test
    fun callerCancellationStopsInitialTokenRequest() = cancelInitialTokenRequest(cancelBot = false)

    private fun cancelInitialTokenRequest(cancelBot: Boolean) = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val bot = BotFactory.create(Bot.Ticket("123", "", "secret")) {
            disableWs = true
            apiClientEngine = MockEngine {
                entered.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    stopped.complete(Unit)
                }
            }
        }
        val starting = async { bot.start() }
        try {
            withTimeout(5.seconds) {
                entered.await()
                if (cancelBot) {
                    bot.cancel()
                    assertFailsWith<CancellationException> { starting.await() }
                    bot.join()
                } else {
                    starting.cancelAndJoin()
                    assertTrue(bot.isActive)
                }
                stopped.await()
            }
        } finally {
            starting.cancelAndJoin()
            bot.cancel()
            bot.join()
        }
    }

    /**
     * 无法解析服务器的第一条消息时，应关闭连接并允许重新启动。
     */
    @Test
    fun failedHandshakeClosesSessionBeforeRetry() {
        val disconnected = CompletableDeferred<Unit>()
        testGateway({ index ->
            if (index == 0) {
                send("malformed hello")
                awaitDisconnect(disconnected)
            } else {
                identify()
            }
        }) { bot ->
            assertFails { bot.start() }
            disconnected.await()
            assertNull(bot.client)
            bot.start()
            assertTrue(bot.client!!.isActive)
        }
    }
}

/**
 * 在本机网关上执行测试，按连接顺序从零开始编号。HTTP 请求由 MockEngine 处理。
 */
internal fun testGateway(
    gateway: suspend WebSocketSession.(Int) -> Unit,
    configure: ConfigurableBotConfiguration.() -> Unit = {},
    gatewayStatus: () -> HttpStatusCode = { HttpStatusCode.OK },
    gatewayPath: () -> String = { "gateway" },
    test: suspend CoroutineScope.(Bot) -> Unit
) = runBlocking {
    val connections = AtomicInteger()
    val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
        install(WebSockets)
        routing {
            get("/forbidden") { call.respond(HttpStatusCode.Forbidden) }
            get("/unavailable") { call.respond(HttpStatusCode.ServiceUnavailable) }
            webSocket("/gateway") {
                gateway(connections.getAndIncrement())
                // 脚本结束后维持连接，直到客户端关闭或发起重连。
                for (frame in incoming) if (frame is Frame.Close) break
            }
        }
    }.start()
    try {
        val port = server.engine.resolvedConnectors().first().port
        val bot = BotFactory.create(Bot.Ticket("123", "", "secret")) {
            configure()
            wsClientEngineFactory = CIO
            apiClientEngine = MockEngine { request ->
                val headers = headersOf(HttpHeaders.ContentType, "application/json")
                if (request.url.encodedPath.contains("getAppAccessToken")) {
                    respond("""{"access_token":"test-token","expires_in":7200}""", headers = headers)
                } else {
                    val status = gatewayStatus()
                    val body = if (status.isSuccess()) {
                        """{"url":"ws://127.0.0.1:$port/${gatewayPath()}"}"""
                    } else {
                        """{"code":50000,"message":"unavailable"}"""
                    }
                    respond(body, status, headers)
                }
            }
        }
        try {
            withTimeout(20.seconds) { test(bot) }
        } finally {
            bot.cancel()
            bot.join()
        }
    } finally {
        server.stop(0, 0)
    }
}

/**
 * 发送 HELLO，等待客户端登录或恢复之前的会话。
 */
internal suspend fun WebSocketSession.hello(): String {
    send("""{"op":10,"d":{"heartbeat_interval":60000}}""")
    return (incoming.receive() as Frame.Text).readText()
}

/**
 * 模拟服务器确认首次登录成功。
 */
internal suspend fun WebSocketSession.identify() {
    hello()
    ready()
}

/**
 * 向客户端确认会话和初始序号。
 */
internal suspend fun WebSocketSession.ready(session: String = "session", seq: Int = 1) {
    send("""{"op":0,"t":"READY","s":$seq,"d":{"version":"1","session_id":"$session","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
}

/**
 * 发送指定序号的事件。
 */
internal suspend fun WebSocketSession.sendEvent(seq: Int) {
    send("""{"op":0,"t":"TEST_UNKNOWN","s":$seq,"d":{}}""")
}

/**
 * 从服务端确认客户端断开。
 */
internal suspend fun WebSocketSession.awaitDisconnect(disconnected: CompletableDeferred<Unit>) {
    try {
        for (frame in incoming) if (frame is Frame.Close) break
    } finally {
        disconnected.complete(Unit)
    }
}
