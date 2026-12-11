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

import kotlinx.serialization.json.Json
import love.forte.simbot.qguild.api.message.user.UserMessageSendApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserMessageSendApiTests {
    @Test
    @Suppress("DEPRECATION")
    fun resultPreservesOptionalReferenceIndex() {
        val response = UserMessageSendApi.createText("user-openid", "text").resultDeserializationStrategy
        val result = Json.decodeFromString(
            response,
            """{"id":"message-id","timestamp":"2026-12-11T12:00:00+08:00","ext_info":{"ref_idx":"index=="}}"""
        )
        val oldResult = Json.decodeFromString(
            response,
            """{"id":"message-id","timestamp":"2026-12-11T12:00:00+08:00"}"""
        )

        assertEquals("index==", result.extInfo?.refIdx)
        assertEquals("index==", result.copy().extInfo?.refIdx)
        val copy = result.copy(id = "another-message")
        assertEquals("another-message", copy.id)
        assertEquals("index==", copy.extInfo?.refIdx)
        assertNull(oldResult.extInfo)
    }
}
