/*
 * Copyright (c) 2026. ForteScarlet.
 *
 * This file is part of the Simple Robot Library and is licensed under LGPLv3 or later.
 */

import io.ktor.websocket.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import love.forte.simbot.qguild.stdlib.SubscribeSequence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tests gateway session recovery.
 */
class GatewayResumeTest {
    /**
     * A failed resume handshake releases the client published by the previous session.
     */
    @Test
    fun failedResumeClearsPreviousClient() {
        val disconnected = CompletableDeferred<Unit>()
        testGateway({ index ->
            if (index == 0) {
                identify()
                send("""{"op":7,"d":null}""")
            } else {
                send("""{"op":10,"d":null}""")
                awaitDisconnect(disconnected)
            }
        }) { bot ->
            bot.start()
            disconnected.await()
            bot.cancel()
            bot.join()
            assertNull(bot.client)
        }
    }

    /**
     * Processes frames buffered before the connection closed.
     */
    @Test
    fun bufferedEventsAreProcessedBeforeReconnect() {
        val processing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val events = Channel<Long>(Channel.UNLIMITED)
        val resumedSeq = CompletableDeferred<Long>()
        testGateway({ index ->
            if (index == 0) {
                identify()
                sendEvent(11)
                // Keep event 12 buffered while the client is processing event 11.
                processing.await()
                sendEvent(12)
                close(CloseReason(4009, "reconnect"))
            } else {
                val request = Json.parseToJsonElement(hello()).jsonObject
                resumedSeq.complete(request.getValue("d").jsonObject.getValue("seq").jsonPrimitive.long)
            }
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ ->
                if (seq == 11L) {
                    processing.complete(Unit)
                    release.await()
                }
                events.send(seq)
            }
            bot.start()
            processing.await()
            while (bot.client?.isActive != false) {
                delay(10.milliseconds)
            }
            release.complete(Unit)
            assertEquals(12L, resumedSeq.await())
            assertEquals(11L, events.receive())
            assertEquals(12L, events.receive())
        }
    }

    /**
     * Starts a new session when READY has no sequence number.
     */
    @Test
    fun missingReadySequenceRequiresIdentify() {
        val handshakes = Channel<Int>(Channel.UNLIMITED)
        testGateway({ index ->
            val request = Json.parseToJsonElement(hello()).jsonObject
            handshakes.send(request.getValue("op").jsonPrimitive.int)
            send("""{"op":0,"t":"READY","d":{"version":"1","session_id":"session","user":{"id":"bot","username":"bot"},"shard":[0,1]}}""")
            if (index == 0) send("""{"op":7,"d":null}""")
        }) { bot ->
            bot.start()
            assertEquals(2, handshakes.receive())
            assertEquals(2, handshakes.receive())
        }
    }

    /**
     * Keeps the last received sequence across repeated disconnects.
     */
    @Test
    fun sequenceSurvivesConsecutiveResumes() {
        val handshakes = Channel<Pair<Boolean, JsonObject>>(Channel.UNLIMITED)
        val events = Channel<Long>(Channel.UNLIMITED)
        testGateway({ index ->
            val noEarlyFrame = withTimeoutOrNull(150.milliseconds) { incoming.receive() } == null
            handshakes.send(noEarlyFrame to Json.parseToJsonElement(hello()).jsonObject)
            when (index) {
                0 -> ready("session-a", 10)
                1 -> {
                    sendEvent(11)
                    sendEvent(12)
                    send("""{"op":0,"t":"RESUMED","s":13,"d":""}""")
                }
                3 -> send("""{"op":9,"d":true}""")
                4 -> ready("session-b", 3)
                5 -> send("""{"op":9,"d":false}""")
                6 -> ready("session-c", 5)
                7 -> close(CloseReason(4007, "invalid sequence"))
                8 -> ready("session-d", 7)
            }
            if (index in listOf(0, 1, 2, 4, 6, 8)) send("""{"op":7,"d":null}""")
        }) { bot ->
            bot.subscribe(SubscribeSequence.PRE) { _ -> events.send(seq) }
            bot.start()
            val requests = List(10) {
                val [noEarlyFrame, request] = handshakes.receive()
                assertTrue(noEarlyFrame, "No client frame should precede HELLO")
                request
            }
            val opcodes = requests.map { it.getValue("op").jsonPrimitive.int }
            assertEquals(listOf(2, 6, 6, 6, 2, 6, 2, 6, 2, 6), opcodes)
            val resumes = requests.filterIndexed { index, _ -> opcodes[index] == 6 }
                .map { it.getValue("d").jsonObject }
            assertEquals(listOf(10L, 13L, 13L, 3L, 5L, 7L), resumes.map { it.getValue("seq").jsonPrimitive.long })
            assertEquals(
                listOf("session-a", "session-a", "session-a", "session-b", "session-c", "session-d"),
                resumes.map { it.getValue("session_id").jsonPrimitive.content }
            )
            assertEquals(listOf(11L, 12L, 13L), List(3) { events.receive() })
        }
    }
}
