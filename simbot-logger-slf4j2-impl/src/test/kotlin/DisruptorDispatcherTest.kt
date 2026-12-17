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

import love.forte.simbot.logger.LogLevel
import love.forte.simbot.logger.slf4j2.LogInfo
import love.forte.simbot.logger.slf4j2.SimbotLogger
import love.forte.simbot.logger.slf4j2.SimbotLoggerProcessor
import love.forte.simbot.logger.slf4j2.createSimbotLoggerConfiguration
import love.forte.simbot.logger.slf4j2.dispatcher.DisruptorDispatcher
import org.slf4j.Marker
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

internal class DisruptorDispatcherTest {
    @Test
    fun closeDrainsConcurrentLogsExactlyOnce() {
        val workers = 8
        val perWorker = 4096
        val received = IntArray(workers * perWorker)
        val processor = object : SimbotLoggerProcessor {
            override fun isLevelEnabled(name: String?, level: LogLevel, marker: Marker?) = true

            override fun doHandle(info: LogInfo) {
                received[info.msg.toInt()]++
            }
        }
        val processors = listOf(processor)
        val configuration = createSimbotLoggerConfiguration(loadJvmArgs = false)
        val pool = Executors.newFixedThreadPool(workers)
        try {
            DisruptorDispatcher(processors, configuration).use { dispatcher ->
                val logger = SimbotLogger("concurrent", processors, dispatcher::onLog)
                val start = CyclicBarrier(workers)
                val tasks = List(workers) { worker ->
                    pool.submit {
                        start.await()
                        repeat(perWorker) { logger.info((worker * perWorker + it).toString()) }
                    }
                }
                tasks.forEach { it.get(10, TimeUnit.SECONDS) }
            }
        } finally {
            pool.shutdownNow()
        }
        received.forEachIndexed { id, count -> assertEquals(1, count, "Log $id") }
    }
}
