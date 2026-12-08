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

package love.forte.simbot.qguild.api.message.user

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmExposeBoxed
import kotlin.jvm.JvmInline

/**
 * 单聊流式消息正文的生成状态。
 *
 * @property value QQ 接口使用的状态码。
 * @since 5.0
 */
@OptIn(ExperimentalStdlibApi::class)
@JvmInline
@JvmExposeBoxed
@Serializable
@Suppress("VariableNaming", "PropertyName")
public value class UserStreamMessageInputState private constructor(public val value: Int) {
    companion {
        public const val GENERATION_VALUE: Int = 1
        public const val DONE_VALUE: Int = 10

        /**
         * 正文仍在生成。
         */
        public val Generating: UserStreamMessageInputState = UserStreamMessageInputState(GENERATION_VALUE)

        /**
         * 正文已生成完毕。
         */
        public val Done: UserStreamMessageInputState = UserStreamMessageInputState(DONE_VALUE)

        /**
         * 由 QQ 接口的状态码构建输入状态。
         */
        public fun of(value: Int): UserStreamMessageInputState = UserStreamMessageInputState(value)
    }
}
