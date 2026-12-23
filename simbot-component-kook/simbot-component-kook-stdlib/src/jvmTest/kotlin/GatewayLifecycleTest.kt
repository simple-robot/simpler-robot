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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import love.forte.simbot.kook.event.Event
import love.forte.simbot.kook.stdlib.*
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

/**
 * 检查 Bot 启动、重启或连接失败后，旧连接是否及时关闭。
 * 本机网络请求需要真实时间，因此用 runTest 限制整个测试的运行时间。
 */
class GatewayLifecycleTest {
    /**
     * 多个调用方同时启动 Bot 时，每次只执行一个启动请求。
     */
    @Test
    fun concurrentStartsAreSerialized() = runTest(timeout = 15.seconds) {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val requests = AtomicInteger()
        withGateway(me = {
            requests.incrementAndGet()
            entered.complete(Unit)
            release.await()
            ME
        }) { fixture ->
            val first = async { fixture.bot.start() }
            entered.await()
            val second = async(start = CoroutineStart.UNDISPATCHED) { fixture.bot.start() }
            assertEquals(1, requests.get())
            release.complete(Unit)
            awaitAll(first, second)
            assertEquals(2, fixture.gatewayRequests.get())
        }
    }

    /**
     * 取消启动后应释放这次连接占用的资源，并允许重新启动。
     */
    @Test
    fun callerCancellationAllowsRetry() = runTest(timeout = 15.seconds) {
        val entered = CompletableDeferred<Unit>()
        withGateway(me = {
            if (entered.complete(Unit)) awaitCancellation()
            ME
        }) { fixture ->
            val starting = launch { fixture.bot.start(cancelBotOnFailure = false) }
            entered.await()
            starting.cancelAndJoin()
            assertFalse(fixture.bot.isStarted)
            assertEquals(0, fixture.gatewayRequests.get())
            fixture.bot.start()
            assertTrue(fixture.bot.isStarted)
        }
    }

    /**
     * 获取用户信息失败后应清理连接，并允许重新启动。
     */
    @Test
    fun userLookupFailureCanBeRetried() = runTest(timeout = 15.seconds) {
        val requests = AtomicInteger()
        withGateway(me = { if (requests.getAndIncrement() == 0) "{}" else ME }) { fixture ->
            assertFails { fixture.bot.start(cancelBotOnFailure = false) }
            assertFalse(fixture.bot.isStarted)
            assertEquals(0, fixture.gatewayRequests.get())
            fixture.bot.start()
            assertEquals("bot", fixture.bot.botUserInfo.id)
        }
    }

    /**
     * 即使服务器一直不回应连接请求，取消启动也应关闭 TCP 连接。
     */
    @Test
    fun cancelDuringUnresponsiveUpgrade() = runTest(timeout = 15.seconds) {
        val serverSocket = withContext(Dispatchers.IO) {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        }

        serverSocket.use { server ->
            server.soTimeout = 5_000
            val bot = testBot { server.localPort }
            try {
                coroutineScope {
                    val starting = async { bot.start(cancelBotOnFailure = false) }
                    withContext(Dispatchers.IO) {
                        server.accept().use { peer ->
                            peer.soTimeout = 5_000
                            val input = peer.getInputStream().bufferedReader()
                            // 等服务器收到请求再取消，随后检查客户端是否已断开。
                            assertTrue(input.lineSequence().any { it.isEmpty() })
                            bot.cancel()
                            assertNull(input.readLine())
                        }
                    }
                    assertFailsWith<CancellationException> { starting.await() }
                    assertFalse(bot.isStarted)
                }
            } finally {
                bot.cancel()
                bot.join()
            }
        }
    }

