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

package love.forte.simbot.qguild.api.user

import kotlinx.serialization.DeserializationStrategy
import love.forte.simbot.qguild.api.GetQQGuildApi
import love.forte.simbot.qguild.api.SimpleGetApiDescription
import love.forte.simbot.qguild.model.UserInfo
import kotlin.jvm.JvmStatic

/**
 * [查询单聊用户的基本资料](https://bot.q.qq.com/wiki/develop/api-v2/autogen/api/v2_users_user_openid_info.get.html)。
 *
 * 用户与机器人需有好友关系。
 *
 * @since 5.0
 */
public class GetUserInfoApi private constructor(userOpenid: String) : GetQQGuildApi<UserInfo>() {
    /**
     * 单聊用户资料查询的描述和构建入口。
     */
    public companion object Factory : SimpleGetApiDescription("/v2/users/{user_openid}/info") {
        /**
         * 构建指定用户的资料查询请求。
         *
         * @param userOpenid 单聊用户的 OpenID。
         */
        @JvmStatic
        public fun create(userOpenid: String): GetUserInfoApi = GetUserInfoApi(userOpenid)
    }

    override val path: Array<String> = arrayOf("v2", "users", userOpenid, "info")

    override val resultDeserializationStrategy: DeserializationStrategy<UserInfo>
        get() = UserInfo.serializer()
}
