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

package love.forte.simbot.qguild.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.qguild.api.user.GetUserInfoApi
import love.forte.simbot.qguild.common.ApiModel
import love.forte.simbot.qguild.common.ApiModelConstructor

/**
 * [GetUserInfoApi] 返回的单聊用户基本资料。
 *
 * @property username 用户昵称。
 * @property avatar 用户头像原图的 URL。
 * @property allowProactiveMsg 用户是否接收机器人的主动消息。
 * @property unionOpenid 绑定第三方应用时用于跨应用关联的用户 OpenID。
 * @since 5.0
 */
@ApiModel
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue // TODO 待 Full Value Classes 不再触发预发布标记后改回 value class。
@Serializable
public class UserInfo @ApiModelConstructor internal constructor(
    public val username: String,
    public val avatar: String,
    @SerialName("allow_proactive_msg")
    public val allowProactiveMsg: Boolean,
    @SerialName("union_openid")
    public val unionOpenid: String? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is UserInfo &&
            username == other.username &&
            avatar == other.avatar &&
            allowProactiveMsg == other.allowProactiveMsg &&
            unionOpenid == other.unionOpenid

    override fun hashCode(): Int {
        var result = username.hashCode()
        result = 31 * result + avatar.hashCode()
        result = 31 * result + allowProactiveMsg.hashCode()
        result = 31 * result + unionOpenid.hashCode()
        return result
    }

    override fun toString(): String {
        return "UserInfo(username=$username, avatar=$avatar, " +
            "allowProactiveMsg=$allowProactiveMsg, unionOpenid=$unionOpenid)"
    }
}
