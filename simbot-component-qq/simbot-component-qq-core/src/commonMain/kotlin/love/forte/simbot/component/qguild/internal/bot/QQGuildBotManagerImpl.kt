/*
 *     Copyright (c) 2021-2026. ForteScarlet.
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

package love.forte.simbot.component.qguild.internal.bot

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import love.forte.simbot.bot.ConflictBotException
import love.forte.simbot.bot.JobBasedBotManager
import love.forte.simbot.bot.NoSuchBotException
import love.forte.simbot.common.collection.ExperimentalSimbotCollectionApi
import love.forte.simbot.common.collection.createConcurrentQueue
import love.forte.simbot.common.coroutines.linkTo
import love.forte.simbot.common.function.ConfigurerFunction
import love.forte.simbot.common.function.invokeBy
import love.forte.simbot.common.function.invokeWith
import love.forte.simbot.common.id.ID
import love.forte.simbot.component.qguild.QQGuildComponent
import love.forte.simbot.component.qguild.bot.QGBot
import love.forte.simbot.component.qguild.bot.QQGuildBotManager
import love.forte.simbot.component.qguild.bot.QQGuildBotManagerConfiguration
import love.forte.simbot.component.qguild.bot.config.QGBotComponentConfiguration
import love.forte.simbot.component.qguild.internal.event.QGBotRegisteredEventImpl
import love.forte.simbot.event.EventDispatcher
import love.forte.simbot.event.onEachError
import love.forte.simbot.interception.InterceptorContainer
import love.forte.simbot.logger.Logger
import love.forte.simbot.logger.LoggerFactory
import love.forte.simbot.logger.logger
import love.forte.simbot.qguild.stdlib.Bot
import love.forte.simbot.qguild.stdlib.BotFactory
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class)
internal class QQGuildBotManagerImpl(
    override val eventDispatcher: EventDispatcher,
    private val interceptorContainer: InterceptorContainer,
    override val configuration: QQGuildBotManagerConfiguration,
    private val component: QQGuildComponent,
    override val job: Job,
    private val coroutineContext: CoroutineContext // 不应包含 Job
) : QQGuildBotManager, JobBasedBotManager() {
    companion object {
        private val LOGGER = LoggerFactory.logger<QQGuildBotManagerImpl>()
    }

    private val logger: Logger
        get() = LOGGER

    /**
     * 允许重复的 id 的bot。
     *
     */
    private val bots = createConcurrentQueue<QGBotImpl>()

    init {
        job.invokeOnCompletion {
            bots.clear()
        }
    }

    override fun get(id: ID): QGBot {
        check(isActive) { "This manager has been completed" }

        val all = all(id).take(2).toList()
        when {
            all.size > 1 -> throw ConflictBotException("id $id with $all")
            all.isEmpty() -> throw NoSuchBotException("id=$id")
            else -> return all.first()
        }
    }

    override fun all(): Sequence<QGBot> {
        if (!isActive) return emptySequence()
        return bots.asSequence()
    }

    override fun all(id: ID): Sequence<QGBot> =
        all().filter { it.isMe(id) }

    override fun register(ticket: Bot.Ticket, block: ConfigurerFunction<QGBotComponentConfiguration>?): QGBot {
        check(isActive) { "This manager has been completed" }
        return doRegister(ticket, block)
    }

    override fun register(
        appId: String,
        secret: String,
        token: String,
        block: ConfigurerFunction<QGBotComponentConfiguration>?,
    ): QGBot = register(Bot.Ticket(appId, secret, token), block)

    private fun doRegister(
        ticket: Bot.Ticket,
        block: ConfigurerFunction<QGBotComponentConfiguration>?,
    ): QGBot {
        val configure = configuration.botConfigure
        val config = QGBotComponentConfiguration().invokeBy(block)
        check(isActive) { "This manager has been completed" }
        val sourceBot = BotFactory.create(ticket) {
            // init context
            coroutineContext = if (coroutineContext == EmptyCoroutineContext) {
                this@QQGuildBotManagerImpl.coroutineContext
            } else {
                this@QQGuildBotManagerImpl.coroutineContext + coroutineContext
            }

            configure(ticket.appId, ticket.secret, ticket.token)
            config.botConfigure?.invokeWith(this)

            // 底层 Bot 自行创建子任务，额外的中间任务会一直存活到管理器关闭。
            if (coroutineContext[Job] == null) {
                coroutineContext += job
            }
        }

        try {
            val newBot = QGBotImpl(
                source = sourceBot,
                component = component,
                eventDispatcher = eventDispatcher,
                configuration = config,
                interceptorContainer = interceptorContainer,
            )

            // 队列允许同账号多实例，用户配置和注册事件均无需独占访问。
            bots.add(newBot)
            newBot.onCompletion {
                bots.remove(newBot)
            }

            // 创建 Bot 期间管理器可能被关闭。注册失败时由下方的异常处理代码关闭新 Bot。
            check(isActive) { "This manager has been completed" }
            check(newBot.isActive) { "This bot has been completed during registration" }

            // 注册成功后才关联外部任务，避免管理器关闭时取消被拒绝的调用方任务。
            val parent = sourceBot.configuration.coroutineContext[Job]
            if (parent != null && parent !== job) {
                // 外部任务可能先于管理器结束，及时解除管理器对它的引用。
                val link = parent.linkTo(job)
                parent.invokeOnCompletion { link.dispose() }
            }

            logger.info("Registered bot appId: {}", sourceBot.ticket.appId)
            newBot.launch {
                val event = QGBotRegisteredEventImpl(newBot)
                eventDispatcher
                    .push(event)
                    .onEachError { e ->
                        logger.error("Event {} process failed: {}", event, e, e.content)
                    }
                    .collect()
            }

            return newBot
        } catch (e: Throwable) {
            sourceBot.cancel(e)
            throw e
        }
    }

}
