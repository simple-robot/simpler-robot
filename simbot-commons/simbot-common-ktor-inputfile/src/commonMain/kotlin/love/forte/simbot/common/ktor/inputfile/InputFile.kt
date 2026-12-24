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
@file:JvmName("InputFiles")
@file:JvmMultifileClass

package love.forte.simbot.common.ktor.inputfile

import io.ktor.client.request.forms.*
import io.ktor.http.*
import kotlinx.io.Buffer
import kotlinx.io.Source
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads

/**
 * 一个可以向 Ktor 表单请求中输入的文件信息。
 *
 * 重复发送或重试时，可复用字节数组，或通过 [InputProvider]、[ChannelProvider] 每次打开新的数据源。
 * 大文件宜通过 Provider 流式读取。直接传入的 [Source] 只能发送一次。
 *
 * JVM 上可通过 `InputFiles` 的静态方法创建 [InputFile]。
 *
 * @author ForteScarlet
 */
public interface InputFile {
    /**
     * Include this file to [FormBuilder].
     */
    @Throws(Exception::class)
    public fun includeTo(key: String, headers: Headers = Headers.Empty, formBuilder: FormBuilder)

    /**
     * To a [FormPart].
     */
    @Throws(Exception::class)
    public fun toFormPart(key: String, headers: Headers = Headers.Empty): FormPart<*>
}

/**
 * 使用 [bytes] 创建可重复发送的文件。发送期间请保持数组内容不变。
 */
@JvmName("of")
@JvmOverloads
public fun InputFile(bytes: ByteArray, defaultHeaders: Headers = Headers.Empty): InputFile =
    ByteArrayInputFile(bytes, defaultHeaders)

private class ByteArrayInputFile(private val bytes: ByteArray, private val defaultHeaders: Headers) : InputFile {
    override fun includeTo(key: String, headers: Headers, formBuilder: FormBuilder) {
        formBuilder.append(key, bytes, defaultHeaders + headers)
    }

    override fun toFormPart(key: String, headers: Headers): FormPart<*> =
        FormPart(key, bytes, defaultHeaders + headers)
}

/**
 * 使用 [input] 流式发送文件。每次发送时，提供者都应返回新的 [Source]。
 */
@JvmName("of")
@JvmOverloads
public fun InputFile(input: InputProvider, defaultHeaders: Headers = Headers.Empty): InputFile =
    InputProviderInputFile(input, defaultHeaders)

private class InputProviderInputFile(private val input: InputProvider, private val defaultHeaders: Headers) :
    InputFile {
    override fun includeTo(key: String, headers: Headers, formBuilder: FormBuilder) {
        formBuilder.append(key, input, defaultHeaders + headers)
    }

    override fun toFormPart(key: String, headers: Headers): FormPart<*> =
        FormPart(key, input, defaultHeaders + headers)
}

/**
 * 使用 [channel] 流式发送文件。每次发送时，提供者都应返回新的读取通道。
 */
@JvmName("of")
@JvmOverloads
public fun InputFile(channel: ChannelProvider, defaultHeaders: Headers = Headers.Empty): InputFile =
    ChannelProviderInputFile(channel, defaultHeaders)

private class ChannelProviderInputFile(private val channel: ChannelProvider, private val defaultHeaders: Headers) :
    InputFile {
    override fun includeTo(key: String, headers: Headers, formBuilder: FormBuilder) {
        formBuilder.append(key, channel, defaultHeaders + headers)
    }

    override fun toFormPart(key: String, headers: Headers): FormPart<*> =
        FormPart(key, channel, defaultHeaders + headers)
}

/**
 * 使用 [source] 创建一次性文件。Ktor 在写入请求体时读取并关闭数据源。
 * 再次获取数据源时，提供者会抛出 [IllegalStateException]。如需重试，请使用 [InputProvider]。
 */
@JvmName("of")
@JvmOverloads
@OptIn(ExperimentalAtomicApi::class)
public fun InputFile(source: Source, defaultHeaders: Headers = Headers.Empty): InputFile {
    // 构建表单时保留数据源，直到首次写入请求体才交给 Ktor。
    val remaining = AtomicReference<Source?>(source)
    val provider = InputProvider((source as? Buffer)?.size) {
        checkNotNull(remaining.exchange(null)) { "Source already consumed. Use InputProvider for retries." }
    }
    return InputFile(provider, defaultHeaders)
}

internal operator fun Headers.plus(other: Headers): Headers {
    if (isEmpty()) return other
    if (other.isEmpty()) return this

    return headers {
        appendAll(this@plus)
        appendAll(other)
    }
}
