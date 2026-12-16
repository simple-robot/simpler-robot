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

import love.forte.simbot.annotations.ExperimentalSimbotAPI
import love.forte.simbot.common.id.ID
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.common.time.Timestamp
import love.forte.simbot.component.qguild.QQGuildComponent
import love.forte.simbot.component.qguild.bot.QGBot
import love.forte.simbot.component.qguild.bot.config.QGBotComponentConfiguration
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.core.event.createSimpleEventDispatcherImpl
import love.forte.simbot.event.Event
import love.forte.simbot.event.FuzzyEventTypeImplementation
import love.forte.simbot.interception.InterceptorManager
import love.forte.simbot.qguild.stdlib.BotFactory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 为不需要连接网关的测试创建 Bot，并在测试结束后释放资源。
 */
@OptIn(ExperimentalSimbotAPI::class)
internal inline fun <T> withTestBot(block: (QGBot) -> T): T {
    val bot = QGBotImpl(
        BotFactory.create("123", "test-app", "test-token"),
        QQGuildComponent(),
        createSimpleEventDispatcherImpl {},
        QGBotComponentConfiguration(),
        InterceptorManager()
    )
    try {
        return block(bot)
    } finally {
        bot.cancel()
    }
}

class QGBotTests {
    @Test
    fun identifiesOwnBotId() = withTestBot { bot ->
        assertTrue(bot.isMe("123".ID))
        assertFalse(bot.isMe("456".ID))
    }

    @OptIn(FuzzyEventTypeImplementation::class)
    @Test
    fun unrelatedEventDoesNotMentionBot() = withTestBot { bot ->
        val event = object : Event {
            override val id: ID = "event-1".ID
            override val time: Timestamp = Timestamp.now()
        }
        assertFalse(bot.isMention(event))
    }
}
