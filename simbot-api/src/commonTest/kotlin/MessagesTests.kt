/*
 *     Copyright (c) 2024. ForteScarlet.
 *
 *     Project    https://github.com/simple-robot/simpler-robot
 *     Email      ForteScarlet@163.com
 *
 *     This file is part of the Simple Robot Library.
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

import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import love.forte.simbot.common.id.IntID.Companion.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.id.UUID
import love.forte.simbot.message.*
import love.forte.simbot.message.OfflineImage.Companion.toOfflineImage
import love.forte.simbot.resource.toResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MessagesTests {
    /**
     * 消息链按顺序比较元素，并保留重复元素的次数。
     */
    @Test
    fun equalityPreservesOrderAndMultiplicity() {
        val a = Text.of("a")
        val b = Text.of("b")
        val chain = messagesOf(a, b, a)
        assertEquals(chain, messagesOf(a) + messagesOf(b, a))
        assertNotEquals(chain, messagesOf(a, a, b))
        assertNotEquals(chain, messagesOf(a, b))
        assertNotEquals<Any>(chain, chain.toList())
    }

    /**
     * 空、单元素和多元素消息链的哈希值及序列化格式均与元素列表一致。
     */
    @Test
    fun hashAndEncodingMatchElementList() {
        val json = Json { serializersModule = Messages.standardSerializersModule }
        val serializer = ListSerializer(PolymorphicSerializer(Message.Element::class))
        val text = Text.of("a")
        for (chain in listOf(emptyMessages(), messagesOf(text), messagesOf(text, AtAll, text))) {
            val elements = chain.toList()
            assertEquals(elements.hashCode(), chain.hashCode())
            assertEquals(json.encodeToString(serializer, elements), json.encodeMessagesToString(chain))
        }
    }

    @Test
    fun emptyIterablePreservesSingleElementChain() {
        val single = messagesOf(Text.of("a"))
        val empty = emptySequence<Message.Element>().asIterable()
        assertEquals(single, single + empty)
    }

    @Test
    fun standardMessageSerializationTest() {
        val json = Json { serializersModule = Messages.standardSerializersModule }

        val messages = buildMessages {
            add("Hello".toText())
            add(AtAll)
            add(At(1.ID, originContent = "<@1>"))
            add(UUID.random().toString().encodeToByteArray().toResource().toOfflineImage())
            add(UUID.random().toString().encodeToByteArray().toResource().toOfflineResourceImage())
            add(Face("FACE".ID))
            add(Emoji(UUID.random()))
            add(RemoteIDImage(UUID.random()))

            addIntoMessages()

            add("World".toText())
        }

        val decoded = json.decodeMessagesFromString(json.encodeMessagesToString(messages))
        assertEquals(messages, decoded)
    }
}

internal expect fun MessagesBuilder.addIntoMessages()
