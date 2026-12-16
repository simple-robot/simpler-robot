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

import love.forte.simbot.message.MessagesBuilder
import love.forte.simbot.message.OfflineFileImage.Companion.toOfflineImage
import love.forte.simbot.message.OfflineImage.Companion.toOfflineImage
import love.forte.simbot.message.OfflinePathImage.Companion.toOfflineImage
import love.forte.simbot.message.OfflineURIImage.Companion.toOfflineImage
import love.forte.simbot.message.Text
import love.forte.simbot.message.messagesOf
import love.forte.simbot.message.toOfflineResourceImage
import love.forte.simbot.resource.StringReadableResource
import love.forte.simbot.resource.toResource
import java.io.File
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

internal actual fun MessagesBuilder.addIntoMessages() {
    val file = File("image.png")
    val path = file.toPath()
    val uri = URI.create("https://example.com/image.png")
    add(file.toResource().toOfflineImage())
    add(path.toResource().toOfflineImage())
    add(file.toOfflineImage())
    add(path.toOfflineImage())
    add(uri.toURL().toResource().toOfflineImage())
    add(uri.toResource().toOfflineImage())
    add(uri.toOfflineImage())
}

class MessagesJvmTests {
    @Test
    fun offlineImagesPreserveResourceCharset() {
        val file = File.createTempFile("simbot-image", ".txt")
        try {
            val text = "图片资源"
            file.writeText(text, Charsets.UTF_16)
            val resources = listOf(
                file.toResource(Charsets.UTF_16),
                file.toPath().toResource(Charsets.UTF_16),
                file.toURI().toResource(Charsets.UTF_16)
            )
            for (resource in resources) {
                val image = resource.toOfflineResourceImage()
                assertEquals(text, assertIs<StringReadableResource>(image.resource).string())
            }
        } finally {
            file.delete()
        }
    }

    @Test
    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    fun javaIteratorCannotRemoveElements() {
        val chain = messagesOf(Text.of("a"), Text.of("b")) + Text.of("c")
        val iterator = chain.iterator() as java.util.Iterator<*>
        iterator.next()
        assertFailsWith<UnsupportedOperationException> { iterator.remove() }
    }
}
