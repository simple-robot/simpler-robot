/*
 *     Copyright (c) 2026. ForteScarlet.
 *
 *     Project    https://github.com/simple-robot/simpler-robot
 *     Email      ForteScarlet@163.com
 *
 *     This file is part of the Simple Robot Library.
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

package love.forte.simbot.common.collection

import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalSimbotCollectionApi::class)
internal class PriorityConcurrentQueueConcurrencyTests {
    @Test
    fun concurrentRemovalOfLastElementPreservesNewElement() {
        val queue = createPriorityConcurrentQueue<String>()
        val barrier = CyclicBarrier(2)
        val rounds = 20_000
        val writer = thread(isDaemon = true) {
            repeat(rounds) {
                barrier.await(10, TimeUnit.SECONDS)
                queue.add(1, "new")
                barrier.await(10, TimeUnit.SECONDS)
            }
        }

        repeat(rounds) { round ->
            queue.add(1, "old")
            barrier.await(10, TimeUnit.SECONDS)
            when (round % 4) {
                0 -> queue.remove(1, "old")
                1 -> queue.removeIf(1) { it == "old" }
                2 -> queue.remove("old")
                else -> queue.removeIf { it == "old" }
            }
            barrier.await(10, TimeUnit.SECONDS)
            assertEquals(listOf("new"), queue.toList(), "round $round")
            queue.clear()
        }
        writer.join()
    }
}
