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

@file:OptIn(ExperimentalStdlibApi::class)
@file:Suppress("PropertyName", "VariableNaming")

package love.forte.simbot.qguild.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import love.forte.simbot.qguild.common.DataClassCompatibilities
import love.forte.simbot.qguild.common.EventModelConstructor
import love.forte.simbot.qguild.model.Message
import kotlin.jvm.JvmExposeBoxed
import kotlin.jvm.JvmInline

/**
 * C2C 单聊消息类型。
 *
 * 已知类型：`0` 普通文本、`3` 结构化卡片、`101` 并行消息、`102` 聊天记录、`103` 引用消息。
 *
 * [of] 限制为当前已知类型；通过序列化读取上游新增的类型时仍会保留其原始值。
 *
 * @since 5.0
 * @see C2CMessageCreate.Data.messageType
 */
@JvmInline
@JvmExposeBoxed
@Serializable
public value class C2CMessageType private constructor(public val value: Int) {
    companion {
        /** 普通文本消息的原始值。 */
        public const val TEXT_VALUE: Int = 0

        /** 结构化卡片消息的原始值。 */
        public const val ARK_VALUE: Int = 3

        /** 并行消息的原始值。 */
        public const val PARALLEL_MESSAGE_VALUE: Int = 101

        /** 聊天记录消息的原始值。 */
        public const val CHAT_RECORD_VALUE: Int = 102

        /** 引用消息的原始值。 */
        public const val REFERENCE_MESSAGE_VALUE: Int = 103

        /** 普通文本消息。 */
        public val Text: C2CMessageType = C2CMessageType(TEXT_VALUE)

        /** 结构化卡片消息。 */
        public val Ark: C2CMessageType = C2CMessageType(ARK_VALUE)

        /** 并行消息。 */
        public val ParallelMessage: C2CMessageType = C2CMessageType(PARALLEL_MESSAGE_VALUE)

        /** 聊天记录消息。 */
        public val ChatRecord: C2CMessageType = C2CMessageType(CHAT_RECORD_VALUE)

        /** 引用消息。 */
        public val ReferenceMessage: C2CMessageType = C2CMessageType(REFERENCE_MESSAGE_VALUE)

        /**
         * 根据当前已知的原始值构建 [C2CMessageType]。
         *
         * @throws IllegalArgumentException [value] 不是已知的消息类型值时抛出
         */
        public fun of(value: Int): C2CMessageType = when (value) {
            TEXT_VALUE -> Text
            ARK_VALUE -> Ark
            PARALLEL_MESSAGE_VALUE -> ParallelMessage
            CHAT_RECORD_VALUE -> ChatRecord
            REFERENCE_MESSAGE_VALUE -> ReferenceMessage
            else -> throw IllegalArgumentException("Unknown C2C message type: $value")
        }
    }
}

