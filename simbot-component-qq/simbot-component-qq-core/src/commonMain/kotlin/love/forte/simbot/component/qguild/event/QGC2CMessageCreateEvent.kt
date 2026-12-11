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

package love.forte.simbot.component.qguild.event

import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.time.Timestamp
import love.forte.simbot.component.qguild.bot.QGBot
import love.forte.simbot.component.qguild.friend.QGFriend
import love.forte.simbot.component.qguild.message.QGGroupAndC2CMessageContent
import love.forte.simbot.component.qguild.message.QGMessageReceipt
import love.forte.simbot.component.qguild.message.QGStreamMessage
import love.forte.simbot.component.qguild.utils.toTimestamp
import love.forte.simbot.event.ContactMessageEvent
import love.forte.simbot.message.Message
import love.forte.simbot.message.MessageContent
import love.forte.simbot.qguild.event.C2CMessageCreate
import love.forte.simbot.qguild.event.C2CMessageType
import love.forte.simbot.suspendrunner.ST
import love.forte.simbot.suspendrunner.STP
import kotlin.jvm.JvmExposeBoxed


/**
 * 一个C2C单聊消息事件。
 *
 * @see C2CMessageCreate
 *
 * @author ForteScarlet
 */
public abstract class QGC2CMessageCreateEvent : QGBaseMessageEvent<C2CMessageCreate>(), ContactMessageEvent {
    abstract override val bot: QGBot

    abstract override val id: ID

    override val time: Timestamp
        get() = sourceEventEntity.data.timestamp.toTimestamp()

    override val authorId: ID
        get() = sourceEventEntity.data.author.userOpenid.ID

    /**
     * 平台定义的消息类型。
     *
     * 当上游事件未提供该字段时为 `null`。
     *
     * @since 5.0
     */
    @OptIn(ExperimentalStdlibApi::class)
    @get:JvmExposeBoxed
    public val messageType: C2CMessageType?
        get() = sourceEventEntity.data.messageType

    /**
     * C2C 消息的来源和场景扩展信息。
     *
     * 自定义菜单的开关结果位于 [C2CMessageCreate.MessageScene.ext]；
     * 当上游事件未提供该字段时为 `null`。
     *
     * @since 5.0
     */
    public val messageScene: C2CMessageCreate.MessageScene?
        get() = sourceEventEntity.data.messageScene

    /**
     * 消息携带的结构化卡片。
     *
     * @since 5.0
     */
    public val arkData: C2CMessageCreate.ArkData?
        get() = sourceEventEntity.data.arkData

    /**
     * 随消息收到的结构化元素，按上游顺序排列。
     *
     * @since 5.0
     */
    public val messageElements: List<C2CMessageCreate.MsgElement>
        get() = sourceEventEntity.data.messageElements

    /**
     * 随引用消息收到的原文快照。
     *
     * 仅在顶层元素中有唯一匹配的引用索引时返回。
     *
     * @since 5.0
     */
    public val referencedMessage: C2CMessageCreate.MsgElement?
        get() {
            if (messageType != C2CMessageType.ReferenceMessage) {
                return null
            }

            val index = messageScene?.referencedMessageIndex ?: return null
            return messageElements.singleOrNull { it.messageIndex == index }
        }

    abstract override val messageContent: QGGroupAndC2CMessageContent

    /**
     * 消息事件来源的 [QGFriend]
     */
    @STP
    abstract override suspend fun content(): QGFriend

    /**
     * 向此用户目标回复消息。
     */
    @ST
    abstract override suspend fun reply(text: String): QGMessageReceipt

    /**
     * 向此用户目标回复消息。
     */
    @ST
    abstract override suspend fun reply(message: Message): QGMessageReceipt

    /**
     * 向此用户目标回复消息。
     */
    @ST
    abstract override suspend fun reply(messageContent: MessageContent): QGMessageReceipt

    /**
     * 用流式消息回复此事件的原消息，结束分片成功后返回回执。
     *
     * @throws UnsupportedOperationException 拦截器指定了 QQ 消息引用的 option。
     * @since 5.0
     */
    @ST
    public abstract suspend fun reply(message: QGStreamMessage): QGMessageReceipt
}
