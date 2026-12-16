/*
 *     Copyright (c) 2024. ForteScarlet.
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

import kotlinx.serialization.json.Json
import love.forte.simbot.bot.configuration.ProxyConfiguration
import love.forte.simbot.bot.configuration.ProxyValue
import kotlin.test.Test
import kotlin.test.assertEquals

class BotConfigurationSerTests {

    @Test
    fun decodesProxyByProtocol() {
        val http = Json.decodeFromString<ProxyConfiguration>("""{"type":"http","url":"http://localhost"}""")
        val socks = Json.decodeFromString<ProxyConfiguration>("""{"type":"socks","host":"localhost","port":1080}""")
        assertEquals(ProxyValue.Http("http://localhost"), http.value)
        assertEquals(ProxyValue.Socks("localhost", 1080), socks.value)
    }
}
