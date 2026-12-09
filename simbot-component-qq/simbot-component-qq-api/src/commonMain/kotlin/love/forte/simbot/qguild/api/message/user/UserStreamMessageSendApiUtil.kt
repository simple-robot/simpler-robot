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

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 用于便捷流式消息发送的正文输入内容，其中通过 [isDone] 来判断是否抵达最后一条消息。
 * @property content 正文内容。
 * @property isDone 是否为最后一条消息。如果为 true，
 * 则消息发送 API 会将此条消息的 inputState 修改设置为 [UserStreamMessageInputState.Done]。
 */
public class UserStreamMessageInput private constructor(
    public val content: String,
    public val isDone: Boolean,
) {
    override fun toString(): String {
        return "UserStreamMessageInput(content='$content', isDone=$isDone)"
    }

    companion {
        public fun create(content: String, isDone: Boolean = false): UserStreamMessageInput {
            return UserStreamMessageInput(content, isDone)
        }
    }
}

/**
 * 按顺序发送流式正文，并在正文来源正常结束时将最后一段标记为完成。
 *
 * 收到下一段 [messageParts] 时才以 [UserStreamMessageInputState.Generating] 发送上一段。
 * 例如，收到 `"一条"` 时发送上一段 `"这是"`，正常结束时以 [UserStreamMessageInputState.Done] 发送末段。
 *
 * ## 限流
 * 官方 API 存在调用速率限流。因此建议提供的 [messageParts] 可以适当的对元素进行缓冲、
 * 聚合（例如持续聚合到一整行消息之后再发射元素），
 * 或针对每个元素的发射进行延迟，例如：
 * ```Kotlin
 * flowOf(1, 2, 3).transform { value ->
 *     // 每个元素延迟 100 ms 后再发送出去
 *     delay(100.milliseconds)
 *     emit(value)
 * }
 * ```
 *
 * @return 每次调用 API 时得到的返回值。是基于 messageParts 处理流程的冷流，
 * 必须进行明确收集时才会真正调用 API 和执行逻辑。
 *
 * @since 5.0
 */
public inline fun sendUserStreamMessages(
    openid: String,
    eventId: String?,
    msgId: String?,
    inputMode: UserStreamMessageInputMode = UserStreamMessageInputMode.APPEND,
    contentType: UserStreamMessageContentType = UserStreamMessageContentType.MARKDOWN,
    isWakeup: Boolean = false,
    messageParts: Flow<String>,
    crossinline request: suspend (UserStreamMessageSendApi) -> UserStreamMessageSendResult
): Flow<UserStreamMessageSendResult> = sendUserStreamMessages(
    openid = openid,
    eventId = eventId,
    msgId = msgId,
    inputMode = inputMode,
    contentType = contentType,
    isWakeup = isWakeup,
    messageParts = messageParts,
    msgSeq = null,
    request = request,
)

/**
 * 使用同一消息序号按顺序发送流式正文。
 *
 * 收到下一段时以 [UserStreamMessageInputState.Generating] 原样发送上一段。
 * 正文来源正常结束时以 [UserStreamMessageInputState.Done] 发送末段。
 *
 * @param messageParts 提供各分片正文的来源。
 * @param msgSeq 整条流复用的消息序号。传入 `null` 时省略此字段。
 * @param isWakeup 是否为召回消息。传入 `null` 时省略此字段。
 * @param request 发出各分片请求并返回响应。
 * @return 收集时才发出请求的冷流，按发送顺序提供各分片的响应。
 * @since 5.0
 */
public inline fun sendUserStreamMessages(
    openid: String,
    eventId: String?,
    msgId: String?,
    inputMode: UserStreamMessageInputMode = UserStreamMessageInputMode.APPEND,
    contentType: UserStreamMessageContentType = UserStreamMessageContentType.MARKDOWN,
    isWakeup: Boolean? = null,
    messageParts: Flow<String>,
    msgSeq: Int?,
    crossinline request: suspend (UserStreamMessageSendApi) -> UserStreamMessageSendResult
): Flow<UserStreamMessageSendResult> = flow {
    var index = 0
    var streamMsgId: String? = null

    val sendPart: suspend (String, UserStreamMessageInputState) -> Unit = { part, state ->
        val api = UserStreamMessageSendApi.create(openid) {
            this.index = index
            this.contentType = contentType
            this.inputMode = inputMode
            inputState = state
            contentRaw = part
            this.eventId = eventId
            this.msgId = msgId
            this.msgSeq = msgSeq
            this.isWakeup = isWakeup
            this.streamMsgId = streamMsgId
        }

        val result = request(api)
        index++
        streamMsgId = result.id
        emit(result)
    }

    var pending: String? = null
    messageParts.collect { part ->
        pending?.let { sendPart(it, UserStreamMessageInputState.Generating) }
        pending = part
    }
    pending?.let { sendPart(it, UserStreamMessageInputState.Done) }
}
