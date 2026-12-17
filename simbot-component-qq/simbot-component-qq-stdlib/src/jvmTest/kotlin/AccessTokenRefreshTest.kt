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

import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.*
import love.forte.simbot.qguild.QQGuildApiException
import love.forte.simbot.qguild.stdlib.Bot
import love.forte.simbot.qguild.stdlib.BotFactory
import love.forte.simbot.qguild.stdlib.ConfigurableBotConfiguration
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 验证令牌刷新在请求失败和重复启动时的行为。
 */
class AccessTokenRefreshTest {
    private val headers = headersOf(HttpHeaders.ContentType, "application/json")

    private fun bot(engine: MockEngine) = BotFactory.create(
        Bot.Ticket("123", "", "secret"),
        ConfigurableBotConfiguration().apply {
            disableWs = true
            apiClientEngine = engine
        }
    )

    /**
     * 并发启动只发起一次初始化，刷新超时后即使令牌已过期也能恢复。
     */
    @Test
    fun retriesAfterExpiry() = runBlocking {
        val requests = AtomicInteger()
        val retry = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val bot = bot(MockEngine {
            when (requests.incrementAndGet()) {
                1 -> respond("""{"access_token":"a","expires_in":1}""", headers = headers)
                2 -> throw SocketTimeoutException()
                else -> {
                    retry.complete(Unit)
                    release.await()
                    respond("""{"access_token":"b","expires_in":7200}""", headers = headers)
                }
            }
        })
        try {
            withTimeout(10.seconds) {
                List(8) { launch { bot.start() } }.joinAll()
                assertEquals("a", bot.accessToken)
                retry.await()
                while (bot.accessToken.isNotEmpty()) delay(10.milliseconds)
                release.complete(Unit)
                while (bot.accessToken != "b") delay(10.milliseconds)
                assertEquals(3, requests.get())
            }
        } finally {
            bot.cancel()
            bot.apiClient.close()
        }
    }

    /**
     * 取消 Bot 时应结束正在等待结果的刷新任务。
     */
    @Test
    fun cancellationStopsRefresh() = runBlocking {
        val requests = AtomicInteger()
        val refreshing = CompletableDeferred<Unit>()
        val bot = bot(MockEngine {
            if (requests.incrementAndGet() == 1) {
                respond("""{"access_token":"a","expires_in":1}""", headers = headers)
            } else {
                refreshing.complete(Unit)
                awaitCancellation()
            }
        })
        try {
            withTimeout(10.seconds) {
                bot.start()
                refreshing.await()
                bot.cancel()
                bot.join()
                assertEquals(2, requests.get())
            }
        } finally {
            bot.cancel()
            bot.apiClient.close()
        }
    }

    /**
     * 初次鉴权失败会传递给调用方，后台鉴权失败后允许重新启动。
     */
    @Test
    fun restartsAfterRejection() = runBlocking {
        val requests = AtomicInteger()
        val rejected = CompletableDeferred<Unit>()
        val bot = bot(MockEngine {
            when (requests.incrementAndGet()) {
                2 -> respond("""{"access_token":"a","expires_in":1}""", headers = headers)
                4 -> respond("""{"access_token":"b","expires_in":7200}""", headers = headers)
                else -> {
                    if (requests.get() == 3) rejected.complete(Unit)
                    respond("""{"code":401,"message":"unauthorized"}""", HttpStatusCode.Unauthorized, headers)
                }
            }
        })
        try {
            withTimeout(10.seconds) {
                assertFailsWith<QQGuildApiException> { bot.start() }
                bot.start()
                rejected.await()
                while (bot.accessToken.isNotEmpty()) delay(10.milliseconds)
                bot.start()
                assertEquals("b", bot.accessToken)
                assertEquals(4, requests.get())
            }
        } finally {
            bot.cancel()
            bot.apiClient.close()
        }
    }
}
