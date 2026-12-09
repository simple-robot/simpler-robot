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

package love.forte.simbot.component.qgguild.test

import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import love.forte.simbot.application.interceptors
import love.forte.simbot.application.listeners
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.qguild.event.QGC2CMessageCreateEvent
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.component.qguild.internal.event.QGC2CMessageCreateEventImpl
import love.forte.simbot.component.qguild.message.*
import love.forte.simbot.event.MessageSentEvent
import love.forte.simbot.event.process
import love.forte.simbot.interception.MessageSendContext
import love.forte.simbot.interception.onMessageSend
import love.forte.simbot.qguild.event.C2CMessageCreate
import kotlin.test.*
import kotlin.time.Duration.Companion.milliseconds

/**
 * 验证 QQ 单聊流式发送与消息拦截的交互。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QGStreamMessageInteractionTests : AbstractInteractionTests() {
    /**
     * 正文间隔作用于每对相邻元素，包括空字符串。
     */
    @Test
    fun pacedChunksWaitBetweenAllElements() = runTest {
        val message = QGStreamMessage.textChunks(listOf("", "A", "", " ", ""), 650.milliseconds)
        val emitted = mutableListOf<Pair<Long, String>>()
        message.content.asFlow().collect { emitted += testScheduler.currentTime to it }

        assertEquals(listOf(0L to "", 650L to "A", 1300L to "", 1950L to " ", 2600L to ""), emitted)
        assertEquals(2600L, testScheduler.currentTime)
    }

    /**
     * 好友发送收集拦截器替换后的正文，并在结束片成功后派发一次通知。
     */
    @Test
    fun friendSendCollectsReplacementAndNotifiesOnce() = runTest {
        val original = QGStreamMessage.text(flow { error("The original stream must stay uncollected") })
        val chunks = listOf("A", "", "C")
        val replacement = QGStreamMessage.textChunks(chunks)
        val requests = mutableListOf<JsonObject>()
        val requestTimes = mutableListOf<Long>()
        val events = mutableListOf<MessageSentEvent>()
        var interceptions = 0
        val dispatcher = StandardTestDispatcher(testScheduler)
        val app = app(dispatcher, mockClientDispatcher = dispatcher) { request ->
            requestTimes += testScheduler.currentTime
            requests += request.streamFrame()
            streamResponse("stream")
        }
        val bot = app.bot() as QGBotImpl
        try {
            val friend = event(bot).content()
            app.listeners { process<MessageSentEvent> { events += it } }
            app.interceptors {
                onMessageSend { _, context, chain ->
                    interceptions++
                    assertIs<MessageSendContext.Send>(context)
                    assertSame(friend, context.source)
                    assertEquals(QGMessageSendTarget.user("user".ID), context.destination)
                    assertSame(original, assertIs<QGStreamInteractionMessage>(context.message).message)
                    chain.proceed(context.withMessage(QGStreamInteractionMessage.create(replacement)))
                }
            }

            val receipt = assertIs<QGSingleIdMessageReceipt>(friend.send(original))
            runCurrent()

            assertEquals("stream".ID, receipt.id)
            assertEquals(1, interceptions)
            assertFrames(requests, "stream", sequence = 1, contentType = "text", chunks = chunks)
            assertEquals(listOf(0L, 0L, 0L), requestTimes)

            val event = events.single()
            assertSame(receipt, event.receipt)
            assertSame(original, assertIs<QGStreamInteractionMessage>(event.context.originalMessage).message)
            assertSame(replacement, assertIs<QGStreamInteractionMessage>(event.context.message).message)
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    /**
     * 同一事件的每次回复各占用一个消息序号，分片沿用该序号。
     */
    @Test
    fun eventReplyReusesOneSequencePerStream() = runTest {
        val requests = mutableListOf<JsonObject>()
        val chunks = listOf("A", "B", "C")
        val message = QGStreamMessage.markdownChunks(chunks)
        var interceptions = 0
        testMessageSend<QGC2CMessageCreateEvent, MessageSendContext.Reply>(
            mockClient = { request ->
                val stream = "stream-${requests.size / chunks.size + 1}"
                requests += request.streamFrame()
                streamResponse(stream)
            },
            prepare = { event(it) },
            listener = { event, context, _, _ ->
                interceptions++
                assertSame(event, context.source)
                assertEquals(QGMessageSendTarget.user("user".ID), context.destination)
                assertSame(message, assertIs<QGStreamInteractionMessage>(context.message).message)
                context
            },
        ) { event, _ ->
            assertEquals("stream-1".ID, assertIs<QGSingleIdMessageReceipt>(event.reply(message)).id)
            assertEquals("stream-2".ID, assertIs<QGSingleIdMessageReceipt>(event.reply(message)).id)
        }

        assertEquals(2, interceptions)
        assertEquals(6, requests.size)
        assertFrames(requests.take(3), "stream-1", sequence = 1, contentType = "markdown", chunks = chunks)
        assertFrames(requests.drop(3), "stream-2", sequence = 2, contentType = "markdown", chunks = chunks)
    }

    /**
     * 短路时正文来源保持未收集。
     */
    @Test
    fun shortCircuitedSendAndReplyLeaveSourceUncollected() = runTest {
        val message = QGStreamMessage.text(flow { error("A short circuit must not collect the stream") })
        val receipt = object : QGMessageReceipt {}
        val app = app { error("A short circuit must not make requests") }
        val bot = app.bot() as QGBotImpl
        try {
            app.interceptors {
                onMessageSend { _, context, _ ->
                    assertSame(message, assertIs<QGStreamInteractionMessage>(context.message).message)
                    receipt
                }
            }
            val event = event(bot)
            assertSame(receipt, event.content().send(message))
            assertSame(receipt, event.reply(message))
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    /**
     * 正文来源暂停时，前一元素已发送，最新元素等待确定是否为末片。
     */
    @Test
    fun pausedSourceKeepsLatestElementPending() = runTest {
        val requests = mutableListOf<JsonObject>()
        val firstSeen = CompletableDeferred<Unit>()
        val finishSource = CompletableDeferred<Unit>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val app = app(dispatcher, mockClientDispatcher = dispatcher) { request ->
            requests += request.streamFrame()
            firstSeen.complete(Unit)
            streamResponse("stream")
        }
        val bot = app.bot() as QGBotImpl
        try {
            val sending = async {
                event(bot).reply(QGStreamMessage.text(flow {
                    emit("A")
                    emit("B")
                    finishSource.await()
                    emit("C")
                }))
            }
            firstSeen.await()
            runCurrent()
            assertEquals(1, requests.single().getValue("input_state").jsonPrimitive.int)
            assertEquals("A", requests.single().getValue("content_raw").jsonPrimitive.content)
            assertFalse(sending.isCompleted)

            finishSource.complete(Unit)
            assertEquals("stream".ID, assertIs<QGSingleIdMessageReceipt>(sending.await()).id)
            assertFrames(requests, "stream", sequence = 1, contentType = "text", chunks = listOf("A", "B", "C"))
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    /**
     * 正文来源暂停时取消收集，已缓存的待定元素不会发出。
     */
    @Test
    fun cancellationWhileSourceIsPausedStopsCollectionAndRequests() = runTest {
        val requests = mutableListOf<JsonObject>()
        val firstSeen = CompletableDeferred<Unit>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        var sourceClosed = false
        val app = app(dispatcher, mockClientDispatcher = dispatcher) { request ->
            requests += request.streamFrame()
            firstSeen.complete(Unit)
            streamResponse("stream")
        }
        val bot = app.bot() as QGBotImpl
        try {
            val sending = launch {
                event(bot).reply(QGStreamMessage.text(flow {
                    try {
                        emit("A")
                        emit("B")
                        awaitCancellation()
                    } finally {
                        sourceClosed = true
                    }
                }))
            }
            firstSeen.await()
            runCurrent()
            sending.cancelAndJoin()
            advanceUntilIdle()

            assertTrue(sourceClosed)
            assertEquals(1, requests.single().getValue("input_state").jsonPrimitive.int)
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    private fun event(bot: QGBotImpl): QGC2CMessageCreateEvent {
        val raw = """
            {"op":0,"id":"event","s":1,"d":{"id":"received","author":{"user_openid":"user"},
            "content":"request","timestamp":"2026-12-09T12:00:00+08:00"}}
        """.trimIndent()
        return QGC2CMessageCreateEventImpl(bot, raw, Json.decodeFromString(C2CMessageCreate.serializer(), raw), "event")
    }

    private suspend fun HttpRequestData.streamFrame(): JsonObject {
        assertEquals(HttpMethod.Post, method)
        assertEquals("/v2/users/user/stream_messages", url.encodedPath)
        return Json.parseToJsonElement(body.toByteArray().decodeToString()).jsonObject
    }

    private fun MockRequestHandleScope.streamResponse(id: String): HttpResponseData =
        respondOk("""{"id":"$id","timestamp":"2026-12-09T12:00:00+08:00"}""")

    private fun assertFrames(
        frames: List<JsonObject>,
        stream: String,
        sequence: Int,
        contentType: String,
        chunks: List<String>,
    ) {
        assertEquals(chunks.indices.toList(), frames.map { it.getValue("index").jsonPrimitive.int })
        assertEquals(List(chunks.lastIndex) { 1 } + 10, frames.map { it.getValue("input_state").jsonPrimitive.int })
        assertEquals(chunks, frames.map { it.getValue("content_raw").jsonPrimitive.content })
        assertEquals(
            listOf(null) + List(chunks.lastIndex) { stream },
            frames.map { it["stream_msg_id"]?.jsonPrimitive?.content },
        )
        frames.forEach { frame ->
            assertEquals("append", frame.getValue("input_mode").jsonPrimitive.content)
            assertEquals(contentType, frame.getValue("content_type").jsonPrimitive.content)
            assertEquals("received", frame.getValue("msg_id").jsonPrimitive.content)
            assertEquals(sequence, frame.getValue("msg_seq").jsonPrimitive.int)
            assertFalse("event_id" in frame)
        }
    }
}
