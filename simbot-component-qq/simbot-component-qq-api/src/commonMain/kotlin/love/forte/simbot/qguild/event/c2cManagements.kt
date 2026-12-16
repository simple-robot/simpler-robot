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

package love.forte.simbot.qguild.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.qguild.common.DataClassCompatibilities
import love.forte.simbot.qguild.common.EventModelConstructor


/**
 * [C2CManagementDispatch] 的事件数据
 * @property timestamp 添加时间戳
 * @property openid 用户openid
 */
@Serializable
public class C2CManagementData @EventModelConstructor constructor(
    public val timestamp: String,
    public val openid: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is C2CManagementData) return false

        if (timestamp != other.timestamp) return false
        if (openid != other.openid) return false

        return true
    }

    override fun hashCode(): Int {
        var result = timestamp.hashCode()
        result = 31 * result + openid.hashCode()
        return result
    }

    override fun toString(): String {
        return "C2CManagementData(timestamp='$timestamp', openid='$openid')"
    }

    //region data-class 兼容
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("timestamp"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = timestamp

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("openid"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = openid

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        timestamp: String = this.timestamp,
        openid: String = this.openid,
    ): C2CManagementData = C2CManagementData(timestamp, openid)
    //endregion
}

/**
 * 用户模块-用户管理相关事件。
 * [data] 类型为 [C2CManagementData]
 */
public sealed class C2CManagementDispatch : Signal.Dispatch() {
    abstract override val data: C2CManagementData
}

/**
 * [用户添加机器人](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/user/manage/event.html#用户添加机器人)
 *
 * 触发场景	用户添加机器人'好友'到消息列表
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.FRIEND_ADD_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.FRIEND_ADD_TYPE)
public data class FriendAdd @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: C2CManagementData
) : C2CManagementDispatch()

/**
 * [用户删除机器人](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/user/manage/event.html#用户删除机器人)
 *
 * 触发场景	用户删除机器人'好友'
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.FRIEND_DEL_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.FRIEND_DEL_TYPE)
public data class FriendDel @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: C2CManagementData
) : C2CManagementDispatch()

/**
 * [拒绝机器人主动消息](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/user/manage/event.html#拒绝机器人主动消息)
 *
 * 触发场景	用户在机器人资料卡手动关闭"主动消息"推送
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.C2C_MSG_REJECT_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.C2C_MSG_REJECT_TYPE)
public data class C2CMsgReject @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: C2CManagementData
) : C2CManagementDispatch()

/**
 * [允许机器人主动消息](https://bot.q.qq.com/wiki/develop/api-v2/server-inter/user/manage/event.html#允许机器人主动消息)
 *
 * 触发场景	用户在机器人资料卡手动开启"主动消息"推送开关
 */
@Serializable
@SerialName(EventIntents.GroupAndC2CEvent.C2C_MSG_RECEIVE_TYPE)
@DispatchTypeName(EventIntents.GroupAndC2CEvent.C2C_MSG_RECEIVE_TYPE)
public data class C2CMsgReceive @EventModelConstructor constructor(
    override val id: String? = null,
    override val s: Long = DEFAULT_SEQ,
    @SerialName("d")
    override val data: C2CManagementData
) : C2CManagementDispatch()
