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

package love.forte.simbot.component.qguild.internal.friend

import love.forte.simbot.ability.SendOption
import love.forte.simbot.common.atomic.AtomicInt
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.id.literal
import love.forte.simbot.component.qguild.friend.QGFriend
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.component.qguild.internal.bot.newSupervisorCoroutineContext
import love.forte.simbot.component.qguild.internal.message.interceptSend
import love.forte.simbot.component.qguild.internal.message.sendUserStreamMessageDirect
import love.forte.simbot.component.qguild.internal.message.streamMessageTerminal
import love.forte.simbot.component.qguild.message.*
import love.forte.simbot.event.InteractionMessage
import love.forte.simbot.message.Message
import love.forte.simbot.message.MessageContent
import love.forte.simbot.message.MessageReceipt
import love.forte.simbot.qguild.ExperimentalQGMediaApi
import love.forte.simbot.qguild.api.message.GroupAndC2CSendBody
import love.forte.simbot.qguild.event.C2CMessageCreate
import love.forte.simbot.qguild.model.UserInfo
import love.forte.simbot.resource.Resource
import kotlin.coroutines.CoroutineContext


/**
 *
 * @author ForteScarlet
 */
internal class QGFriendImpl(
    private val bot: QGBotImpl,
    override val id: ID,
    private val eventId: String? = null,
    private val sourceEvent: C2CMessageCreate.Data? = null,
    private val msgSeq: AtomicInt? = null,
    override val userInfo: UserInfo? = null,
) : QGFriend {
    override val sourceAuthor: C2CMessageCreate.Author?
        get() = sourceEvent?.author

    override val coroutineContext: CoroutineContext =
        bot.newSupervisorCoroutineContext()

    override suspend fun uploadMedia(url: String, type: Int): QGMedia {
        return bot.uploadUserMedia(id, url, type)
    }

    @ExperimentalQGMediaApi
    override suspend fun uploadMedia(resource: Resource, type: Int): QGMedia {
        return bot.uploadUserMedia(id, resource, type)
    }

    private fun GroupAndC2CSendBody.initMsgIdAndSeq() {
        if (msgId == null) {
            if (sourceEvent != null) {
                msgId = sourceEvent.id
            } else if (eventId == null && this@QGFriendImpl.eventId != null) {
                eventId = this@QGFriendImpl.eventId
            }
        }

        if (msgSeq == null && this@QGFriendImpl.msgSeq != null) {
            msgSeq = this@QGFriendImpl.msgSeq.getAndIncrement()
        }
    }

    /**
     * 保留发送选项，并让本次操作只进入一次拦截链。
     */
    override suspend fun send(text: String, vararg options: SendOption): MessageReceipt =
        bot.interceptSend(
            this,
            InteractionMessage.valueOf(text),
            options.toList(),
            ::sendByInteractionMessage
        )

    /**
     * 保留发送选项，并让本次操作只进入一次拦截链。
     */
    override suspend fun send(message: Message, vararg options: SendOption): MessageReceipt =
        bot.interceptSend(
            this,
            InteractionMessage.valueOf(message),
            options.toList(),
            ::sendByInteractionMessage
        )

    /**
     * 保留发送选项，并让本次操作只进入一次拦截链。
     */
    override suspend fun send(messageContent: MessageContent, vararg options: SendOption): MessageReceipt =
        bot.interceptSend(
            this,
            InteractionMessage.valueOf(messageContent),
            options.toList(),
            ::sendByInteractionMessage
        )

    override suspend fun send(message: QGStreamMessage): QGMessageReceipt =
        bot.interceptSend(
            source = this,
            message = QGStreamInteractionMessage.create(message),
            options = emptyList(),
            send = streamMessageTerminal(::sendStreamByInteractionMessage),
        )

    /**
     * 根据拦截后的消息选择发送方式，并保留此好友绑定的回复凭据。
     */
    private suspend fun sendStreamByInteractionMessage(context: QGMessageSendContext): QGMessageReceipt {
        val message = context.message
        if (message !is QGStreamInteractionMessage) {
            return sendByInteractionMessage(context)
        }

        val msgId = sourceEvent?.id
        return bot.sendUserStreamMessageDirect(
            openid = id.literal,
            message = message.message,
            msgId = msgId,
            eventId = if (msgId == null) eventId else null,
            msgSeq = msgSeq?.getAndIncrement(),
        )
    }

    private suspend fun sendByInteractionMessage(context: QGMessageSendContext): QGMessageReceipt {
        return when (val message = context.message) {
            is InteractionMessage.Extension -> error("Unknown type of InteractionMessage: $message")
            is InteractionMessage.Text -> {
                bot.sendUserMessageDirect(
                    openid = id.literal,
                    text = message.text,
                    msgType = GroupAndC2CSendBody.MSG_TYPE_TEXT,
                ) {
                    initMsgIdAndSeq()
                }
            }

            is InteractionMessage.Message -> {
                bot.sendUserMessageDirect(
                    openid = id.literal,
                    message = message.message,
                ) {
                    initMsgIdAndSeq()
                }
            }

            is InteractionMessage.MessageContent -> {
                bot.sendUserMessageDirect(
                    openid = id.literal,
                    messageContent = message.messageContent,
                ) {
                    initMsgIdAndSeq()
                }
            }
        }
    }

    override suspend fun send(text: String): MessageReceipt =
        send(text, *emptyArray<SendOption>())

    override suspend fun send(message: Message): MessageReceipt =
        send(message, *emptyArray<SendOption>())

    override suspend fun send(messageContent: MessageContent): MessageReceipt =
        send(messageContent, *emptyArray<SendOption>())
}

internal fun C2CMessageCreate.Data.toFriend(
    bot: QGBotImpl,
    seq: AtomicInt? = null,
): QGFriendImpl =
    QGFriendImpl(
        bot = bot,
        id = author.userOpenid.ID,
        eventId = null,
        sourceEvent = this,
        msgSeq = seq
    )

internal fun idFriend(
    bot: QGBotImpl,
    id: ID,
    eventId: String? = null,
    seq: AtomicInt? = null,
    userInfo: UserInfo? = null,
): QGFriendImpl =
    QGFriendImpl(
        bot = bot,
        id = id,
        eventId = eventId,
        sourceEvent = null,
        msgSeq = seq,
        userInfo = userInfo,
    )
