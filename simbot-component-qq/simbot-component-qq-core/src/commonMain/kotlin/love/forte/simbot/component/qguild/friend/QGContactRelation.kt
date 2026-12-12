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

package love.forte.simbot.component.qguild.friend

import love.forte.simbot.bot.ContactRelation
import love.forte.simbot.common.collectable.Collectable
import love.forte.simbot.common.collectable.emptyCollectable
import love.forte.simbot.common.id.ID
import love.forte.simbot.qguild.QQGuildApiException
import love.forte.simbot.qguild.model.UserInfo
import love.forte.simbot.suspendrunner.ST
import love.forte.simbot.suspendrunner.STP

/**
 * QQ 组件的联系人/好友相关操作。
 *
 * @since 5.0
 */
public interface QGContactRelation : ContactRelation {
    /**
     * QQ 暂不提供联系人列表，始终返回空集合。
     */
    override val contacts: Collectable<QGFriend>
        get() = emptyCollectable()

    /**
     * 按单聊用户 OpenID 查找联系人。可能只允许查询与 bot 有好友关系的，
     * 没有好友关系时可能会得到 `40184001` 错误码，此时会直接返回 `null`。
     *
     * @param id 单聊用户的 OpenID。
     * @throws QQGuildApiException QQ 返回其他查询错误时抛出。
     * @see QGFriend.userInfo
     */
    @ST(
        blockingBaseName = "getContact",
        blockingSuffix = "",
        asyncBaseName = "getContact",
        reserveBaseName = "getContact"
    )
    override suspend fun contact(id: ID): QGFriend?

    /**
     * 向 QQ 查询单聊用户的当前资料。
     *
     * @param userOpenid 单聊用户的 OpenID。
     * @throws QQGuildApiException QQ 拒绝查询时抛出，例如用户与机器人没有好友关系。
     * @see QGFriend.sourceAuthor
     */
    @ST
    public suspend fun userInfo(userOpenid: ID): UserInfo

    /**
     * QQ 暂不提供联系人总数，返回 `-1`。
     */
    @STP
    override suspend fun contactCount(): Int = -1
}