/**
 * [单聊消息](https://bot.q.qq.com/wiki/develop/api-v2/autogen/event/c2c_message_create.html)
 *
 * 触发场景	用户在单聊发送消息给机器人
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.C2C_MESSAGE_CREATE_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.C2C_MESSAGE_CREATE_TYPE)
public data class C2CMessageCreate @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: Data,
) : Signal.Dispatch() {

    /**
     * The data of [C2CMessageCreate.data].
     *
     * @property id 平台方消息ID，可以用于被动消息发送
     * @property author 发送者
     * @property content 文本消息内容
     * @property timestamp 消息生产时间（RFC3339）
     * @property messageType 消息类型。0=普通文本, 3=结构化卡片, 101=并行消息, 102=聊天记录, 103=引用消息
     * @property messageScene 消息场景；自定义菜单开关操作的设置结果位于 [MessageScene.ext] 中
     * @property attachments 富媒体文件附件，文件类型："图片，语音，视频，文件"
     * `{"content_type": "", "filename": "", "height": "", "width": "", "size": "", "url": ""}`
     *
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
    @Serializable
    public class Data internal constructor(
        public val id: String,
        public val author: Author,
        public val content: String,
        public val timestamp: String,
        public val attachments: List<Message.Attachment> = emptyList(),
        /**
         * 消息类型。
         *
         * @since 5.0
         */
        @SerialName("message_type")
        @get:JvmExposeBoxed
        public val messageType: C2CMessageType? = null,
        /**
         * 消息场景信息。
         *
         * @since 5.0
         */
        @SerialName("message_scene")
        public val messageScene: MessageScene? = null,
        /**
         * 结构化卡片数据。
         * @since 5.0
         */
        @SerialName("ark_data")
        public val arkData: ArkData? = null,
        /**
         * 消息元素，包含引用的内容或其他嵌套消息。
         * @since 5.0
         */
        @SerialName("msg_elements")
        public val messageElements: List<MsgElement> = emptyList(),
    ) {
        @Deprecated(
            DataClassCompatibilities.DEPRECATED_CONSTRUCTOR_MESSAGE,
            level = DeprecationLevel.ERROR
        )
        @EventModelConstructor
        public constructor(
            id: String,
            author: Author,
            content: String,
            timestamp: String,
            attachments: List<Message.Attachment> = emptyList(),
        ) : this(
            id = id,
            author = author,
            content = content,
            timestamp = timestamp,
            attachments = attachments,
            messageType = null,
            messageScene = null,
        )

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("id"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = id

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("author"), level = DeprecationLevel.ERROR)
        public operator fun component2(): Author = author

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("content"), level = DeprecationLevel.ERROR)
        public operator fun component3(): String = content

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("timestamp"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component4(): String = timestamp

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("attachments"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component5(): List<Message.Attachment> = attachments

        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(
            id: String = this.id,
            author: Author = this.author,
            content: String = this.content,
            timestamp: String = this.timestamp,
            attachments: List<Message.Attachment> = this.attachments,
        ): Data = Data(
            id = id,
            author = author,
            content = content,
            timestamp = timestamp,
            attachments = attachments,
            messageType = messageType,
            messageScene = messageScene,
            arkData = arkData,
            messageElements = messageElements,
        )

        override fun equals(other: Any?): Boolean =
            other is Data &&
                id == other.id &&
                author == other.author &&
                content == other.content &&
                timestamp == other.timestamp &&
                attachments == other.attachments &&
                messageType == other.messageType &&
                messageScene == other.messageScene &&
                arkData == other.arkData &&
                messageElements == other.messageElements

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + author.hashCode()
            result = 31 * result + content.hashCode()
            result = 31 * result + timestamp.hashCode()
            result = 31 * result + attachments.hashCode()
            result = 31 * result + messageType.hashCode()
            result = 31 * result + messageScene.hashCode()
            result = 31 * result + arkData.hashCode()
            result = 31 * result + messageElements.hashCode()
            return result
        }

        override fun toString(): String {
            return "Data(id=$id, author=$author, content=$content, timestamp=$timestamp, " +
                "attachments=$attachments, messageType=$messageType, messageScene=$messageScene, " +
                "arkData=$arkData, messageElements=$messageElements)"
        }
    }

    /**
     * 单聊消息中收到的结构化卡片。
     *
     * @property prompt 卡片的操作提示文本。
     * @property arkType 平台定义的卡片类型。
     * @property arkName 卡片类型的显示名称。
     * @property fields 卡片的扩展字段，内容随卡片类型变化。
     * @since 5.0
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
    @Serializable
    public class ArkData @EventModelConstructor internal constructor(
        public val prompt: String? = null,
        @SerialName("ark_type")
        public val arkType: String? = null,
        @SerialName("ark_name")
        public val arkName: String? = null,
        public val fields: JsonObject? = null,
    ) {
        override fun equals(other: Any?): Boolean =
            other is ArkData &&
                prompt == other.prompt &&
                arkType == other.arkType &&
                arkName == other.arkName &&
                fields == other.fields

        override fun hashCode(): Int {
            var result = prompt.hashCode()
            result = 31 * result + arkType.hashCode()
            result = 31 * result + arkName.hashCode()
            result = 31 * result + fields.hashCode()
            return result
        }

        override fun toString(): String {
            return "ArkData(prompt=$prompt, arkType=$arkType, " +
                "arkName=$arkName, fields=$fields)"
        }
    }

    /**
     * 单聊消息中的一个元素，可以包含子元素。
     *
     * @property messageIndex 元素的引用索引。
     * @property messageType 平台定义的消息类型。
     * @property content 元素的文本正文。
     * @property attachments 元素携带的附件。
     * @property arkData 元素携带的结构化卡片。
     * @property messageElements 元素中的子消息，按上游顺序排列。
     * @since 5.0
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
    @Serializable
    public class MsgElement @EventModelConstructor internal constructor(
        @SerialName("msg_idx")
        public val messageIndex: String? = null,
        @SerialName("message_type")
        @get:JvmExposeBoxed
        public val messageType: C2CMessageType? = null,
        public val content: String? = null,
        public val attachments: List<Message.Attachment> = emptyList(),
        @SerialName("ark_data")
        public val arkData: ArkData? = null,
        @SerialName("msg_elements")
        public val messageElements: List<MsgElement> = emptyList(),
    ) {
        override fun equals(other: Any?): Boolean =
            other is MsgElement &&
                messageIndex == other.messageIndex &&
                messageType == other.messageType &&
                content == other.content &&
                attachments == other.attachments &&
                arkData == other.arkData &&
                messageElements == other.messageElements

        override fun hashCode(): Int {
            var result = messageIndex.hashCode()
            result = 31 * result + messageType.hashCode()
            result = 31 * result + content.hashCode()
            result = 31 * result + attachments.hashCode()
            result = 31 * result + arkData.hashCode()
            result = 31 * result + messageElements.hashCode()
            return result
        }

        override fun toString(): String {
            return "MsgElement(messageIndex=$messageIndex, messageType=$messageType, content=$content, " +
                "attachments=$attachments, arkData=$arkData, messageElements=$messageElements)"
        }
    }

    /**
     * C2C 消息的场景信息。
     *
     * [ext] 中的元素是 `key=value` 形式的扩展信息。自定义菜单的开关操作会在此处携带开关设置结果。
     *
     * @property source 消息来源。`default`=默认聊天窗口
     * @property ext 扩展数据列表，key=value 格式。
     * 部分官方示例：
     * - msg_idx=消息索引, 用于引用场景
     * - ref_msg_idx=引用的消息索引
     * - auth_token=鉴权令牌
     *
     *
     * @since 5.0
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
    @Serializable
    public class MessageScene @EventModelConstructor internal constructor(
        public val source: String? = null,
        public val ext: List<String> = emptyList(),
    ) {
        companion {
            private const val MSG_IDX_KEY = "msg_idx"
            private const val REF_MSG_IDX_KEY = "ref_msg_idx"
            private const val AUTH_TOKEN_KEY = "auth_token"
        }

        /**
         * 当前消息的引用索引，从 [ext] 中寻找，如果不存在则返回 `null`。
         */
        public val messageIndex: String?
            get() = extensionValue(MSG_IDX_KEY)

        /**
         * 当前消息所引用的消息索引，从 [ext] 中寻找，如果不存在则返回 `null`。
         */
        public val referencedMessageIndex: String?
            get() = extensionValue(REF_MSG_IDX_KEY)

        /**
         * 鉴权令牌，从 [ext] 中寻找，如果不存在则返回 `null`。
         */
        public val authToken: String?
            get() = extensionValue(AUTH_TOKEN_KEY)

        private fun extensionValue(key: String): String? {
            var result: String? = null
            for (entry in ext) {
                if (entry.substringBefore('=') != key) {
                    continue
                }

                // 引用索引本身可能包含等号。
                val value = entry.substringAfter('=', "")
                if (value.isBlank()) {
                    continue
                }
                if (result != null && result != value) {
                    return null
                }
                result = value
            }
            return result
        }

        override fun equals(other: Any?): Boolean =
            other is MessageScene && source == other.source && ext == other.ext

        override fun hashCode(): Int {
            var result = source.hashCode()
            result = 31 * result + ext.hashCode()
            return result
        }

        override fun toString(): String {
            return "MessageScene(source=$source, ext=$ext)"
        }
    }

    /**
     * 单聊消息的发送者。
     *
     * @property userOpenid 用于单聊寻址的用户 OpenID。
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
    @Serializable
    public class Author internal constructor(
        @SerialName("user_openid")
        public val userOpenid: String,
        /**
         * 事件附带的用户标识。
         * @since 5.0
         */
        public val id: String? = null,
        /**
         * 用户昵称。
         * @since 5.0
         */
        public val username: String? = null,
        /**
         * 用户头像 URL。
         * @since 5.0
         */
        public val avatar: String? = null,
        /**
         * 是否为机器人，缺省时为 `null`。
         * @since 5.0
         */
        public val bot: Boolean? = null,
        /**
         * 绑定第三方应用时可用的跨应用用户标识。
         * @since 5.0
         */
        @SerialName("union_openid")
        public val unionOpenid: String? = null,
    ) {
        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("userOpenid"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component1(): String = userOpenid

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(userOpenid: String = this.userOpenid): Author {
            // 资料随原身份绑定，换 OpenID 时只保留新的标识。
            if (userOpenid != this.userOpenid) return Author(userOpenid)

            return Author(userOpenid, id, username, avatar, bot, unionOpenid)
        }

        override fun equals(other: Any?): Boolean =
            other is Author &&
                userOpenid == other.userOpenid &&
                id == other.id &&
                username == other.username &&
                avatar == other.avatar &&
                bot == other.bot &&
                unionOpenid == other.unionOpenid

        override fun hashCode(): Int {
            var result = userOpenid.hashCode()
            result = 31 * result + id.hashCode()
            result = 31 * result + username.hashCode()
            result = 31 * result + avatar.hashCode()
            result = 31 * result + bot.hashCode()
            result = 31 * result + unionOpenid.hashCode()
            return result
        }

        override fun toString(): String =
            "Author(userOpenid=$userOpenid, id=$id, username=$username, avatar=$avatar, bot=$bot, " +
                "unionOpenid=$unionOpenid)"
    }
}

