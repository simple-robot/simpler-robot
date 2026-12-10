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

package love.forte.simbot.component.qguild.message

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import love.forte.simbot.common.collectable.Collectable
import love.forte.simbot.common.collectable.asCollectable
import love.forte.simbot.common.collectable.flowCollectable
import love.forte.simbot.qguild.api.message.user.UserStreamMessageContentType
import kotlin.time.Duration

/**
 * QQ 单聊流式消息的正文来源和格式。
 *
 * 发送时按顺序提交原始正文增量。调用方负责准备符合 QQ 接口要求的正文与分段。
 * 能否重复发送取决于正文来源能否再次收集。
 *
 * @since 5.0
 */
public class QGStreamMessage private constructor(
    /**
     * 按顺序追加到正文的文本增量。
     */
    public val content: Collectable<String>,
    /**
     * 正文在 QQ 客户端中的呈现格式。
     */
    public val contentType: UserStreamMessageContentType,
) {
    /**
     * [QGStreamMessage] 的构建入口。
     */
    companion {
        /**
         * 从 [Flow] 构建纯文本流式消息。
         */
        public fun text(content: Flow<String>): QGStreamMessage = text(content.asCollectable())

        /**
         * 从 [Collectable] 构建纯文本流式消息。
         */
        public fun text(content: Collectable<String>): QGStreamMessage =
            QGStreamMessage(content, UserStreamMessageContentType.TEXT)

        /**
         * 从 [Flow] 构建 Markdown 流式消息。
         */
        public fun markdown(content: Flow<String>): QGStreamMessage = markdown(content.asCollectable())

        /**
         * 从 [Collectable] 构建 Markdown 流式消息。
         */
        public fun markdown(content: Collectable<String>): QGStreamMessage =
            QGStreamMessage(content, UserStreamMessageContentType.MARKDOWN)

        /**
         * 发送时按迭代顺序读取纯文本分段。
         */
        public fun textChunks(chunks: Iterable<String>): QGStreamMessage = text(chunks.asCollectable())

        /**
         * 发送时按迭代顺序读取纯文本分段，并在相邻分段之间等待。
         *
         * @param elementInterval 正文分段的交付间隔，须为有限的非负时长。
         */
        public fun textChunks(chunks: Iterable<String>, elementInterval: Duration): QGStreamMessage =
            text(chunks.asPacedCollectable(elementInterval))

        /**
         * 发送时按迭代顺序读取 Markdown 分段。
         */
        public fun markdownChunks(chunks: Iterable<String>): QGStreamMessage = markdown(chunks.asCollectable())

        /**
         * 发送时按迭代顺序读取 Markdown 分段，并在相邻分段之间等待。
         *
         * @param elementInterval 正文分段的交付间隔，须为有限的非负时长。
         */
        public fun markdownChunks(chunks: Iterable<String>, elementInterval: Duration): QGStreamMessage =
            markdown(chunks.asPacedCollectable(elementInterval))
    }
}

/**
 * 为同步正文分段提供可随发送取消的交付间隔。
 */
private fun Iterable<String>.asPacedCollectable(elementInterval: Duration): Collectable<String> {
    require(elementInterval.isFinite() && !elementInterval.isNegative()) {
        "elementInterval must be finite and non-negative"
    }

    if (elementInterval == Duration.ZERO) return asCollectable()

    return flowCollectable {
        var hasEmitted = false
        for (part in this@asPacedCollectable) {
            if (hasEmitted) {
                delay(elementInterval)
            }
            emit(part)
            hasEmitted = true
        }
    }
}
