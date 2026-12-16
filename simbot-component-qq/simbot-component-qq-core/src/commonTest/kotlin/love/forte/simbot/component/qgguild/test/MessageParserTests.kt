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
import love.forte.simbot.common.id.literal
import love.forte.simbot.component.qguild.ExperimentalQGApi
import love.forte.simbot.component.qguild.message.*
import love.forte.simbot.message.At
import love.forte.simbot.message.Messages
import love.forte.simbot.message.plus
import love.forte.simbot.qguild.api.message.GroupAndC2CSendBody
import love.forte.simbot.qguild.model.Message
import love.forte.simbot.qguild.model.MessageKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@OptIn(ExperimentalQGApi::class)
class MessageParserTests {
    @Test
    fun arkConversionCopiesParameterList() {
        val entry = Message.Ark.Kv("key", "value")
        val entries = mutableListOf(entry)
        val element = Message.Ark("template", entries).toMessage()
        entries.clear()
        assertEquals(listOf(entry), element.kvs)
    }

    @Test
    fun receiveNonNumericUserMentions() {
        val cases = listOf(
            Triple("<@2F61FF438B355A8CB1A1874C187C2F87>签到", "2F61FF438B355A8CB1A1874C187C2F87", "签到"),
            Triple("<@!abc.DEF_ghi-jkl>", "abc.DEF_ghi-jkl", ""),
            Triple("<qqbot-at-user id=\"abc_DEF-ghi\" />", "abc_DEF-ghi", ""),
        )

        cases.forEach { [content, expectedId, expectedPlainText] ->
            (val messages, val plainTextBuilder) = MessageParsers.parse(content)
            assertEquals(expectedPlainText, plainTextBuilder.toString())
            (val target, val originContent) = assertIs<At>(messages.first())
            assertEquals(expectedId, target.literal)
            assertEquals(content.removeSuffix(expectedPlainText), originContent)
        }
    }

    @Test
    fun markdownAndButtonStayInOneMessage() = runTest {
        val message = QGMarkdown.create("content") + QGKeyboards.create(MessageKeyboard.create("1"))
        val channel = MessageParsers.parse(bot = null, message = message).single().build()
        assertEquals(" ", channel.content)
        assertEquals("content", channel.markdown?.content)

        val group = parseGroupMessage(message)
        assertEquals(" ", group.content)
        assertEquals("content", group.markdown?.content)
        assertEquals("1", group.keyboards?.content?.rows?.single()?.buttons?.single()?.id)
    }

    @Test
    fun groupKeyboardPreservesRowOrder() = runTest {
        val keyboards = QGKeyboards {
            content {
                row {
                    button {
                        renderData("A")
                        action(data = "a", unsupportTips = "unsupported")
                    }
                }
                row {
                    addButton(MessageKeyboard.create("template-id"))
                }
            }
        }

        val body = parseGroupMessage(QGMarkdown.create("content") + keyboards)
        val rows = assertNotNull(body.keyboards).content.rows
        assertEquals("A", rows.first().buttons.single().renderData?.label)
        assertEquals("template-id", rows.last().buttons.single().id)
    }

    private suspend fun parseGroupMessage(message: Messages): GroupAndC2CSendBody = withTestBot { bot ->
        MessageParsers.parseToGroupAndC2C(
            bot = bot,
            message = message,
            builderType = SendingMessageParser.GroupBuilderType.GROUP,
            targetOpenid = "123",
            factory = { GroupAndC2CSendBody.create("", GroupAndC2CSendBody.MSG_TYPE_MARKDOWN) }
        ).single()
    }
}
