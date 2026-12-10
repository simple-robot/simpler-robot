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
import io.ktor.client.request.*
import kotlinx.coroutines.CoroutineDispatcher
import love.forte.simbot.application.interceptors
import love.forte.simbot.component.qguild.bot.QGBot
import love.forte.simbot.component.qguild.firstQQGuildBotManager
import love.forte.simbot.component.qguild.internal.bot.QGBotImpl
import love.forte.simbot.component.qguild.useQQGuild
import love.forte.simbot.core.application.SimpleApplication
import love.forte.simbot.core.application.launchSimpleApplication
import love.forte.simbot.interception.MessageSendContext
import love.forte.simbot.interception.onMessageSend
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 *
 * @author ForteScarlet
 */
abstract class AbstractInteractionTests {
    /**
     * 启动使用模拟 HTTP 引擎的 QQ 应用。
     *
     * @param appCoroutineContext 应用和事件分发共用的协程上下文。
     * @param mockClientDispatcher 模拟 HTTP 引擎使用的调度器。
     */
    internal suspend inline fun app(
        appCoroutineContext: CoroutineContext = EmptyCoroutineContext,
        mockClientDispatcher: CoroutineDispatcher? = null,
        crossinline mockClient: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ): SimpleApplication {
        return launchSimpleApplication {
            config { coroutineContext = appCoroutineContext }
            eventDispatcher { coroutineContext = appCoroutineContext }
            useQQGuild {
                botManager {
                    botConfigure { _, _, _ ->
                        apiClientEngine = MockEngine.create {
                            dispatcher = mockClientDispatcher
                            addHandler { mockClient(it) }
                        }
                        disableWs = true
                    }
                }
            }
        }
    }

    internal fun SimpleApplication.bot(): QGBot {
        return botManagers
            .firstQQGuildBotManager()
            .register("test", "test", "test") {

            }
    }

    internal suspend inline fun <T, reified E : MessageSendContext> testMessageSend(
        crossinline mockClient: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        prepare: suspend SimpleApplication.(QGBotImpl) -> T,
        crossinline listener: suspend (T, E, SimpleApplication, QGBotImpl) -> MessageSendContext,
        block: suspend SimpleApplication.(T, QGBotImpl) -> Unit,
    ) {
        val app = app(mockClient = mockClient)
        val bot = app.bot() as QGBotImpl
        try {
            val t = app.prepare(bot)
            app.interceptors {
                onMessageSend { _, context, chain ->
                    chain.proceed(listener(t, context as E, app, bot))
                }
            }
            app.block(t, bot)
        } finally {
            app.cancel()
            bot.cancel()
        }
    }
}
