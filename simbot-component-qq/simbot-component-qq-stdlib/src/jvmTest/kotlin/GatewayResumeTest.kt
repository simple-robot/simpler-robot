/*
 * Copyright (c) 2026. ForteScarlet.
 *
 * This file is part of the Simple Robot Library and is licensed under LGPLv3 or later.
 */

import io.ktor.client.engine.java.Java
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.CloseReason
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.long
import kotlinx.serialization.json.int
import love.forte.simbot.qguild.stdlib.Bot
import love.forte.simbot.qguild.stdlib.BotFactory
import love.forte.simbot.qguild.stdlib.ConfigurableBotConfiguration
import love.forte.simbot.qguild.stdlib.SubscribeSequence
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests gateway session recovery.
 */
class GatewayResumeTest {
    /**
     * Processes frames buffered before the connection closed.
     */
    @Test
    fun bufferedEventsAreProcessedBeforeReconnect() = runBlocking {
        val processing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val events = Channel<Long>(Channel.UNLIMITED)
        val resumedSeq = CompletableDeferred<Long>()
        val connections = AtomicInteger()
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/gateway") {
                    val connection = connections.getAndIncrement()
                    send("""{"op":10,"d":{"heartbeat_interval":60000}}""")
                    val request = Json.parseToJsonElement((incoming.receive() as Frame.Text).readText()).jsonObject
                    if (connection == 0) {
                        send("""{"op":0,"t":"READY","s":1,"d":{"version":"1","session_id":"session","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                        send("""{"op":0,"t":"TEST_UNKNOWN","s":11,"d":{}}""")
                        send("""{"op":0,"t":"TEST_UNKNOWN","s":12,"d":{}}""")
                        close(CloseReason(4009, "reconnect"))
                    } else {
                        resumedSeq.complete(request.getValue("d").jsonObject.getValue("seq").jsonPrimitive.long)
                        for (frame in incoming) if (frame is Frame.Close) break
                    }
                }
            }
        }.start()
        val gateway = "ws://127.0.0.1:${server.engine.resolvedConnectors().first().port}/gateway"
        val bot = BotFactory.create(
            Bot.Ticket("123", "", "secret"),
            ConfigurableBotConfiguration().apply {
                wsClientEngineFactory = Java
                apiClientEngine = MockEngine { request ->
                    val response = if (request.url.encodedPath.contains("getAppAccessToken")) {
                        """{"access_token":"test-token","expires_in":7200}"""
                    } else {
                        """{"url":"$gateway"}"""
                    }
                    respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        )
        bot.subscribe(SubscribeSequence.PRE) { _ ->
            if (seq == 11L) {
                processing.complete(Unit)
                release.await()
            }
            events.send(seq)
        }
        try {
            withTimeout(20_000) {
                bot.start()
                withTimeout(5_000) { processing.await() }
                while (bot.client?.isActive != false) delay(10)
                release.complete(Unit)
                assertEquals(12L, resumedSeq.await())
                assertEquals(11L, events.receive())
                assertEquals(12L, events.receive())
            }
        } finally {
            release.complete(Unit)
            bot.cancel()
            bot.apiClient.close()
            server.stop(0, 0)
        }
    }

    /**
     * Starts a new session when READY has no sequence number.
     */
    @Test
    fun missingReadySequenceRequiresIdentify() = runBlocking {
        val handshakes = Channel<Int>(Channel.UNLIMITED)
        val connections = AtomicInteger()
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/gateway") {
                    val connection = connections.getAndIncrement()
                    send("""{"op":10,"d":{"heartbeat_interval":60000}}""")
                    val request = Json.parseToJsonElement((incoming.receive() as Frame.Text).readText()).jsonObject
                    handshakes.send(request.getValue("op").jsonPrimitive.int)
                    send("""{"op":0,"t":"READY","d":{"version":"1","session_id":"session","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                    if (connection == 0) send("""{"op":7,"d":null}""")
                    for (frame in incoming) if (frame is Frame.Close) break
                }
            }
        }.start()
        val gateway = "ws://127.0.0.1:${server.engine.resolvedConnectors().first().port}/gateway"
        val bot = BotFactory.create(
            Bot.Ticket("123", "", "secret"),
            ConfigurableBotConfiguration().apply {
                wsClientEngineFactory = Java
                apiClientEngine = MockEngine { request ->
                    val response = if (request.url.encodedPath.contains("getAppAccessToken")) {
                        """{"access_token":"test-token","expires_in":7200}"""
                    } else {
                        """{"url":"$gateway"}"""
                    }
                    respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        )
        try {
            withTimeout(20_000) {
                bot.start()
                assertEquals(2, handshakes.receive())
                assertEquals(2, handshakes.receive())
            }
        } finally {
            bot.cancel()
            bot.apiClient.close()
            server.stop(0, 0)
        }
    }

    /**
     * Keeps the last received sequence across repeated disconnects.
     */
    @Test
    fun sequenceSurvivesConsecutiveResumes() = runBlocking {
        val handshakes = Channel<Pair<Boolean, kotlinx.serialization.json.JsonObject>>(Channel.UNLIMITED)
        val events = Channel<Long>(Channel.UNLIMITED)
        val connections = AtomicInteger()
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/gateway") {
                    val connection = connections.getAndIncrement()
                    val noEarlyFrame = withTimeoutOrNull(150) { incoming.receive() } == null
                    send("""{"op":10,"d":{"heartbeat_interval":60000}}""")
                    val request = Json.parseToJsonElement((incoming.receive() as Frame.Text).readText()).jsonObject
                    handshakes.send(noEarlyFrame to request)
                    when (connection) {
                        0 -> send("""{"op":0,"t":"READY","s":10,"d":{"version":"1","session_id":"session-a","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                        1 -> {
                            send("""{"op":0,"t":"TEST_UNKNOWN","s":11,"d":{}}""")
                            send("""{"op":0,"t":"TEST_UNKNOWN","s":12,"d":{}}""")
                            send("""{"op":0,"t":"RESUMED","s":13,"d":""}""")
                        }
                        3 -> send("""{"op":9,"d":true}""")
                        4 -> send("""{"op":0,"t":"READY","s":3,"d":{"version":"1","session_id":"session-b","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                        5 -> send("""{"op":9,"d":false}""")
                        6 -> send("""{"op":0,"t":"READY","s":5,"d":{"version":"1","session_id":"session-c","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                        7 -> close(CloseReason(4007, "invalid sequence"))
                        8 -> send("""{"op":0,"t":"READY","s":7,"d":{"version":"1","session_id":"session-d","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
                    }
                    if (connection in listOf(0, 1, 2, 4, 6, 8)) send("""{"op":7,"d":null}""")
                    for (frame in incoming) if (frame is Frame.Close) break
                }
            }
        }.start()
        val port = server.engine.resolvedConnectors().first().port
        val gateway = "ws://127.0.0.1:$port/gateway"
        val bot = BotFactory.create(
            Bot.Ticket("123", "", "secret"),
            ConfigurableBotConfiguration().apply {
                wsClientEngineFactory = Java
                apiClientEngine = MockEngine { request ->
                    val response = if (request.url.encodedPath.contains("getAppAccessToken")) {
                        """{"access_token":"test-token","expires_in":7200}"""
                    } else {
                        """{"url":"$gateway"}"""
                    }
                    respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        )
        bot.subscribe(SubscribeSequence.PRE) { _ -> events.send(seq) }
        try {
            withTimeout(20_000) {
                bot.start()
                val requests = List(10) { handshakes.receive() }
                requests.forEach { assertTrue(it.first, "No client frame should precede HELLO") }
                assertEquals(listOf(2, 6, 6, 6, 2, 6, 2, 6, 2, 6), requests.map { it.second.getValue("op").jsonPrimitive.int })
                assertEquals(listOf(10L, 13L, 13L, 3L, 5L, 7L), listOf(1, 2, 3, 5, 7, 9).map {
                    requests[it].second.getValue("d").jsonObject.getValue("seq").jsonPrimitive.long
                })
                assertEquals(listOf("session-a", "session-a", "session-a", "session-b", "session-c", "session-d"),
                    listOf(1, 2, 3, 5, 7, 9).map {
                        requests[it].second.getValue("d").jsonObject.getValue("session_id").jsonPrimitive.contentOrNull
                    })
                assertEquals(listOf(11L, 12L, 13L), List(3) { events.receive() })
            }
        } finally {
            bot.cancel()
            bot.apiClient.close()
            server.stop(0, 0)
        }
    }
}
