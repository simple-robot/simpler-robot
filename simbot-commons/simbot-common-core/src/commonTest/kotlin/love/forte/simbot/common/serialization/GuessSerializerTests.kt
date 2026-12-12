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

package love.forte.simbot.common.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class GuessSerializerTests {
    private class Label(val text: String)

    private object LabelSerializer : KSerializer<Label> {
        override val descriptor = String.serializer().descriptor
        override fun serialize(encoder: Encoder, value: Label) = encoder.encodeString(value.text)
        override fun deserialize(decoder: Decoder) = Label(decoder.decodeString())
    }

    private val json = Json {
        serializersModule = SerializersModule { contextual(Label::class, LabelSerializer) }
    }

    private fun encode(value: Any): String =
        json.encodeToString(guessSerializer(value, json.serializersModule), value)

    @Test
    fun arrays() {
        assertEquals("[]", encode(emptyArray<String>()))
        assertEquals("[null,1,2]", encode(arrayOf(null, 1, 2)))
        assertEquals("[[1],[null,2]]", encode(arrayOf(arrayOf(1), arrayOf(null, 2))))
        assertEquals("[1,2]", encode(intArrayOf(1, 2)))
    }

    @Test
    fun nestedCollections() {
        assertEquals("[[],[null],[1],null]", encode(listOf(emptyList(), listOf(null), listOf(1), null)))
        assertEquals("[[1],[null]]", encode(listOf(setOf(1), setOf(null))))
        assertEquals("""[{},{"1":null},{"2":[3]}]""", encode(listOf(emptyMap(), mapOf(1 to null), mapOf(2 to listOf(3)))))
    }

    @Test
    fun incompatibleElements() {
        assertFailsWith<IllegalStateException> { encode(arrayOf<Any>(1, "2")) }
        assertFailsWith<IllegalStateException> { encode(listOf(listOf(1), listOf("2"))) }
        assertFailsWith<IllegalStateException> { encode(listOf(emptyList<Int>(), emptySet<Int>())) }
    }

    @Test
    fun jsonElements() {
        val source = """[{"a":1,"b":true},["text",null],false,null]"""
        val tree = json.parseToJsonElement(source)
        assertEquals(source, encode(tree))
        assertEquals("[$source,null]", encode(listOf(tree, json.parseToJsonElement("null"))))
    }

    @Test
    fun contextualElements() {
        assertEquals("""["a",null,"b"]""", encode(listOf(Label("a"), null, Label("b"))))
        // 相同的线格式并不保证两个序列化器可以处理同一种 Kotlin 值。
        assertFailsWith<IllegalStateException> { encode(listOf(Label("a"), "b")) }
    }
}
