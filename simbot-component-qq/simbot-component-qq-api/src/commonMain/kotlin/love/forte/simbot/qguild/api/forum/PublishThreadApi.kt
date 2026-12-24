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

package love.forte.simbot.qguild.api.forum

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.qguild.api.PutQQGuildApi
import love.forte.simbot.qguild.api.SimplePutApiDescription
import love.forte.simbot.qguild.common.ApiModel
import love.forte.simbot.qguild.common.ApiModelConstructor
import love.forte.simbot.qguild.common.DataClassCompatibilities
import kotlin.jvm.JvmStatic

/**
 * [发表帖子](https://bot.q.qq.com/wiki/develop/api/openapi/forum/put_thread.html)
 *
 *
 * @author ForteScarlet
 */
public class PublishThreadApi private constructor(
    channelId: String,
    @Suppress("ConstructorParameterNaming")
    private val _body: Body
) : PutQQGuildApi<ThreadPublishResult>() {
    public companion object Factory : SimplePutApiDescription("/channels/{channel_id}/threads") {

        /**
         * 构造 [PublishThreadApi]
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         * @param format 帖子文本格式
         */
        @JvmStatic
        public fun create(channelId: String, title: String, content: String, format: Int): PublishThreadApi =
            PublishThreadApi(channelId, Body(title, content, format))

        /**
         * 构造 [PublishThreadApi]
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         * @param format 帖子文本格式。see [ThreadPublishFormat]
         */
        @JvmStatic
        public fun create(
            channelId: String,
            title: String,
            content: String,
            format: ThreadPublishFormat
        ): PublishThreadApi =
            create(channelId, title, content, format.value)

        /**
         * 构造 [PublishThreadApi]，并使用 [ThreadPublishFormat.TEXT] 文本格式。
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         *
         * @see create
         */
        @JvmStatic
        public fun createText(channelId: String, title: String, content: String): PublishThreadApi =
            create(channelId, title, content, ThreadPublishFormat.TEXT)

        /**
         * 构造 [PublishThreadApi]，并使用 [ThreadPublishFormat.HTML] 文本格式。
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         *
         * @see create
         */
        @JvmStatic
        public fun createHtml(channelId: String, title: String, content: String): PublishThreadApi =
            create(channelId, title, content, ThreadPublishFormat.HTML)

        /**
         * 构造 [PublishThreadApi]，并使用 [ThreadPublishFormat.MARKDOWN] 文本格式。
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         *
         * @see create
         */
        @JvmStatic
        public fun createMarkdown(channelId: String, title: String, content: String): PublishThreadApi =
            create(channelId, title, content, ThreadPublishFormat.MARKDOWN)

        /**
         * 构造 [PublishThreadApi]，并使用 [ThreadPublishFormat.JSON] 文本格式。
         *
         * @param channelId 频道ID
         * @param title 帖子标题
         * @param content 帖子内容
         *
         * @see create
         */
        @JvmStatic
        public fun createJSON(channelId: String, title: String, content: String): PublishThreadApi =
            create(channelId, title, content, ThreadPublishFormat.JSON)

    }

    override val path: Array<String> = arrayOf("channels", channelId, "threads")

    override val resultDeserializationStrategy: DeserializationStrategy<ThreadPublishResult>
        get() = ThreadPublishResult.serializer()

    override fun createBody(): Any = _body

    @Serializable
    private data class Body(val title: String, val content: String, val format: Int)


}


/**
 * 帖子文本格式
 *
 * 参考 [文档](https://bot.q.qq.com/wiki/develop/api/openapi/forum/put_thread.html)
 *
 */
public enum class ThreadPublishFormat(public val value: Int) {
    /**
     * 普通文本
     */
    TEXT(1),

    /**
     * HTML
     */
    HTML(2),

    /**
     * Markdown
     */
    MARKDOWN(3),

    /**
     * JSON（content参数可参照RichText结构）
     */
    JSON(4),
}


/**
 * [PublishThreadApi] 响应体。
 *
 * @property taskId 帖子任务ID
 * @property createTime 发帖时间戳，单位：秒
 *
 */
@ApiModel
@Serializable
public class ThreadPublishResult @ApiModelConstructor public constructor(
    @SerialName("task_id") public val taskId: String,
    @SerialName("create_time") public val createTime: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ThreadPublishResult) return false
        if (taskId != other.taskId) return false
        if (createTime != other.createTime) return false
        return true
    }

    override fun hashCode(): Int {
        var result = taskId.hashCode()
        result = 31 * result + createTime.hashCode()
        return result
    }

    override fun toString(): String =
        "ThreadPublishResult(taskId=$taskId, createTime=$createTime)"

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("taskId"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = taskId

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("createTime"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = createTime

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        taskId: String = this.taskId,
        createTime: String = this.createTime,
    ): ThreadPublishResult = ThreadPublishResult(taskId, createTime)
}