/**
 * 群聊消息内容体
 *
 * @since 4.3.0
 */
@Serializable
public sealed interface GroupMessageData {

    /**
     * 平台方消息 ID，可以用于被动消息发送
     */
    public val id: String

    /**
     * 发送者
     */
    public val author: GroupMessageAuthor

    /**
     * 消息内容
     */
    public val content: String

    /**
     * 消息生产时间（RFC3339）
     */
    public val timestamp: String

    /**
     * 群聊的 openid
     */
    public val groupOpenid: String

    /**
     * 富媒体文件附件，文件类型："图片，语音，视频，文件"
     * `{"content_type": "", "filename": "", "height": "", "width": "", "size": "", "url": ""}`
     */
    public val attachments: List<Message.Attachment>

}

/**
 * 群聊消息体内的发信人信息。
 * @since 4.3.0
 */
@Serializable
public sealed interface GroupMessageAuthor {
    /**
     * 用户在本群的 member_openid
     */
    public val memberOpenid: String

    /**
     * 消息发送者在群内的身份，枚举值：owner、admin、member
     */
    public val memberRole: GroupMessageAuthorRole

    /**
     * 是否是机器人
     */
    public val bot: Boolean

    /**
     * 用户唯一标识（OpenID 格式）
     * @since 5.0
     */
    public val id: String