    /**
     * 服务器第二次接受 TCP 连接后一直不回应。超时后，Bot 应再次连接并继续接收事件。
     */
    @Test
    fun reconnectAfterUpgradeTimeout() = runTest(timeout = 15.seconds) {
        val socket = withContext(Dispatchers.IO) {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        }
        socket.use { server ->
            withGateway(configure = { wsConnectTimeout = 2_000 }, secondPort = server.localPort) {
                it.verifyRecovery()
                withContext(Dispatchers.IO) {
                    server.soTimeout = 5_000
                    server.accept().use { peer ->
                        peer.soTimeout = 5_000
                        val input = peer.getInputStream().bufferedReader()
                        assertTrue(input.lineSequence().any { it.isEmpty() })
                        assertNull(input.readLine())
                    }
                }
            }
        }
    }

    /**
     * 取消启动请求应保留原连接。真正重启时，应等原连接清理完毕。
     */
    @Test
    fun replacementWaitsForOldEventCleanup() = runTest(timeout = 15.seconds) {
        withGateway { fixture ->
            val entered = CompletableDeferred<Event<*>>()
            val cleaning = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val nextProcessor = CompletableDeferred<Event<*>>()
            val normal = CompletableDeferred<Event<*>>()
            val bot = fixture.bot
            bot.subscribe(SubscribeSequence.PREPARE) { _ ->
                if (entered.complete(this)) {
                    try {
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) {
                            cleaning.complete(Unit)
                            release.await()
                        }
                    }
                }
            }
            bot.subscribe(SubscribeSequence.PREPARE) { _ -> nextProcessor.complete(this) }
            bot.subscribe(SubscribeSequence.NORMAL) { _ -> normal.complete(this) }
            try {
                bot.start()
                val oldEvent = entered.await()
                launch {
                    currentCoroutineContext().job.cancel()
                    bot.start()
                }.join()
                assertTrue(bot.isActive)
                assertFalse(cleaning.isCompleted)

                val replacement = async { bot.start() }
                cleaning.await()
                assertFalse(replacement.isCompleted)
                assertEquals(1, fixture.gatewayRequests.get())
                release.complete(Unit)
                replacement.await()
                assertNotSame(oldEvent, nextProcessor.await())
                assertSame(nextProcessor.await(), normal.await())
                bot.cancel()
                bot.join()
                assertTrue(bot.isStarted)
            } finally {
                release.complete(Unit)
            }
        }
    }

    /**
     * 等待服务器发来 HELLO 时关闭 Bot，应同时关闭刚建立的连接。
     */
    @Test
    fun cancelDuringHandshakeClosesSession() = runTest(timeout = 15.seconds) {
        withGateway(sendHello = false) { fixture ->
            val starting = async { fixture.bot.start(cancelBotOnFailure = false) }
            fixture.connected.await()
            fixture.bot.cancel()
            assertFailsWith<CancellationException> { starting.await() }
            fixture.closed.await()
            assertFalse(fixture.bot.isStarted)
            assertEquals(1, fixture.gatewayRequests.get())
        }
    }

    /**
     * 获取网关地址时遇到临时故障，重试成功后应继续收到事件。
     */
    @Test
    fun reconnectAfterTemporaryFailure() = runTest(timeout = 15.seconds) {
        withGateway(onRequest = { if (it == 2) HttpStatusCode.RequestTimeout else null }) {
            it.verifyRecovery()
        }
    }

    /**
     * 默认情况下，重连遇到无法恢复的故障时应关闭 Bot。
     */
    @Test
    fun permanentGatewayFailureStopsBot() = runTest(timeout = 15.seconds) {
        withGateway(onRequest = { if (it == 2) HttpStatusCode.Forbidden else null }) {
            it.reconnect()
            it.bot.join()
            assertFalse(it.bot.isActive)
            assertEquals(2, it.gatewayRequests.get())
        }
    }

    /**
     * 开启持续重试后，即使遇到默认会关闭 Bot 的故障，也应再次尝试连接。
     */
    @Test
    fun retryPermanentGatewayFailure() = runTest(timeout = 15.seconds) {
        withGateway(
            configure = { gatewayFailurePolicy = GatewayFailurePolicy.ALWAYS_RETRY },
            onRequest = { if (it == 2) HttpStatusCode.Forbidden else null }
        ) {
            it.verifyRecovery()
        }
    }

    /**
     * 重启时应先取消尚未完成的网关地址查询，再建立新连接。
     */
    @Test
    fun restartCancelsPendingReconnect() = runTest(timeout = 15.seconds) {
        val entered = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        withGateway(onRequest = {
            if (it == 2) {
                entered.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
            null
        }) {
            it.reconnect()
            entered.await()
            it.bot.start()
            cancelled.await()
            assertEquals(3, it.gatewayRequests.get())
        }
    }

    private suspend fun GatewayFixture.reconnect() {
        bot.start()
        connected.await().send("""{"s":5}""")
    }

    private suspend fun GatewayFixture.verifyRecovery() {
        val events = Channel<Unit>(Channel.UNLIMITED)
        bot.subscribe(SubscribeSequence.PREPARE) { _ -> events.send(Unit) }
        bot.start()
        events.receive()
        connected.await().send("""{"s":5}""")
        events.receive()
        assertTrue(bot.isActive)
        assertEquals(3, gatewayRequests.get())
    }

    private suspend fun withGateway(
        sendHello: Boolean = true,
        me: suspend () -> String = { ME },
        configure: BotConfiguration.() -> Unit = {},
        onRequest: suspend (Int) -> HttpStatusCode? = { null },
        secondPort: Int? = null,
        block: suspend CoroutineScope.(GatewayFixture) -> Unit
    ) {
        val fixture = GatewayFixture(sendHello, me, configure, onRequest, secondPort)

        try {
            coroutineScope { block(fixture) }
        } finally {
            fixture.bot.cancel()
            fixture.bot.join()
            fixture.server.stop(0, 0)
        }
    }

    private class GatewayFixture(
        sendHello: Boolean,
        me: suspend () -> String,
        configure: BotConfiguration.() -> Unit,
        onRequest: suspend (Int) -> HttpStatusCode?,
        secondPort: Int?
    ) {
        val gatewayRequests = AtomicInteger()
        val connected = CompletableDeferred<WebSocketSession>()
        val closed = CompletableDeferred<Unit>()
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/gateway") {
                    send(Frame.Ping(byteArrayOf()))
                    connected.complete(this)
                    try {
                        if (sendHello) {
                            send("""{"s":1,"d":{"code":0,"session_id":"test"}}""")
                            send("""{"s":0,"sn":1,"d":{"channel_type":"GROUP","type":1,"target_id":"channel","author_id":"user","content":"test","msg_id":"message","msg_timestamp":0,"nonce":"","extra":{}}}""")
                        }
                        for (frame in incoming) {
                            if (frame is Frame.Text) send("""{"s":3}""")
                        }
                    } finally {
                        closed.complete(Unit)
                    }
                }
            }
        }.start()

        val bot = testBot(me, configure, { onRequest(gatewayRequests.incrementAndGet()) }) {
            if (secondPort != null && gatewayRequests.get() == 2) secondPort
            else server.engine.resolvedConnectors().first().port
        }
    }

    private companion object {
        private const val ME =
            """{"id":"bot","username":"bot","identify_num":"0001","online":true,"status":1,"avatar":"","bot":true,"mobile_verified":false}"""

        private fun testBot(
            me: suspend () -> String = { ME },
            configure: BotConfiguration.() -> Unit = {},
            gatewayFailure: suspend () -> HttpStatusCode? = { null },
            port: suspend () -> Int
        ): Bot =
            BotFactory.create(Ticket.botWsTicket("client", "token"), BotConfiguration().apply {
                configure()
                isCompress = false
                wsEngineFactory = CIO
                clientEngine = MockEngine { request ->
                    val data = if (request.url.encodedPath.endsWith("user/me")) {
                        me()
                    } else {
                        // 直接返回 HTTP 错误。只抛一次异常时，HTTP 客户端可能自行重试成功。
                        gatewayFailure()?.let { return@MockEngine respond("", it) }
                        """{"url":"ws://127.0.0.1:${port()}/gateway"}"""
                    }
                    respond(
                        """{"code":0,"message":"ok","data":$data}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
            })
    }
}
