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

package love.forte.simbot.component.qguild.message

import kotlinx.serialization.Serializable
import love.forte.simbot.message.Message
import love.forte.simbot.message.Messages
import love.forte.simbot.qguild.api.message.GroupAndC2CSendBody
import love.forte.simbot.qguild.common.DataClassCompatibilities
import love.forte.simbot.qguild.model.MessageMedia


/**
 * 一个用于发送的 media 消息内容，内含 [fileInfo][MessageMedia.fileInfo] 信息。
 *
 * @author ForteScarlet
 */
@Serializable
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class QGMedia(public val media: MessageMedia) : QGMessageElement {
    override fun equals(other: Any?): Boolean =
        other is QGMedia && media == other.media

    override fun hashCode(): Int = media.hashCode()

    override fun toString(): String = "QGMedia(media=$media)"

    /**
     * 兼容旧版解构，返回 [media]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("media"), DeprecationLevel.ERROR)
    public operator fun component1(): MessageMedia = media

    /**
     * 创建副本。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("QGMedia(media)", "love.forte.simbot.component.qguild.message.QGMedia"),
        level = DeprecationLevel.ERROR
    )
    public fun copy(media: MessageMedia = this.media): QGMedia =
        QGMedia(media)
}

internal object MediaParser : SendingMessageParser {
    override suspend fun invoke(
        index: Int,
        element: Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.BuilderContext
    ) {
        // Channel not supported media
    }

    override suspend fun invoke(
        index: Int,
        element: Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.GroupAndC2CBuilderContext
    ) {
        if (element is QGMedia) {
            val builder = builderContext.builderOrNew {
                isTextOrMedia(it.msgType) && it.media == null
            }.apply {
                msgType = GroupAndC2CSendBody.MSG_TYPE_MEDIA
            }

            builder.media = element.media
            if (builder.content.isEmpty()) {
                builder.content = " "
            }
        }
    }
}
