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

package love.forte.simbot.component.qguild.internal.message

import kotlinx.coroutines.flow.last
import love.forte.simbot.common.atomic.atomic
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.qguild.bot.QGBot
import love.forte.simbot.component.qguild.message.QGMessageReceipt
import love.forte.simbot.component.qguild.message.QGSingleIdMessageReceipt
import love.forte.simbot.component.qguild.message.QGStreamMessage
import love.forte.simbot.qguild.api.message.user.sendUserStreamMessages
import love.forte.simbot.qguild.stdlib.requestDataBy

/**
 * 一条逻辑消息提供只能执行一次的发送终端。
 */
internal fun <T> streamMessageTerminal(
    send: suspend (T) -> QGMessageReceipt,
): suspend (T) -> QGMessageReceipt {
    val invoked = atomic(false)
    return { context ->
        check(invoked.compareAndSet(expect = false, value = true)) {
            "The QQ stream message terminal has already been invoked"
        }
        send(context)
    }
}

/**
 * 发送一条带被动回复目标的单聊流式消息，并返回结束分片确认的回执。
 *
 * @param msgSeq 整条流使用的回复序号。
 */
internal suspend fun QGBot.sendUserStreamMessageDirect(
    openid: String,
    message: QGStreamMessage,
    msgId: String? = null,
    eventId: String? = null,
    msgSeq: Int? = null,
): QGMessageReceipt {
    if (msgId == null && eventId == null) {
        throw UnsupportedOperationException("QQ stream messages require a passive reply anchor")
    }

    val result = sendUserStreamMessages(
        openid = openid,
        eventId = eventId,
        msgId = msgId,
        contentType = message.contentType,
        messageParts = message.content.asFlow(),
        msgSeq = msgSeq,
    ) { it.requestDataBy(source) }.last()

    return object : QGSingleIdMessageReceipt() {
        override val id: ID = result.id.ID
    }
}
