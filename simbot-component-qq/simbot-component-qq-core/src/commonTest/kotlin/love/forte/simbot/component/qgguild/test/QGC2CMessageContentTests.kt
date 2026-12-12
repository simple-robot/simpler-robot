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

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import love.forte.simbot.component.qguild.event.QGC2CMessageCreateEvent
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.component.qguild.internal.event.QGC2CMessageCreateEventImpl
import love.forte.simbot.qguild.event.C2CMessageCreate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 验证单聊消息的结构化内容和引用快照。
 */
class QGC2CMessageContentTests : AbstractInteractionTests() {
    /**
     * 引用原文和卡片可以通过事件读取，正文仍只包含当前消息。
     */
    @Test
    fun readsStructuredContentWithoutChangingMessageBody() = runTest {
        val app = app { error("Reading an event must not make requests") }
        val bot = app.bot() as QGBotImpl
        try {
            val event = event(bot, "previous==", "another==")
            assertEquals("Current body", event.messageContent.plainText)
            assertEquals("miniapp", event.arkData?.arkType)
            assertEquals(listOf("previous==", "another=="), event.messageElements.map { it.messageIndex })

            val quote = assertNotNull(event.referencedMessage)
            assertEquals("Quoted body", quote.content)
            assertEquals("Nested body", quote.messageElements.single().content)
            assertNull(event.messageContent.referenceMessage())
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    /**
     * 找不到唯一顶层引用元素时，调用方仍可访问完整元素列表。
     */
    @Test
    fun leavesUnresolvedReferencesInTheElementList() = runTest {
        val app = app { error("Reading an event must not make requests") }
        val bot = app.bot() as QGBotImpl
        try {
            val noMatch = event(bot, "another==")
            assertNull(noMatch.referencedMessage)
            assertEquals("another==", noMatch.messageElements.single().messageIndex)

            val ambiguous = event(bot, "previous==", "previous==")
            assertNull(ambiguous.referencedMessage)
            assertEquals(2, ambiguous.messageElements.size)
        } finally {
            app.cancel()
            bot.cancel()
        }
    }

    private fun event(bot: QGBotImpl, vararg indices: String): QGC2CMessageCreateEvent {
        val elements = indices.joinToString { index ->
            """{"msg_idx":"$index","content":"Quoted body","msg_elements":[{"content":"Nested body"}]}"""
        }
        val raw = """
            {
              "op": 0, "id": "event-id", "s": 1,
              "d": {
                "id": "message-id", "author": {"user_openid": "friend"},
                "content": "Current body", "timestamp": "2026-12-11T12:00:00+08:00",
                "message_type": 103, "ark_data": {"ark_type": "miniapp"},
                "message_scene": {"ext": ["msg_idx=current==", "ref_msg_idx=previous=="]},
                "msg_elements": [$elements]
              }
            }
        """.trimIndent()
        val entity = Json.decodeFromString<C2CMessageCreate>(raw)
        return QGC2CMessageCreateEventImpl(bot, raw, entity, entity.id)
    }
}
