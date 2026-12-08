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
 * 快捷地使用 flow 发送流式消息列表。
 *
 * 为了明确区分消息 part 中的元素是否为*最后一个*以用于区分 state 参数何时应该切换为 DONE,
 * 在收集 [messageParts] 的过程中，实际发送 API 的时机会延迟一个元素。
 * 例如 `flow("这是", "一条", "消息")` 会在收集到 `"一条"` 的时候发送 GENERATING 状态的 `"这是"`。
 * 依此类推，当整个 flow 完全结束后，才会通过 API 发送 DONE 状态的 `"消息"`。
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
): Flow<UserStreamMessageSendResult> {
    return flow {
        var index = 0
        var nextMessage: String? = null
        var streamMsgId: String? = null

        messageParts.collect { value ->
            if (nextMessage != null) {
                val api = UserStreamMessageSendApi.create(openid) {
                    this.index = index++
                    this.contentType = contentType
                    this.inputMode = inputMode
                    inputState = UserStreamMessageInputState.Generating
                    contentRaw = value
                    this.eventId = eventId
                    this.msgId = msgId
                    this.isWakeup = isWakeup
                    this.streamMsgId = streamMsgId
                }

                val result = request(api)
                streamMsgId = result.id
                emit(result)
            }
            nextMessage = value
        }
        // Done, the latest
        val latestMessage = nextMessage
        if (latestMessage != null) {
            val lastestApi = UserStreamMessageSendApi.create(openid) {
                this.index = index++
                this.contentType = contentType
                this.inputMode = inputMode
                inputState = UserStreamMessageInputState.Done
                contentRaw = latestMessage
                this.eventId = eventId
                this.msgId = msgId
                this.isWakeup = isWakeup
                this.streamMsgId = streamMsgId
            }

            emit(request(lastestApi))
        }
    }
}
