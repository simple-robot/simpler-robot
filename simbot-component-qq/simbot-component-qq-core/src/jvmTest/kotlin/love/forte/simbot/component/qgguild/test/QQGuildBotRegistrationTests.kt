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

import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import love.forte.simbot.annotations.ExperimentalSimbotAPI
import love.forte.simbot.bot.ConflictBotException
import love.forte.simbot.common.id.StringID.Companion.ID
import love.forte.simbot.component.qguild.QQGuildComponent
import love.forte.simbot.component.qguild.bot.QQGuildBotManagerConfiguration
import love.forte.simbot.component.qguild.internal.bot.QQGuildBotManagerImpl
import love.forte.simbot.core.event.createSimpleEventDispatcherImpl
import love.forte.simbot.interception.InterceptorManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.*

/**
 * 检查在注册过程中再次注册 Bot 或关闭管理器时的行为。
 */
@OptIn(ExperimentalSimbotAPI::class)
class QQGuildBotRegistrationTests {
    private val parent = SupervisorJob()
    // 守护线程和超时可防止自旋锁回归时阻塞测试进程。
    private val executor = Executors.newFixedThreadPool(2) { Thread(it).apply { isDaemon = true } }
    private val manager = QQGuildBotManagerImpl(
        createSimpleEventDispatcherImpl {},
        InterceptorManager(),
        QQGuildBotManagerConfiguration(),
        QQGuildComponent(),
        parent,
        EmptyCoroutineContext
    )

    /**
     * 关闭本次测试注册的所有 Bot。
     */
    @AfterTest
    fun closeManager() {
        executor.shutdownNow()
        manager.cancel()
    }

    /**
     * 配置组件、管理器或底层 Bot 时，都可以通过同一个管理器注册其他 Bot。
     */
    @Test
    fun configurationCallbacksCanRegisterBots() {
        manager.configuration.botConfigure = { appId, _, _ ->
            if (appId == "outer") manager.register("manager", "secret", "token")
        }
        executor.submit {
            manager.register("outer", "secret", "token") {
                manager.register("component", "secret", "token")
                botConfig { manager.register("source", "secret", "token") }
            }
        }.get(5, TimeUnit.SECONDS)
        assertEquals(4, manager.all().count())
    }

    /**
     * 一个配置回调等待期间，其他注册仍可完成。
     */
    @Test
    fun slowConfigurationDoesNotBlockOtherRegistrations() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        try {
            val slow = executor.submit {
                manager.register("same", "secret", "token") {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            executor.submit { manager.register("same", "secret", "token") }.get(5, TimeUnit.SECONDS)
            release.countDown()
            slow.get(5, TimeUnit.SECONDS)
            assertEquals(2, manager.all("same".ID).count())
            assertFailsWith<ConflictBotException> { manager["same".ID] }
        } finally {
            release.countDown()
        }
    }

    /**
     * 组件配置中取消管理器后，应在构造底层 Bot 之前拒绝注册。
     */
    @Test
    fun cancellationStopsRegistrationBeforeConstruction() {
        assertFailsWith<IllegalStateException> {
            manager.register("cancelled", "secret", "token") {
                botConfig { fail("管理器取消后仍在构造 Bot") }
                manager.cancel()
            }
        }
    }

    /**
     * 客户端构造失败后可重新注册，Bot 完成后释放客户端和管理器子任务。
     */
    @Test
    fun failedConstructionAllowsRetryAndCleanup() {
        val failure = IllegalStateException("client configuration failed")
        assertSame(failure, assertFailsWith<IllegalStateException> {
            manager.register("failed", "secret", "token") {
                botConfig { apiClientAdditionalConfiguration { throw failure } }
            }
        })
        assertTrue(parent.children.none())
        assertTrue(manager.all().none())

        val bot = manager.register("next", "secret", "token")
        assertSame(bot, manager.all().single())
        bot.cancel()
        runBlocking { bot.join() }
        assertTrue(parent.children.none())
        assertFalse(bot.source.apiClient.isActive)
        assertTrue(manager.all().none())
    }

    /**
     * 创建失败或管理器关闭时，应清理新 Bot，保留调用方的父任务。
     */
    @Test
    fun rejectedRegistrationsPreserveCustomParent() {
        val customParent = SupervisorJob()
        try {
            assertFailsWith<IllegalStateException> {
                manager.register("failed", "secret", "token") {
                    botConfig {
                        coroutineContext = customParent
                        apiClientAdditionalConfiguration { error("client configuration failed") }
                    }
                }
            }
            assertTrue(customParent.children.none())
            assertFailsWith<IllegalStateException> {
                manager.register("cancelled", "secret", "token") {
                    botConfig {
                        coroutineContext = customParent
                        manager.cancel()
                    }
                }
            }
            assertTrue(customParent.isActive)
            assertTrue(customParent.children.none())
        } finally {
            customParent.cancel()
        }
    }
}
