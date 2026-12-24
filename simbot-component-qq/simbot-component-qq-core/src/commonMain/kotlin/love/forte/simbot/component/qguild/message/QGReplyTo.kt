/*
 *     Copyright (c) 2022-2026. ForteScarlet.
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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.literal
import love.forte.simbot.message.Message
import love.forte.simbot.message.Messages
import love.forte.simbot.qguild.api.message.MessageSendApi
import love.forte.simbot.qguild.common.DataClassCompatibilities
import kotlin.jvm.JvmOverloads

/**
 *
 * QQ频道机器人为公域时可能需要指定一个回复消息的目标，通过拼接 [QGReplyTo] 到当前消息列表中来提供一个回复消息的目标信息。
 *
 * [QGReplyTo] 是一个仅用于发送的消息，不会在 [QGMessageContent.messages] 中得到。
 *
 * [QGReplyTo] 在消息链中被解析时，如果存在，会**覆盖**当前所有已经被解析存在的消息体的 [msgId][MessageSendApi.Body.msgId]，
 * 但是无法影响到尚未被构建的未知 builder。
 *
 * 更多相关说明参考 [MessageParsers.parse]。
 *
 * @author ForteScarlet
 */
@SerialName("qg.replyTo")
@Serializable
@QGSendOnly
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class QGReplyTo @JvmOverloads constructor(
    public val id: ID,
    public val seq: Int? = null
) : QGMessageElement {
    override fun equals(other: Any?): Boolean =
        other is QGReplyTo && id == other.id && seq == other.seq

    override fun hashCode(): Int = 31 * id.hashCode() + seq.hashCode()

    override fun toString(): String = "QGReplyTo(id=$id, seq=$seq)"

    /**
     * 兼容旧版解构，返回 [id]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("id"), DeprecationLevel.ERROR)
    public operator fun component1(): ID = id

    /**
     * 兼容旧版解构，返回 [seq]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("seq"), DeprecationLevel.ERROR)
    public operator fun component2(): Int? = seq

    /**
     * 创建副本。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("QGReplyTo(id, seq)", "love.forte.simbot.component.qguild.message.QGReplyTo"),
        level = DeprecationLevel.ERROR
    )
    public fun copy(id: ID = this.id, seq: Int? = this.seq): QGReplyTo =
        QGReplyTo(id, seq)
}

internal object ReplyToParser : SendingMessageParser {
    override suspend fun invoke(
        index: Int,
        element: Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.BuilderContext
    ) {
        if (element is QGReplyTo) {
            builderContext.builders.forEach {
                it.msgId = element.id.literal
            }
        }
    }

    override suspend fun invoke(
        index: Int,
        element: Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.GroupAndC2CBuilderContext
    ) {
        if (element is QGReplyTo) {
            builderContext.builders.forEach {
                it.msgId = element.id.literal
                element.seq?.also { seq -> it.msgSeq = seq }
            }
        }
    }
}
