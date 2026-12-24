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

package love.forte.simbot.qguild.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.qguild.common.DataClassCompatibilities
import love.forte.simbot.qguild.common.EventModelConstructor
import love.forte.simbot.qguild.model.forum.ForumSourceInfo

/**
 * [开放论坛事件(OpenForumEvent)](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/channel/content/forum/open_forum.html)
 * 相关的事件父类。
 *
 * ## 发送时机
 * 用户在话题子频道内发帖、评论、回复评论时产生该事件
 *
 *
 * ## 主题事件
 *
 * - OPEN_FORUM_THREAD_CREATE
 * - OPEN_FORUM_THREAD_UPDATE
 * - OPEN_FORUM_THREAD_DELETE
 *
 * 参考 [OpenForumThreadDispatch]
 *
 * ## 帖子（评论）事件
 * - OPEN_FORUM_POST_CREATE
 * - OPEN_FORUM_POST_DELETE
 *
 * 参考 [OpenForumPostDispatch]
 *
 * ## 回复事件
 * - OPEN_FORUM_REPLY_CREATE
 * - OPEN_FORUM_REPLY_DELETE
 *
 * 参考 [OpenForumReplyDispatch]
 *
 * @see EventIntents.OpenForumsEvent
 *
 * @see OpenForumThreadDispatch
 * @see OpenForumPostDispatch
 * @see OpenForumReplyDispatch
 *
 */
public sealed class OpenForumDispatch : Signal.Dispatch() {
    /**
     * 事件内容。
     */
    abstract override val data: OpenForumEventData
}

/**
 * 开放论坛事件中三种类型事件内信息的统一抽象。
 *
 * 截至最后一次落笔（2023/5/15），在文档中三种事件所表现的结构与字段是完全一样的：
 *
 * ```json
 * {
 *   "guild_id": "47129941624960822",
 *   "channel_id": "1661124",
 *   "author_id": "144115218182563108"
 * }
 * ```
 *
 * 但是既然他们文档中分了三段来说明，为了防止未来可能出现的突然变更（比如某一个类型中增加了新的属性），
 * 三个类型将会分别定义。
 *
 * @see OpenForumThreadData
 * @see OpenForumPostData
 * @see OpenForumReplyData
 *
 */
public sealed class OpenForumEventData : ForumSourceInfo {
    /**
     * 频道ID
     */
    public abstract override val guildId: String

    /**
     * 子频道ID
     */
    public abstract override val channelId: String

    /**
     * 发布人ID
     */
    public abstract override val authorId: String
}

/**
 * 开放论坛事件的 **_主题事件_**。
 */
public sealed class OpenForumThreadDispatch : OpenForumDispatch() {
    /**
     * 事件内容。
     */
    abstract override val data: OpenForumThreadData
}

/**
 * 主题事件：创建主题
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_CREATE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_CREATE_TYPE)
public data class OpenForumThreadCreate @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumThreadData
) : OpenForumThreadDispatch()


/**
 * 主题事件：更新主题
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_UPDATE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_UPDATE_TYPE)
public data class OpenForumThreadUpdate @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumThreadData
) : OpenForumThreadDispatch()


/**
 * 主题事件：删除主题
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_DELETE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_THREAD_DELETE_TYPE)
public data class OpenForumThreadDelete @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumThreadData
) : OpenForumThreadDispatch()


/**
 * 开放论坛事件中 **_主题事件_** 的内容。
 *
 * @see OpenForumEventData
 */
@Serializable
public class OpenForumThreadData @EventModelConstructor constructor(
    @SerialName("guild_id") override val guildId: String,
    @SerialName("channel_id") override val channelId: String,
    @SerialName("author_id") override val authorId: String,
) : OpenForumEventData() {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OpenForumThreadData) return false

        if (guildId != other.guildId) return false
        if (channelId != other.channelId) return false
        if (authorId != other.authorId) return false

        return true
    }

    override fun hashCode(): Int {
        var result = guildId.hashCode()
        result = 31 * result + channelId.hashCode()
        result = 31 * result + authorId.hashCode()
        return result
    }

    override fun toString(): String {
        return "OpenForumThreadData(guildId='$guildId', channelId='$channelId', authorId='$authorId')"
    }

    //region data-class 兼容
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("guildId"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = guildId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("channelId"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = channelId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("authorId"), level = DeprecationLevel.ERROR)
    public operator fun component3(): String = authorId

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        guildId: String = this.guildId,
        channelId: String = this.channelId,
        authorId: String = this.authorId,
    ): OpenForumThreadData = OpenForumThreadData(
        guildId = guildId,
        channelId = channelId,
        authorId = authorId,
    )
    //endregion
}


