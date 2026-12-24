/*
 *     Copyright (c) 2023-2026. ForteScarlet.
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
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.id.literal
import love.forte.simbot.message.MessageReference
import love.forte.simbot.message.Messages
import love.forte.simbot.qguild.api.message.MessageSendApi
import love.forte.simbot.qguild.model.Message
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic


/**
 * QQ频道的消息引用。与 [Message.Reference] 对应。
 *
 * [QGReference] 在消息链中被解析时，如果存在，会**覆盖**当前所有已经被解析存在的消息体的 [messageReference][MessageSendApi.Body.messageReference]，
 * 但是无法影响到尚未被构建的未知 builder。
 *
 * 更多相关说明参考 [MessageParsers.parse]。
 *
 * @author ForteScarlet
 */
@SerialName("qg.reference")
@Serializable
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class QGReference private constructor(
    public val messageId: ID,
    public val ignoreGetMessageError: Boolean,
    public val channelId: ID?
) : QGMessageElement, MessageReference {
    override val id: ID
        get() = messageId

    /**
     * 根据消息 ID 和错误处理选项构造 [Message.Reference]。
     */
    public val source: Message.Reference
        get() = Message.Reference(messageId.literal, ignoreGetMessageError)

    public companion object {
        /**
         * 直接通过 [Message.Reference] 构造一个 [QGReference]。
         */
        @JvmStatic
        @JvmName("of")
        @JvmOverloads
        public fun Message.Reference.toMessage(channelId: ID? = null): QGReference =
            QGReference(messageId.ID, ignoreGetMessageError, channelId)

        /**
         * 通过属性构造 [QGReference]。
         *
         * @param messageId 同 [Message.Reference.messageId]
         * @param ignoreGetMessageError 同 [Message.Reference.ignoreGetMessageError]
         *
         */
        @JvmStatic
        @JvmOverloads
        public fun create(messageId: ID, ignoreGetMessageError: Boolean = false, channelId: ID? = null): QGReference =
            QGReference(messageId, ignoreGetMessageError, channelId)
    }

    override fun equals(other: Any?): Boolean {
        if (other !is QGReference) return false

        if (messageId != other.messageId) return false
        if (ignoreGetMessageError != other.ignoreGetMessageError) return false
        return channelId == other.channelId
    }

    override fun hashCode(): Int {
        var result = messageId.hashCode()
        result = 31 * result + ignoreGetMessageError.hashCode()
        result = 31 * result + channelId.hashCode()
        return result
    }

    override fun toString(): String {
        return "QGReference(messageId=$messageId, ignoreGetMessageError=$ignoreGetMessageError, channelId=$channelId)"
    }


}


internal object ReferenceParser : SendingMessageParser {
    private fun MessageReference.toReference(): Message.Reference =
        if (this is QGReference) source else Message.Reference(messageId = id.literal)

    override suspend fun invoke(
        index: Int,
        element: love.forte.simbot.message.Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.BuilderContext
    ) {
        if (element !is MessageReference) return
        val reference = element.toReference()
        builderContext.builders.forEach { it.messageReference = reference }
    }

    override suspend fun invoke(
        index: Int,
        element: love.forte.simbot.message.Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.GroupAndC2CBuilderContext
    ) {
        if (element !is MessageReference) return
        val reference = element.toReference()
        builderContext.builders.forEach { it.messageReference = reference }
    }
}
