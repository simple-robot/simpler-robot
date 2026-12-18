/*
 *     Copyright (c) 2024-2026. ForteScarlet.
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

package love.forte.simbot.common.ktor.inputfile

import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.content.*
import io.ktor.utils.io.*
import io.ktor.utils.io.core.toByteArray
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlin.test.*
import kotlin.use


/**
 *
 * @author ForteScarlet
 */
class InputFileTests {
    companion object {
        private const val CLRF = "\r\n"

        internal suspend inline fun assertInputFileByMockClient(
            length: Int, assertText: String,
            inputFile: InputFile,
        ) {
            HttpClient(
                MockEngine { req ->
                    val body = req.body
                    assertIs<MultiPartFormDataContent>(body)
                    val boundary = body.boundary
                    val bodyText = body.toByteArray().decodeToString()

                    assertEquals(
                        "--$boundary$CLRF" +
                            "Content-Disposition: form-data; name=file$CLRF" +
                            "Content-Length: $length$CLRF" +
                            CLRF +
                            "$assertText$CLRF" +
                            "--$boundary--$CLRF",
                        bodyText
                    )

                    respondOk()
                }
            ).use {
                it.post("") {
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                inputFile.includeTo("file", formBuilder = this)
                            }
                        )
                    )
                }
            }
        }
    }

    @Test
    fun bytesInputFile() = runTest {
        val realText = "Hello, World"
        val bytes = realText.toByteArray()

        val file = InputFile(bytes)
        repeat(2) { assertInputFileByMockClient(bytes.size, realText, file) }
    }

    @Test
    fun inputProviderInputFile() = runTest {
        val realText = "Hello, World"
        val bytes = realText.toByteArray()

        val file = InputFile(InputProvider(bytes.size.toLong()) { bytes.toSource() })
        repeat(2) { assertInputFileByMockClient(bytes.size, realText, file) }
    }

    @Test
    fun channelProviderInputFile() = runTest {
        val realText = "Hello, World"
        val bytes = realText.toByteArray()

        val file = InputFile(ChannelProvider(bytes.size.toLong()) { ByteReadChannel(realText) })
        repeat(2) { assertInputFileByMockClient(bytes.size, realText, file) }
    }

    @Test
    fun sourceCanOnlyBeSentOnce() = runTest {
        val realText = "Hello, World"
        val bytes = realText.toByteArray()

        val file = InputFile(bytes.toSource())
        val part = assertIs<PartData.BinaryItem>(formData(file.toFormPart("file")).single())
        assertInputFileByMockClient(bytes.size, realText, file)
        assertFailsWith<IllegalStateException> { part.provider().close() }
    }

    /**
     * 请求体写入完成后释放一次性数据源。
     */
    @Test
    fun sourceIsClosedAfterSending() = runTest {
        var closed = false
        val delegate = "Hello".toByteArray().toSource()
        val source = object : RawSource by delegate {
            override fun close() {
                closed = true
                delegate.close()
            }
        }.buffered()
        MultiPartFormDataContent(formData(InputFile(source).toFormPart("file"))).toByteArray()
        assertTrue(closed)
    }

}

private fun ByteArray.toSource(): Source = Buffer().apply { write(this@toSource) }
