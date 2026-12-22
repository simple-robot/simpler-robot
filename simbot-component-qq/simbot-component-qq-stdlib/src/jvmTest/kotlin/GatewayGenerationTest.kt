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
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import love.forte.simbot.qguild.stdlib.Bot
import love.forte.simbot.qguild.stdlib.BotFactory
import love.forte.simbot.qguild.stdlib.SubscribeSequence
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

/**
 * 验证网关连接换代与握手失败后的资源释放。
 */
class GatewayGenerationTest {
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
     * 旧代回调退出后才允许新代开始握手，取消的事件不会继续分发。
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
     * Bot 在收到 HELLO 前取消，启动方和网关连接均应退出。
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
     * 调用方在等待 READY 时取消启动，已交付的会话应关闭。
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
     * 握手解码失败会关闭本次连接，后续启动可以重试。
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
    test: suspend CoroutineScope.(Bot) -> Unit
) = runBlocking {
    val connections = AtomicInteger()
    val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
        install(WebSockets)
        routing {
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
            wsClientEngineFactory = CIO
            apiClientEngine = MockEngine { request ->
                val response = if (request.url.encodedPath.contains("getAppAccessToken")) {
                    """{"access_token":"test-token","expires_in":7200}"""
                } else {
                    """{"url":"ws://127.0.0.1:$port/gateway"}"""
                }
                respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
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
 * 发送 HELLO 并等待客户端的鉴权或恢复请求。
 */
internal suspend fun WebSocketSession.hello(): String {
    send("""{"op":10,"d":{"heartbeat_interval":60000}}""")
    return (incoming.receive() as Frame.Text).readText()
}

/**
 * 完成首次鉴权。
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
