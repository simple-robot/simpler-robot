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

package love.forte.simbot.component.qgguild.test

import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.qguild.friend.QGFriend
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.component.qguild.internal.event.QGC2CMessageCreateEventImpl
import love.forte.simbot.component.qguild.internal.friend.idFriend
import love.forte.simbot.component.qguild.message.QGStreamMessage
import love.forte.simbot.qguild.QQGuildApiException
import kotlin.test.*

/**
 * 验证单聊好友使用事件快照及按需查询资料的行为。
 */
class QGFriendProfileTests : AbstractInteractionTests() {
    @Test
    fun eventProfilesStayLocalAndKeepUserOpenId() = runTest {
        val app = app { error("Reading event profiles must not send a request") }
        val bot = app.bot() as QGBotImpl
        try {
            val first = event(
                bot,
                """{"user_openid":"peer","id":"profile-id","username":"Alice",
                    "avatar":"https://example.invalid/alice.png","bot":false,"union_openid":"shared"}"""
            ).content()
            val second = event(
                bot,
                """{"user_openid":"peer","username":" ","avatar":""}"""
            ).content()
            val idOnly = idFriend(bot, "peer".ID)

            assertEquals("peer".ID, first.id)
            assertEquals(first.id, second.id)
            assertEquals("profile-id", first.sourceAuthor?.id)
            assertEquals(false, first.sourceAuthor?.bot)
            assertEquals("shared", first.sourceAuthor?.unionOpenid)
            assertEquals("Alice", first.name)
            assertEquals("https://example.invalid/alice.png", first.avatar)
            assertEquals("", second.name)
            assertNull(second.avatar)
            assertEquals(" ", second.sourceAuthor?.username)
            assertEquals("", idOnly.name)
            assertNull(idOnly.avatar)
            assertNull(idOnly.sourceAuthor)
            assertNull(first.userInfo)
            assertNull(second.userInfo)
            assertNull(idOnly.userInfo)
        } finally {
            bot.cancel()
            app.cancel()
        }
    }

    @Test
    fun userInfoUsesRequestedIdAndPropagatesPlatformErrors() = runTest {
        val paths = mutableListOf<String>()
        val app = app { request ->
            assertEquals(HttpMethod.Get, request.method)
            paths += request.url.encodedPath
            when (request.url.encodedPath) {
                "/v2/users/peer/info" ->
                    respondOk("""{"username":"new name","avatar":"http://example.invalid/avatar","allow_proactive_msg":true}""")

                "/v2/users/stranger/info" ->
                    respond("""{"code":40184001,"message":"not a friend"}""", HttpStatusCode.Forbidden)

                else -> error("Unexpected user profile request")
            }
        }
        val bot = app.bot()
        try {
            val relation = bot.contactRelation
            val result = relation.userInfo("peer".ID)
            assertEquals("new name", result.username)
            assertEquals("http://example.invalid/avatar", result.avatar)
            assertTrue(result.allowProactiveMsg)
            assertNull(result.unionOpenid)
            val error = assertFailsWith<QQGuildApiException> { relation.userInfo("stranger".ID) }
            assertEquals(40184001, error.info?.code)
            assertEquals(listOf("/v2/users/peer/info", "/v2/users/stranger/info"), paths)
        } finally {
            bot.cancel()
            app.cancel()
        }
    }

    /**
     * 验证联系人按 OpenID 查询时使用资料快照，并区分无好友关系和其他平台错误。
     */
    @Test
    fun contactRelationLooksUpFriendsWithoutProvidingAListing() = runTest {
        val paths = mutableListOf<String>()
        val app = app { request ->
            assertEquals(HttpMethod.Get, request.method)
            paths += request.url.encodedPath
            when (request.url.encodedPath) {
                "/v2/users/peer/info" -> respondOk(
                    """
                    {
                      "username": "Alice", "avatar": "https://example.invalid/alice.png",
                      "allow_proactive_msg": false, "union_openid": "shared"
                    }
                    """.trimIndent()
                )

                "/v2/users/stranger/info" ->
                    respond("""{"code":40184001,"message":"not a friend"}""", HttpStatusCode.Forbidden)

                "/v2/users/other/info" ->
                    respond("""{"code":40184002,"message":"permission denied"}""", HttpStatusCode.Forbidden)

                else -> error("Unexpected user profile request")
            }
        }
        val bot = app.bot()
        try {
            val relation = bot.contactRelation
            relation.contacts.collect { error("The contact list must be empty") }
            assertEquals(-1, relation.contactCount())
            assertTrue(paths.isEmpty())

            val friend: QGFriend = assertNotNull(relation.contact("peer".ID))
            assertEquals("peer".ID, friend.id)
            assertEquals("Alice", friend.name)
            assertEquals("https://example.invalid/alice.png", friend.avatar)
            assertNull(friend.sourceAuthor)
            val userInfo = assertNotNull(friend.userInfo)
            assertEquals(false, userInfo.allowProactiveMsg)
            assertEquals("shared", userInfo.unionOpenid)
            assertFailsWith<UnsupportedOperationException> {
                friend.send(QGStreamMessage.textChunks(listOf("reply")))
            }

            assertNull(relation.contact("stranger".ID))
            val error = assertFailsWith<QQGuildApiException> { relation.contact("other".ID) }
            assertEquals(40184002, error.info?.code)
            assertEquals(listOf("/v2/users/peer/info", "/v2/users/stranger/info", "/v2/users/other/info"), paths)
        } finally {
            bot.cancel()
            app.cancel()
        }
    }

    private fun event(bot: QGBotImpl, author: String): QGC2CMessageCreateEventImpl {
        val raw = """
            {"op":0,"d":{
                "id":"message-id","author":$author,"content":"hi","timestamp":"2026-12-11T12:00:00+08:00"
            }}
        """.trimIndent()
        return QGC2CMessageCreateEventImpl(bot, raw, Json.decodeFromString(raw), null)
    }
}
