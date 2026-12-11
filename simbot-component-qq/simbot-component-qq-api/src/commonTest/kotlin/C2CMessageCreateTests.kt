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

package test

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import love.forte.simbot.qguild.common.QQ
import love.forte.simbot.qguild.event.C2CMessageCreate
import love.forte.simbot.qguild.event.C2CMessageType
import love.forte.simbot.qguild.event.resolveDispatchSerializer
import kotlin.test.*

class C2CMessageCreateTests {
    @Test
    fun c2cMessageCreateDeserializesMenuSwitchScene() {
        val raw =
            """{"op":0,"s":1,"t":"C2C_MESSAGE_CREATE","id":"event-id","d":{"id":"message-id","author":{"user_openid":"user-openid"},"content":"","timestamp":"2026-09-05T12:00:00+08:00","message_type":0,"message_scene":{"source":"custom_menu","ext":["search=1"]}}}"""
        val data = decode(raw).data
        assertEquals(C2CMessageType.Text, data.messageType)
        assertEquals("custom_menu", data.messageScene?.source)
        assertEquals(listOf("search=1"), data.messageScene?.ext)
        assertEquals("user-openid", data.author.userOpenid)
        assertNull(data.author.bot)
        assertNull(data.author.username)
        assertNull(data.arkData)
        assertTrue(data.messageElements.isEmpty())
    }

    @Test
    @Suppress("DEPRECATION")
    fun c2cMessageCreateRetainsAuthorAndNestedElements() {
        val raw = """
            {
              "op": 0, "s": 1, "t": "C2C_MESSAGE_CREATE",
              "d": {
                "id": "message-id",
                "author": {
                  "user_openid": "user-openid", "id": "other-id", "username": "",
                  "avatar": "https://example.test/avatar", "bot": false, "union_openid": "union-id"
                },
                "content": "", "timestamp": "2026-12-11T12:00:00+08:00", "message_type": 103,
                "message_scene": {
                  "source": "default",
                  "ext": ["invalid", "msg_idx=current==", "msg_idx=current==", "ref_msg_idx=previous==",
                    "auth_token=fixture-token"]
                },
                "ark_data": {
                  "ark_type": "future-card", "ark_name": "Example card", "prompt": "Card prompt",
                  "fields": {"priority": 2, "tags": ["example"]}
                },
                "msg_elements": [{
                  "msg_idx": "previous==", "message_type": 103, "content": "Quoted text",
                  "msg_elements": [{
                    "message_type": 200,
                    "attachments": [{"url": "https://example.test/audio", "asr_refer_text": "Nested text"}],
                    "ark_data": {"fields": {"available": true}}
                  }]
                }]
              }
            }
        """.trimIndent()

        val data = decode(raw).data
        val author = data.author
        assertEquals("user-openid", author.userOpenid)
        assertEquals("other-id", author.id)
        assertEquals("", author.username)
        assertEquals("https://example.test/avatar", author.avatar)
        assertEquals(false, author.bot)
        assertEquals("union-id", author.unionOpenid)
        assertEquals("union-id", author.copy().unionOpenid)
        assertNull(author.copy(userOpenid = "new-user").unionOpenid)

        val scene = assertNotNull(data.messageScene)
        assertEquals("current==", scene.messageIndex)
        assertEquals("previous==", scene.referencedMessageIndex)
        assertEquals("auth_token=fixture-token", scene.ext.last())
        assertTrue("fixture-token" !in scene.toString())

        val card = assertNotNull(data.arkData)
        assertEquals("future-card", card.arkType)
        assertEquals("Example card", card.arkName)
        assertEquals("Card prompt", card.prompt)
        val fields = assertNotNull(card.fields)
        assertEquals(JsonPrimitive(2), fields["priority"])

        val quote = data.messageElements.single()
        assertEquals("previous==", quote.messageIndex)
        assertEquals("Quoted text", quote.content)
        val child = quote.messageElements.single()
        assertEquals(200, child.messageType?.value)
        assertEquals("Nested text", child.attachments.single().asrReferText)
        assertEquals(JsonPrimitive(true), child.arkData?.fields?.get("available"))

        val copy = data.copy()
        assertEquals(card, copy.arkData)
        assertEquals(listOf(quote), copy.messageElements)
    }

    @Test
    fun conflictingSceneIndexValuesAreUnavailable() {
        val scene = Json.decodeFromString<C2CMessageCreate.MessageScene>(
            """{"ext":["msg_idx=", "msg_idx=one==", "msg_idx=two==", "ref_msg_idx", "ref_msg_idx= "]}"""
        )

        assertNull(scene.messageIndex)
        assertNull(scene.referencedMessageIndex)
    }

    private fun decode(raw: String): C2CMessageCreate {
        val json = QQ.DefaultJson
        val element = json.decodeFromString(JsonElement.serializer(), raw).jsonObject
        val serializer = assertNotNull(resolveDispatchSerializer(element))
        return assertIs<C2CMessageCreate>(json.decodeFromJsonElement(serializer, element))
    }
}
