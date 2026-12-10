/*
 *     Copyright (c) 2026. ForteScarlet.
 *
 *     This file is part of the Simple Robot Library.
 *     Licensed under the GNU Lesser General Public License v3 or later.
 */
package love.forte.simbot.component.qgguild.test

import io.ktor.client.engine.mock.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.qguild.internal.message.QGGroupAndC2CMessageContentImpl
import love.forte.simbot.component.qguild.message.sendGroupMessage
import love.forte.simbot.component.qguild.message.sendGroupMessageDirect
import love.forte.simbot.component.qguild.message.sendUserMessage
import love.forte.simbot.component.qguild.message.sendUserMessageDirect
import love.forte.simbot.component.qguild.message.mediaType
import love.forte.simbot.component.qguild.message.QGAttachmentMessage.Companion.toMessage
import love.forte.simbot.qguild.model.Message
import kotlin.test.*

class QGAttachmentForwardTest : AbstractInteractionTests() {
    @Test
    fun attachmentOnlyUsesMediaAndUploadFailureIsPropagated() = runTest {
        var failUpload = false
        val requests = mutableListOf<Pair<String, JsonObject>>()
        val app = app { request ->
            val path = request.url.encodedPath
            val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            requests += path to body
            if (path.endsWith("/files")) {
                if (failUpload) error("upload failed")
                respondOk("""{"file_uuid":"file","file_info":"info","ttl":60}""")
            } else {
                respondOk("""{"id":"sent","timestamp":"2026-01-01T00:00:00Z"}""")
            }
        }
        val bot = app.bot()
        val attachment = Json.decodeFromString(Message.Attachment.serializer(),
            """{"url":"example.org/file","content_type":"file"}""")
        val content = QGGroupAndC2CMessageContentImpl("received".ID, "", listOf(attachment))
        try {
            bot.sendUserMessage("target", content)
            assertEquals(4, requests.first().second.getValue("file_type").jsonPrimitive.int)
            assertEquals(" ", requests.last().second.getValue("content").jsonPrimitive.content)
            assertEquals(7, requests.last().second.getValue("msg_type").jsonPrimitive.int)

            requests.clear()
            failUpload = true
            assertFails { bot.sendUserMessage("target", content) }
            assertTrue(requests.none { it.first.endsWith("/messages") })
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    @Test
    fun attachmentTypesIncludeQqEventValuesAndUnknownFiles() {
        val cases = mapOf(
            "image/jpeg" to 1, "video/mp4" to 2, "audio/wav" to 3,
            "voice" to 3, "audio" to 3, "file" to 4, "application/pdf" to 4,
            "" to 4, "unknown" to 4,
        )
        for ((type, expected) in cases) {
            val attachment = Json.decodeFromString(Message.Attachment.serializer(),
                """{"url":"example.org/file","content_type":"$type"}""")
            assertEquals(expected, attachment.mediaType(), type)
        }
        val withoutType = Json.decodeFromString(Message.Attachment.serializer(), """{"url":"example.org/file"}""")
        assertEquals(4, withoutType.mediaType())
    }

    @Test
    fun receivedAttachmentCanBeSentAsElementOrMessageChain() = runTest {
        val requests = mutableListOf<Pair<String, JsonObject>>()
        val app = app { request ->
            val path = request.url.encodedPath
            val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            requests += path to body
            if (path.endsWith("/files")) {
                respondOk("""{"file_uuid":"file","file_info":"info","ttl":60}""")
            } else {
                respondOk("""{"id":"sent","timestamp":"2026-01-01T00:00:00Z"}""")
            }
        }
        val bot = app.bot()
        val attachment = Json.decodeFromString(Message.Attachment.serializer(),
            """{"url":"example.org/voice.silk","content_type":"voice"}""")
        val content = QGGroupAndC2CMessageContentImpl("received".ID, "hello", listOf(attachment))
        try {
            for (group in listOf(true, false)) {
                for (chain in listOf(true, false)) {
                    requests.clear()
                    val message = if (chain) content.messages else attachment.toMessage()
                    if (group) bot.sendGroupMessageDirect("target", message)
                    else bot.sendUserMessageDirect("target", message)
                    val upload = requests.single { it.first.endsWith("/files") }
                    val sent = requests.single { it.first.endsWith("/messages") }
                    val scope = if (group) "groups" else "users"
                    assertEquals("/v2/$scope/target/files", upload.first)
                    assertEquals("https://example.org/voice.silk", upload.second.getValue("url").jsonPrimitive.content)
                    assertEquals(3, upload.second.getValue("file_type").jsonPrimitive.int)
                    assertEquals("info", sent.second.getValue("media").jsonObject.getValue("file_info").jsonPrimitive.content)
                    if (chain) assertEquals("hello", sent.second.getValue("content").jsonPrimitive.content)
                }
            }
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    @Test
    fun forwardsGroupAndUserContentWithMultipleAttachments() = runTest {
        val requests = mutableListOf<Pair<String, JsonObject>>()
        val app = app { request ->
            val path = request.url.encodedPath
            val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            requests += path to body
            if (path.endsWith("/files")) {
                respondOk("""{"file_uuid":"file","file_info":"info-${requests.count { it.first.endsWith("/files") }}","ttl":60}""")
            } else {
                respondOk("""{"id":"sent","timestamp":"2026-01-01T00:00:00Z"}""")
            }
        }
        val bot = app.bot()
        val content = QGGroupAndC2CMessageContentImpl(
            "received".ID, "raw <qqbot-at-user id=\"123\" />",
            listOf(
                Json.decodeFromString(Message.Attachment.serializer(), """{"url":"example.org/a.png","content_type":"image/png"}"""),
                Json.decodeFromString(Message.Attachment.serializer(), """{"url":"https://example.org/b.mp4","content_type":"video/mp4"}"""),
            ),
        )
        try {
            for (group in listOf(true, false)) {
                requests.clear()
                var seq = 0
                var postCalls = 0
                if (group) {
                    bot.sendGroupMessage("target", content, { msgId = "reply"; msgSeq = ++seq }, { postCalls++ })
                } else {
                    bot.sendUserMessage("target", content, { msgId = "reply"; msgSeq = ++seq }, { postCalls++ })
                }
                val scope = if (group) "groups" else "users"
                val uploads = requests.filter { it.first.endsWith("/files") }
                val messages = requests.filter { it.first.endsWith("/messages") }
                assertEquals(2, uploads.size)
                assertEquals(listOf(1, 2), uploads.map { it.second.getValue("file_type").jsonPrimitive.int })
                assertEquals(listOf("https://example.org/a.png", "https://example.org/b.mp4"),
                    uploads.map { it.second.getValue("url").jsonPrimitive.content })
                assertTrue(uploads.all { it.first == "/v2/$scope/target/files" })
                assertEquals(2, messages.size)
                assertTrue(messages.all { it.first == "/v2/$scope/target/messages" })
                assertEquals("raw <qqbot-at-user id=\"123\" />", messages.first().second.getValue("content").jsonPrimitive.content)
                assertEquals(listOf("info-1", "info-2"),
                    messages.map { it.second.getValue("media").jsonObject.getValue("file_info").jsonPrimitive.content })
                assertEquals(listOf(1, 2), messages.map { it.second.getValue("msg_seq").jsonPrimitive.int })
                assertTrue(messages.all { it.second.getValue("msg_id").jsonPrimitive.content == "reply" })
                assertEquals(2, postCalls)
            }
        } finally {
            app.cancel()
            bot.cancel()
        }
    }
}