/**
 * 开放论坛事件的 **_帖子（评论）事件_**。
 */
public sealed class OpenForumPostDispatch : OpenForumDispatch() {
    /**
     * 事件内容。
     */
    abstract override val data: OpenForumPostData
}

/**
 * 帖子事件：创建帖子（评论）
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_POST_CREATE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_POST_CREATE_TYPE)
public data class OpenForumPostCreate @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumPostData
) : OpenForumPostDispatch()


/**
 * 帖子事件：删除帖子（评论）
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_POST_DELETE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_POST_DELETE_TYPE)
public data class OpenForumPostDelete @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumPostData
) : OpenForumPostDispatch()


/**
 *
 * 开放论坛事件中 **_帖子（评论）事件_** 的内容。
 *
 * @see OpenForumEventData
 *
 */
@Serializable
public class OpenForumPostData @EventModelConstructor constructor(
    @SerialName("guild_id") override val guildId: String,
    @SerialName("channel_id") override val channelId: String,
    @SerialName("author_id") override val authorId: String,
) : OpenForumEventData() {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OpenForumPostData) return false

        if (guildId != other.guildId) return false
        if (channelId != other.channelId) return false
        if (authorId != other.authorId) return false

        return true
    }

    override fun hashCode(): Int {
        var result = guildId.hashCode()
        result = 31 * result + channelId.hashCode()
        result = 31 * result + authorId.hashCode()
        return result
    }

    override fun toString(): String {
        return "OpenForumPostData(guildId='$guildId', channelId='$channelId', authorId='$authorId')"
    }

    //region data-class 兼容
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("guildId"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = guildId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("channelId"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = channelId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("authorId"), level = DeprecationLevel.ERROR)
    public operator fun component3(): String = authorId

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        guildId: String = this.guildId,
        channelId: String = this.channelId,
        authorId: String = this.authorId,
    ): OpenForumPostData = OpenForumPostData(
        guildId = guildId,
        channelId = channelId,
        authorId = authorId,
    )
    //endregion
}

/**
 * 开放论坛事件的 **_回复事件_**。
 */
public sealed class OpenForumReplyDispatch : OpenForumDispatch() {
    /**
     * 事件内容。
     */
    abstract override val data: OpenForumReplyData
}

/**
 * 回复事件：创建回复
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_REPLY_CREATE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_REPLY_CREATE_TYPE)
public data class OpenForumReplyCreate @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumReplyData
) : OpenForumReplyDispatch()


/**
 * 回复事件：删除回复
 *
 * @see OpenForumDispatch
 */
@Serializable
@SerialName(EventIntents.OpenForumsEvent.OPEN_FORUM_REPLY_DELETE_TYPE)
@DispatchTypeName(EventIntents.OpenForumsEvent.OPEN_FORUM_REPLY_DELETE_TYPE)
public data class OpenForumReplyDelete @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d") override val data: OpenForumReplyData
) : OpenForumReplyDispatch()


/**
 *
 * 开放论坛事件中 **_回复事件_** 的内容。
 *
 * @see OpenForumEventData
 *
 */
@Serializable
public class OpenForumReplyData @EventModelConstructor constructor(
    @SerialName("guild_id") override val guildId: String,
    @SerialName("channel_id") override val channelId: String,
    @SerialName("author_id") override val authorId: String,
) : OpenForumEventData() {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OpenForumReplyData) return false

        if (guildId != other.guildId) return false
        if (channelId != other.channelId) return false
        if (authorId != other.authorId) return false

        return true
    }

    override fun hashCode(): Int {
        var result = guildId.hashCode()
        result = 31 * result + channelId.hashCode()
        result = 31 * result + authorId.hashCode()
        return result
    }

    override fun toString(): String {
        return "OpenForumReplyData(guildId='$guildId', channelId='$channelId', authorId='$authorId')"
    }

    //region data-class 兼容
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("guildId"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = guildId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("channelId"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = channelId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("authorId"), level = DeprecationLevel.ERROR)
    public operator fun component3(): String = authorId

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        guildId: String = this.guildId,
        channelId: String = this.channelId,
        authorId: String = this.authorId,
    ): OpenForumReplyData = OpenForumReplyData(
        guildId = guildId,
        channelId = channelId,
        authorId = authorId,
    )
    //endregion
}