    /**
     * 用户昵称
     * @since 5.0
     */
    public val username: String

    /**
     * 跨应用统一用户 OpenID（可能为空）
     * @since 5.0
     */
    public val unionOpenid: String?

    /**
     * 跨应用统一用户账号（可能为空）
     * @since 5.0
     */
    public val unionUserAccount: String?
}

/**
 * 群聊消息体内的发信人身份。
 * @since 4.3.0
 */
@Serializable
public enum class GroupMessageAuthorRole {
    @SerialName("owner")
    OWNER,

    @SerialName("admin")
    ADMIN,

    @SerialName("member")
    MEMBER
}

/**
 * [群聊@机器人](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/message/send-receive/event.html#群聊-机器人)
 *
 * 触发场景	用户在群聊@机器人发送消息
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.GROUP_AT_MESSAGE_CREATE_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.GROUP_AT_MESSAGE_CREATE_TYPE)
public data class GroupAtMessageCreate(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: Data,
) : Signal.Dispatch() {
    /**
     * The data of [GroupAtMessageCreate.data]
     */
    @Serializable
    public class Data @EventModelConstructor constructor(
        override val id: String,
        override val author: Author,
        override val content: String,
        override val timestamp: String,
        @SerialName("group_openid")
        override val groupOpenid: String,
        override val attachments: List<Message.Attachment> = emptyList(),
    ) : GroupMessageData {
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("id"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = id

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("author"), level = DeprecationLevel.ERROR)
        public operator fun component2(): Author = author

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("content"), level = DeprecationLevel.ERROR)
        public operator fun component3(): String = content

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("timestamp"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component4(): String = timestamp

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("groupOpenid"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component5(): String = groupOpenid

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("attachments"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component6(): List<Message.Attachment> = attachments

        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(
            id: String = this.id,
            author: Author = this.author,
            content: String = this.content,
            timestamp: String = this.timestamp,
            groupOpenid: String = this.groupOpenid,
            attachments: List<Message.Attachment> = this.attachments,
        ): Data = Data(id, author, content, timestamp, groupOpenid, attachments)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Data) return false

            if (id != other.id) return false
            if (author != other.author) return false
            if (content != other.content) return false
            if (timestamp != other.timestamp) return false
            if (groupOpenid != other.groupOpenid) return false
            if (attachments != other.attachments) return false

            return true
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + author.hashCode()
            result = 31 * result + content.hashCode()
            result = 31 * result + timestamp.hashCode()
            result = 31 * result + groupOpenid.hashCode()
            result = 31 * result + attachments.hashCode()
            return result
        }

        override fun toString(): String {
            return "Data(id=$id, author=$author, content=$content, timestamp=$timestamp, " +
                "groupOpenid=$groupOpenid, attachments=$attachments)"
        }
    }

    /**
     * The [Data.author], [群@机器人消息](https://bot.q.qq.com/wiki/develop/api-v2/autogen/event/group_at_message_create.html#schema-user)
     * 的作者（发信人）信息。
     *
     * @property bot 是否为机器人
     * @property memberOpenid 群成员 OpenID（群聊场景使用）
     * @property memberRole 群成员角色
     */
    @Serializable
    public class Author internal constructor(
        @SerialName("member_openid")
        override val memberOpenid: String,
        @SerialName("member_role")
        override val memberRole: GroupMessageAuthorRole = GroupMessageAuthorRole.MEMBER,
        override val bot: Boolean = false,
        /**
         * 用户唯一标识（OpenID 格式）
         * @since 5.0
         */
        override val id: String = "",
        /**
         * 用户昵称
         * @since 5.0
         */
        override val username: String = "",
        /**
         * 跨应用统一用户 OpenID（可能为空）
         * @since 5.0
         */
        @SerialName("union_openid")
        override val unionOpenid: String? = null,
        /**
         * 跨应用统一用户账号（可能为空）
         * @since 5.0
         */
        @SerialName("union_user_account")
        override val unionUserAccount: String? = null
    ) : GroupMessageAuthor {

        @EventModelConstructor
        @Deprecated(
            message = DataClassCompatibilities.DEPRECATED_CONSTRUCTOR_MESSAGE,
            level = DeprecationLevel.ERROR
        )
        public constructor(
            memberOpenid: String,
            memberRole: GroupMessageAuthorRole = GroupMessageAuthorRole.MEMBER,
            bot: Boolean = false,
        ) : this(
            memberOpenid = memberOpenid,
            memberRole = memberRole,
            bot = bot,
            id = ""
        )

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("memberOpenid"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component1(): String = memberOpenid

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("memberRole"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component2(): GroupMessageAuthorRole = memberRole

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("bot"), level = DeprecationLevel.ERROR)
        public operator fun component3(): Boolean = bot

        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(
            memberOpenid: String = this.memberOpenid,
            memberRole: GroupMessageAuthorRole = this.memberRole,
            bot: Boolean = this.bot,
        ): Author = Author(
            memberOpenid = memberOpenid,
            memberRole = memberRole,
            bot = bot,
            id = id,
            username = username,
            unionOpenid = unionOpenid,
            unionUserAccount = unionUserAccount,
        )

        override fun toString(): String {
            return "Author(id='$id', " +
                "unionOpenid=$unionOpenid, " +
                "memberOpenid='$memberOpenid', " +
                "memberRole=$memberRole, " +
                "bot=$bot, " +
                "username='$username', " +
                "unionUserAccount=$unionUserAccount" +
                ")"
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Author) return false

            if (bot != other.bot) return false
            if (memberOpenid != other.memberOpenid) return false
            if (memberRole != other.memberRole) return false
            if (id != other.id) return false
            if (username != other.username) return false
            if (unionOpenid != other.unionOpenid) return false
            if (unionUserAccount != other.unionUserAccount) return false

            return true
        }

        override fun hashCode(): Int {
            var result = bot.hashCode()
            result = 31 * result + memberOpenid.hashCode()
            result = 31 * result + memberRole.hashCode()
            result = 31 * result + id.hashCode()
            result = 31 * result + username.hashCode()
            result = 31 * result + unionOpenid.hashCode()
            result = 31 * result + unionUserAccount.hashCode()
            return result
        }

    }
}


