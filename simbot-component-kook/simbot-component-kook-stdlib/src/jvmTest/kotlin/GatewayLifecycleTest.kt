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
import kotlinx.coroutines.test.runTest
import love.forte.simbot.kook.event.Event
import love.forte.simbot.kook.stdlib.*
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

/**
 * Verifies ownership of gateway connections across starts and failures.
 * Real sockets progress independently of virtual time, so only runTest bounds the coroutine work.
 */
class GatewayLifecycleTest {
    /**
     * Concurrent callers complete one startup at a time.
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
     * Cancelling the startup caller releases its generation and permits retry.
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
     * A failed user lookup leaves no running connection and can be retried.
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
     * Cancellation closes the TCP connection even when the upgrade never receives a response.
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
                            // Wait for the request before cancelling, then require EOF from the client.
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
     * A cancelled caller leaves the old connection intact. A real replacement waits for cleanup.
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
     * Cancelling while HELLO is pending releases the newly opened session.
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

    private suspend fun withGateway(
        sendHello: Boolean = true,
        me: suspend () -> String = { ME },
        block: suspend CoroutineScope.(GatewayFixture) -> Unit
    ) {
        val fixture = GatewayFixture(sendHello, me)

        try {
            coroutineScope { block(fixture) }
        } finally {
            fixture.bot.cancel()
            fixture.bot.join()
            fixture.server.stop(0, 0)
        }
    }

    private class GatewayFixture(sendHello: Boolean, me: suspend () -> String) {
        val gatewayRequests = AtomicInteger()
        val connected = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/gateway") {
                    send(Frame.Ping(byteArrayOf()))
                    connected.complete(Unit)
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

        val bot = testBot(me) {
            gatewayRequests.incrementAndGet()
            server.engine.resolvedConnectors().first().port
        }
    }

    private companion object {
        private const val ME =
            """{"id":"bot","username":"bot","identify_num":"0001","online":true,"status":1,"avatar":"","bot":true,"mobile_verified":false}"""

        private fun testBot(me: suspend () -> String = { ME }, port: suspend () -> Int): Bot =
            BotFactory.create(Ticket.botWsTicket("client", "token"), BotConfiguration().apply {
                isCompress = false
                wsEngineFactory = CIO
                clientEngine = MockEngine { request ->
                    val data = if (request.url.encodedPath.endsWith("user/me")) {
                        me()
                    } else {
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
