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

import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.http.content.*
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import love.forte.simbot.qguild.api.message.user.*
import love.forte.simbot.qguild.api.requestData
import love.forte.simbot.qguild.common.QQ
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class UserStreamMessageSendApiTests {
    @Test
    fun stringPartsKeepLookaheadAndSendEveryPartInOrder() = runTest {
        val frames = mutableListOf<UserStreamMessageSendApi.Body>()
        val messageParts = flow {
            emit("A")
            assertEquals(emptyList(), frames)
            emit("B")
            assertEquals(listOf("A"), frames.map { it.contentRaw })
            emit("C")
            assertEquals(listOf("A", "B"), frames.map { it.contentRaw })
        }

        val responses = sendUserStreamMessages(
            openid = "user-openid",
            eventId = null,
            msgId = "message-id",
            messageParts = messageParts,
        ) { api ->
            frames += assertIs<UserStreamMessageSendApi.Body>(api.body)
            QQ.DefaultJson.decodeFromString(
                UserStreamMessageSendResult.serializer(),
                """{"id":"fragment-${frames.size}","timestamp":"2026-07-21T10:00:00+08:00"}"""
            )
        }.toList()

        assertEquals(listOf("A", "B", "C"), frames.map { it.contentRaw })
        assertEquals(
            listOf(
                UserStreamMessageInputState.Generating,
                UserStreamMessageInputState.Generating,
                UserStreamMessageInputState.Done,
            ),
            frames.map { it.inputState },
        )
        assertEquals(listOf(0, 1, 2), frames.map { it.index })
        assertEquals(listOf(null, "fragment-1", "fragment-2"), frames.map { it.streamMsgId })
        assertEquals(listOf("fragment-1", "fragment-2", "fragment-3"), responses.map { it.id })
    }

    @Test
    fun sendsFirstAndFinalFragmentsThroughRequestData() = runTest {
        val requestBodies = mutableListOf<String>()
        val client = HttpClient(MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/v2/users/user-openid/stream_messages", request.url.encodedPath)
            val body = assertIs<TextContent>(request.body)
            assertEquals(ContentType.Application.Json, body.contentType.withoutParameters())
            requestBodies += body.text
            if (requestBodies.size == 1) {
                respond(
                    """
                    {
                      "id": "stream-id",
                      "timestamp": "2026-07-21T10:00:00+08:00",
                      "ext_info": { "ref_idx": "reference-index" },
                      "remain_msg_len": 100
                    }
                    """.trimIndent()
                )
            } else {
                respond("""{"id":"stream-id","timestamp":"2026-07-21T10:00:01+08:00"}""")
            }
        })

        try {
            val first = UserStreamMessageSendApi.create("user-openid") {
                inputMode = UserStreamMessageInputMode.REPLACE
                inputState = UserStreamMessageInputState.Generating
                index = 0
                contentType = UserStreamMessageContentType.MARKDOWN
                contentRaw = "**Hello**"
                msgId = "message-id"
                msgSeq = 1
                isWakeup = false
            }.requestData(client, "test")
            assertEquals("stream-id", first.id)
            assertEquals("2026-07-21T10:00:00+08:00", first.timestamp)
            assertEquals("reference-index", first.extInfo?.refIdx)
            assertEquals(100, first.remainMsgLen)

            val last = UserStreamMessageSendApi.create("user-openid") {
                inputMode = UserStreamMessageInputMode.REPLACE
                inputState = UserStreamMessageInputState.Done
                index = 1
                contentType = UserStreamMessageContentType.MARKDOWN
                contentRaw = "**Hello** World"
                msgId = "message-id"
                streamMsgId = first.id
                msgSeq = 1
            }.requestData(client, "test")
            assertEquals(first.id, last.id)
            assertNull(last.extInfo)
            assertNull(last.remainMsgLen)
        } finally {
            client.close()
        }

        val expected = listOf(
            """
            {
              "input_mode": "replace", "input_state": 1, "index": 0, "content_type": "markdown",
              "content_raw": "**Hello**", "msg_id": "message-id", "msg_seq": 1, "is_wakeup": false
            }
            """.trimIndent(),
            """
            {
              "input_mode": "replace", "input_state": 10, "index": 1, "content_type": "markdown",
              "content_raw": "**Hello** World", "msg_id": "message-id", "stream_msg_id": "stream-id", "msg_seq": 1
            }
            """.trimIndent(),
        )
        val parse = QQ.DefaultJson::parseToJsonElement
        assertEquals(expected.map(parse), requestBodies.map(parse))
    }

    @Test
    fun omitsUnsetFieldsWithDefaultsEnabled() {
        val json = Json(QQ.DefaultJson) {
            encodeDefaults = true
            explicitNulls = true
        }
        val body = UserStreamMessageSendApi.Body.create().apply {
            eventId = "event-id"
            isWakeup = true
        }

        assertEquals(
            json.parseToJsonElement("""{"event_id":"event-id","is_wakeup":true}"""),
            json.encodeToJsonElement(UserStreamMessageSendApi.Body.serializer(), body),
        )
    }

    @Test
    fun serializesProtocolValues() {
        val json = QQ.DefaultJson
        val serializer = UserStreamMessageSendApi.Body.serializer()
        val cases = listOf(
            Triple("append", "text", UserStreamMessageInputMode.APPEND to UserStreamMessageContentType.TEXT),
            Triple("replace", "markdown", UserStreamMessageInputMode.REPLACE to UserStreamMessageContentType.MARKDOWN),
        )
        for ((mode, type, values) in cases) {
            val payload = json.parseToJsonElement(
                """{"input_mode":"$mode","input_state":20,"content_type":"$type"}"""
            )
            val body = json.decodeFromJsonElement(serializer, payload)

            assertEquals(values.first, body.inputMode)
            assertEquals(UserStreamMessageInputState.of(20), body.inputState)
            assertEquals(values.second, body.contentType)
            assertEquals(payload, json.encodeToJsonElement(serializer, body))
        }
    }
}