/**
 * [群聊全量消息](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/message/send-receive/event.html#群聊全量消息)
 *
 * > 说明：当群主设定允许该机器人接收群内全部消息时，机器人可接收到群内所有成员在群内的发言消息。
 *
 * ### 事件示例
 *
 * ```JSON5
 * // Websocket
 * {
 *   "author": {
 *       "member_openid": "E4F4AEA33253A2797FB897C50B81D7ED"
 *   },
 *   "content": " 123",
 *   "group_openid": "C9F778FE6ADF9D1D1DBE395BF744A33A",
 *   "id": "ROBOT1.0_eBIyWnxpmSu6uLQ7u7fU0eGloKGYg4eEa737vRyKnMCgyZjKi7JLYkQ9B0VapbiY",
 *   "timestamp": "2023-11-06T13:37:18+08:00"
 * }
 * ```
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.GROUP_MESSAGE_CREATE_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.GROUP_MESSAGE_CREATE_TYPE)
public data class GroupMessageCreate(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: Data,
) : Signal.Dispatch() {

    /**
     * The data of [GroupMessageCreate.data]
     */
    @Serializable
    public class Data @EventModelConstructor constructor(
        override val id: String,
        override val author: Author,
        override val content: String,
        override val timestamp: String,
        @SerialName("group_openid")
        override val groupOpenid: String,
        override val attachments: List<Message.Attachment> = emptyList(),
    ) : GroupMessageData {
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("id"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = id

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("author"), level = DeprecationLevel.ERROR)
        public operator fun component2(): Author = author

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("content"), level = DeprecationLevel.ERROR)
        public operator fun component3(): String = content

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("timestamp"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component4(): String = timestamp

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("groupOpenid"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component5(): String = groupOpenid

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("attachments"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component6(): List<Message.Attachment> = attachments

        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(
            id: String = this.id,
            author: Author = this.author,
            content: String = this.content,
            timestamp: String = this.timestamp,
            groupOpenid: String = this.groupOpenid,
            attachments: List<Message.Attachment> = this.attachments,
        ): Data = Data(id, author, content, timestamp, groupOpenid, attachments)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Data) return false

            if (id != other.id) return false
            if (author != other.author) return false
            if (content != other.content) return false
            if (timestamp != other.timestamp) return false
            if (groupOpenid != other.groupOpenid) return false
            if (attachments != other.attachments) return false

            return true
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + author.hashCode()
            result = 31 * result + content.hashCode()
            result = 31 * result + timestamp.hashCode()
            result = 31 * result + groupOpenid.hashCode()
            result = 31 * result + attachments.hashCode()
            return result
        }

        override fun toString(): String {
            return "Data(id=$id, author=$author, content=$content, timestamp=$timestamp, " +
                "groupOpenid=$groupOpenid, attachments=$attachments)"
        }
    }

    /**
     * The [Data.author], [群消息（全量模式）](https://bot.q.qq.com/wiki/develop/api-v2/autogen/event/group_message_create.html#schema-user)
     * 的作者（发信人）信息。
     *
     * @property bot 是否为机器人
     * @property memberOpenid 群成员 OpenID（群聊场景使用）
     * @property memberRole 群成员角色
     */
    @Serializable
    public class Author internal constructor(
        @SerialName("member_openid")
        override val memberOpenid: String,
        @SerialName("member_role")
        override val memberRole: GroupMessageAuthorRole = GroupMessageAuthorRole.MEMBER,
        override val bot: Boolean = false,
        /**
         * 用户唯一标识（OpenID 格式）
         * @since 5.0
         */
        override val id: String = "",
        /**
         * 用户昵称
         * @since 5.0
         */
        override val username: String = "",
        /**
         * 跨应用统一用户 OpenID（可能为空）
         * @since 5.0
         */
        @SerialName("union_openid")
        override val unionOpenid: String? = null,
        /**
         * 跨应用统一用户账号（可能为空）
         * @since 5.0
         */
        @SerialName("union_user_account")
        override val unionUserAccount: String? = null
    ) : GroupMessageAuthor {

        @EventModelConstructor
        @Deprecated(
            message = DataClassCompatibilities.DEPRECATED_CONSTRUCTOR_MESSAGE,
            level = DeprecationLevel.ERROR
        )
        public constructor(
            memberOpenid: String,
            memberRole: GroupMessageAuthorRole = GroupMessageAuthorRole.MEMBER,
            bot: Boolean = false,
        ) : this(
            memberOpenid = memberOpenid,
            memberRole = memberRole,
            bot = bot,
            id = ""
        )

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("memberOpenid"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component1(): String = memberOpenid

        @Deprecated(
            DataClassCompatibilities.DEPRECATED_MESSAGE,
            ReplaceWith("memberRole"),
            level = DeprecationLevel.ERROR
        )
        public operator fun component2(): GroupMessageAuthorRole = memberRole

        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("bot"), level = DeprecationLevel.ERROR)
        public operator fun component3(): Boolean = bot

        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(
            memberOpenid: String = this.memberOpenid,
            memberRole: GroupMessageAuthorRole = this.memberRole,
            bot: Boolean = this.bot,
        ): Author = Author(
            memberOpenid = memberOpenid,
            memberRole = memberRole,
            bot = bot,
            id = id,
            username = username,
            unionOpenid = unionOpenid,
            unionUserAccount = unionUserAccount,
        )

        override fun toString(): String {
            return "Author(" +
                "id='$id', " +
                "unionOpenid=$unionOpenid, " +
                "memberOpenid='$memberOpenid', " +
                "username='$username', " +
                "memberRole=$memberRole, " +
                "bot=$bot, " +
                "unionUserAccount=$unionUserAccount)"
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Author) return false

            if (bot != other.bot) return false
            if (memberOpenid != other.memberOpenid) return false
            if (memberRole != other.memberRole) return false
            if (id != other.id) return false
            if (username != other.username) return false
            if (unionOpenid != other.unionOpenid) return false
            if (unionUserAccount != other.unionUserAccount) return false

            return true
        }

        override fun hashCode(): Int {
            var result = bot.hashCode()
            result = 31 * result + memberOpenid.hashCode()
            result = 31 * result + memberRole.hashCode()
            result = 31 * result + id.hashCode()
            result = 31 * result + username.hashCode()
            result = 31 * result + unionOpenid.hashCode()
            result = 31 * result + unionUserAccount.hashCode()
            return result
        }

    }
}
