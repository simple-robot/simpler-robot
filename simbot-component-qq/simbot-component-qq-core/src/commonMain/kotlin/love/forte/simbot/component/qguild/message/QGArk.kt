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

package love.forte.simbot.component.qguild.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.id.literal
import love.forte.simbot.message.Messages
import love.forte.simbot.qguild.api.message.GroupAndC2CSendBody
import love.forte.simbot.qguild.common.DataClassCompatibilities
import love.forte.simbot.qguild.message.buildArk
import love.forte.simbot.qguild.model.Message
import kotlin.jvm.JvmStatic
import love.forte.simbot.message.Message as SimbotMessage

/**
 * [Message.Ark] 对应的 [SimbotMessage.Element].
 *
 * 需要注意在直接使用 [byArk] 构建实例的时候，属性拷贝为浅拷贝。
 */
@SerialName("qg.ark")
@Serializable
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class QGArk internal constructor(
    @SerialName("template_id")
    public val templateId: ID,
    public val kvs: List<Message.Ark.Kv> = emptyList()
) : QGMessageElement {
    /**
     * 转化为一个真正的 [Message.Ark].
     */
    public fun toRealArk(): Message.Ark =
        Message.Ark(templateId.literal, kvs.toList())

    override fun equals(other: Any?): Boolean =
        other is QGArk && templateId == other.templateId && kvs == other.kvs

    override fun hashCode(): Int = 31 * templateId.hashCode() + kvs.hashCode()

    override fun toString(): String = "QGArk(templateId=$templateId, kvs=$kvs)"

    /**
     * 兼容旧版解构，返回 [templateId]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("templateId"), DeprecationLevel.ERROR)
    public operator fun component1(): ID = templateId

    /**
     * 兼容旧版解构，返回 [kvs]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("kvs"), DeprecationLevel.ERROR)
    public operator fun component2(): List<Message.Ark.Kv> = kvs

    /**
     * 创建副本。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("QGArk(templateId, kvs)", "love.forte.simbot.component.qguild.message.QGArk"),
        level = DeprecationLevel.ERROR
    )
    internal fun copy(templateId: ID = this.templateId, kvs: List<Message.Ark.Kv> = this.kvs): QGArk =
        QGArk(templateId, kvs)

    public companion object {
        @JvmStatic
        public fun byArk(ark: Message.Ark): QGArk =
            QGArk(ark.templateId.ID, ark.kv.toList())

        @JvmStatic
        public fun create(
            templateId: ID,
            kv: List<Message.Ark.Kv> = emptyList()
        ): QGArk =
            QGArk(templateId, kv.toList())
    }
}


/**
 * 将卡片转为消息元素，浅拷贝参数列表。
 */
public fun Message.Ark.toMessage(): QGArk = QGArk.byArk(this)

public fun QGArk.toArk(): Message.Ark = buildArk(templateId.literal) {
    kvs = this@toArk.kvs.toMutableList()
}


internal object ArkParser : SendingMessageParser {
    override suspend fun invoke(
        index: Int,
        element: SimbotMessage.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.BuilderContext
    ) {
        if (element is QGArk) {
            val realArk = element.toRealArk()
            builderContext.builderOrNew { it.ark == null }.ark = buildArk(realArk.templateId) { from(realArk) }
        }
    }

    /**
     * 文本消息应当能够与其他类型相融合，因此也接受 TEXT 类型
     */
    private fun isTextOrArk(type: Int) = when (type) {
        GroupAndC2CSendBody.MSG_TYPE_ARK,
        GroupAndC2CSendBody.MSG_TYPE_TEXT -> true
        else -> false
    }

    override suspend fun invoke(
        index: Int,
        element: love.forte.simbot.message.Message.Element,
        messages: Messages?,
        builderContext: SendingMessageParser.GroupAndC2CBuilderContext
    ) {
        if (element is QGArk) {
            val builder = builderContext.builderOrNew {
                isTextOrArk(it.msgType) && it.ark == null
            }.apply {
                msgType = GroupAndC2CSendBody.MSG_TYPE_ARK
            }

            val realArk = element.toRealArk()
            builder.ark = buildArk(realArk.templateId) { from(realArk) }
        }
    }
}
