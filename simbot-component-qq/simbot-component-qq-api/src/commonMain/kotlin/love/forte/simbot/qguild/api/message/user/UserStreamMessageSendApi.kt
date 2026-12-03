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

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.qguild.api.PostQQGuildApi
import love.forte.simbot.qguild.api.SimplePostApiDescription
import love.forte.simbot.qguild.common.ApiModel
import kotlin.jvm.JvmExposeBoxed
import kotlin.jvm.JvmInline
import kotlin.jvm.JvmStatic
import kotlin.jvm.JvmSynthetic

/**
 * [流式发送单聊消息](https://bot.q.qq.com/wiki/develop/api-v2/autogen/api/v2_users_user_openid_stream_messages.post.html)。
 *
 * 每次请求发送一个分片。首片由服务端分配流式消息 ID，后续分片携带上一分片响应中的 ID。
 *
 * @since 5.0
 */
public class UserStreamMessageSendApi private constructor(
    userOpenid: String,
    private val requestBody: Body,
) : PostQQGuildApi<UserStreamMessageSendResult>() {
    /**
     * [UserStreamMessageSendApi] 的描述与构建入口。
     */
    public companion object Factory : SimplePostApiDescription(
        "/v2/users/{user_openid}/stream_messages"
    ) {
        /**
         * 构建发送一个流式消息分片的请求。
         *
         * @param userOpenid 目标用户 OpenID。
         */
        @JvmStatic
        public fun create(userOpenid: String, body: Body): UserStreamMessageSendApi =
            UserStreamMessageSendApi(userOpenid, body)

        /**
         * 配置请求体并构建发送一个流式消息分片的请求。
         *
         * @param userOpenid 目标用户 OpenID。
         * @param block 分片请求体的配置。
         */
        @JvmSynthetic
        public inline fun create(userOpenid: String, block: Body.() -> Unit): UserStreamMessageSendApi =
            create(userOpenid, Body.create().apply(block))
    }

    /**
     * 单聊流式消息的请求路径。
     */
    override val path: Array<String> = arrayOf("v2", "users", userOpenid, "stream_messages")

    /**
     * 流式消息分片响应的反序列化策略。
     */
    override val resultDeserializationStrategy: DeserializationStrategy<UserStreamMessageSendResult>
        get() = UserStreamMessageSendResult.serializer()

    /**
     * 提供当前分片的请求体。
     */
    override fun createBody(): Any = requestBody

    /**
     * [UserStreamMessageSendApi] 的分片请求体。
     *
     * @property inputMode 输入模式。省略时由服务端按 [UserStreamMessageInputMode.Append] 处理。
     * @property inputState 正文的生成状态。
     * @property index 分片序号，从 0 开始递增。
     * @property contentType 正文格式。
     * @property contentRaw 按 [contentType] 指定的格式提供的正文。
     * @property eventId 被动回复的事件 ID，与 [msgId] 二选一。
     * @property msgId 被动回复的消息 ID，与 [eventId] 二选一。
     * @property streamMsgId 流式消息 ID。首片省略，后续分片使用上一分片的 [UserStreamMessageSendResult.id]。
     * @property msgSeq 用于去重的消息序号。
     * @property isWakeup 是否为召回消息。为 `true` 时，服务端跳过对 [eventId] 或 [msgId] 有效期的检查。
     */
    @OptIn(ExperimentalStdlibApi::class)
    @ApiModel
    @Serializable
    public class Body private constructor(
        @SerialName("input_mode")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @get:JvmExposeBoxed
        @set:JvmExposeBoxed
        public var inputMode: UserStreamMessageInputMode? = null,

        @SerialName("input_state")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @get:JvmExposeBoxed
        @set:JvmExposeBoxed
        public var inputState: UserStreamMessageInputState? = null,

        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var index: Int? = null,

        @SerialName("content_type")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @get:JvmExposeBoxed
        @set:JvmExposeBoxed
        public var contentType: UserStreamMessageContentType? = null,

        @SerialName("content_raw")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var contentRaw: String? = null,

        @SerialName("event_id")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var eventId: String? = null,

        @SerialName("msg_id")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var msgId: String? = null,

        @SerialName("stream_msg_id")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var streamMsgId: String? = null,

        @SerialName("msg_seq")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var msgSeq: Int? = null,

        @SerialName("is_wakeup")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        public var isWakeup: Boolean? = null
    ) {


        /**
         * [Body] 的构建入口。
         */
        public companion object {
            /**
             * 创建一份尚未设置字段的分片请求体。
             */
            @JvmStatic
            public fun create(): Body = Body()
        }
    }
}


/**
 * 单聊流式消息正文的输入模式。
 *
 * @property value QQ 接口使用的输入模式字符串。
 * @since 5.0
 */
@OptIn(ExperimentalStdlibApi::class)
@JvmInline
@JvmExposeBoxed
@Serializable
@Suppress("PropertyName", "VariableNaming")
public value class UserStreamMessageInputMode private constructor(public val value: String) {
    companion {
        public const val APPEND_VALUE: String = "append"
        public const val REPLACE_VALUE: String = "replace"

        /**
         * 将正文追加到待下发内容。
         */
        public val Append: UserStreamMessageInputMode = UserStreamMessageInputMode(APPEND_VALUE)

        /**
         * 提交完整正文，并保留已下发的前缀。
         */
        public val Replace: UserStreamMessageInputMode = UserStreamMessageInputMode(REPLACE_VALUE)

        /**
         * 由 QQ 接口的原始值构建输入模式。
         */
        public fun of(value: String): UserStreamMessageInputMode = UserStreamMessageInputMode(value)
    }
}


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

/**
 * 单聊流式消息的正文格式。
 *
 * @property value QQ 接口使用的正文格式字符串。
 * @since 5.0
 */
@OptIn(ExperimentalStdlibApi::class)
@JvmInline
@JvmExposeBoxed
@Serializable
@Suppress("VariableNaming", "PropertyName")
public value class UserStreamMessageContentType private constructor(public val value: String) {
    /**
     * 正文格式的预定义值与构建入口。
     */
    companion {
        public const val TEXT_VALUE: String = "text"
        public const val MARKDOWN_VALUE: String = "markdown"

        /**
         * 纯文本正文。
         */
        public val Text: UserStreamMessageContentType = UserStreamMessageContentType(TEXT_VALUE)

        /**
         * Markdown 正文。
         */
        public val Markdown: UserStreamMessageContentType = UserStreamMessageContentType(MARKDOWN_VALUE)

        /**
         * 由 QQ 接口的原始值构建正文格式。
         */
        public fun of(value: String): UserStreamMessageContentType = UserStreamMessageContentType(value)
    }
}

/**
 * [UserStreamMessageSendApi] 的分片响应。
 *
 * @property id 流式消息 ID，用于后续分片。
 * @property timestamp 消息发送时间，使用 RFC3339 格式。
 * @property extInfo 消息扩展信息。
 * @property remainMsgLen 流式消息剩余可用字符数。
 * @since 5.0
 */
@ApiModel
@Serializable
public class UserStreamMessageSendResult
// @ApiModelConstructor
private constructor(
    public val id: String,
    public val timestamp: String,
    @SerialName("ext_info")
    public val extInfo: ExtInfo? = null,
    @SerialName("remain_msg_len")
    public val remainMsgLen: Int? = null,
) {
    /**
     * 流式消息的扩展信息。
     *
     * @property refIdx 引用消息索引。
     */
    @ApiModel
    @Serializable
    public class ExtInfo private constructor(@SerialName("ref_idx") public val refIdx: String? = null)
}
