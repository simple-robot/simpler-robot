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

package test

import io.ktor.http.*
import love.forte.simbot.qguild.api.user.GetUserInfoApi
import love.forte.simbot.qguild.common.QQ
import kotlin.test.*

class UserInfoApiTests {
    @Test
    fun queriesUserInfoFromTheDocumentedResource() {
        val api = GetUserInfoApi.create("user-openid")
        assertEquals(HttpMethod.Get, api.method)
        assertEquals("/v2/users/user-openid/info", api.url.encodedPath)
        assertNull(api.body)
    }

    @Test
    fun readsUserInfoWithOrWithoutUnionOpenid() {
        val serializer = GetUserInfoApi.create("user-openid").resultDeserializationStrategy
        val info = QQ.DefaultJson.decodeFromString(
            serializer,
            """{"username":"昵称","avatar":"https://example.com/avatar","allow_proactive_msg":false}""",
        )
        assertEquals("昵称", info.username)
        assertEquals("https://example.com/avatar", info.avatar)
        assertFalse(info.allowProactiveMsg)
        assertNull(info.unionOpenid)

        val linked = QQ.DefaultJson.decodeFromString(
            serializer,
            """{"username":"昵称","avatar":"https://example.com/avatar","allow_proactive_msg":true,"union_openid":"linked-id"}""",
        )
        assertTrue(linked.allowProactiveMsg)
        assertEquals("linked-id", linked.unionOpenid)
    }
}
