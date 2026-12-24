/*
 *     Copyright (c) 2024. ForteScarlet.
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

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.*
import kotlin.time.Duration.Companion.milliseconds

/**
 * 验证优先级顺序与遍历期间的队列变更。
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class)
class PriorityConcurrentQueueTests {
    @Test
    internal fun removalOnlyTouchesTheRequestedPriority() {
        val queue = createPriorityConcurrentQueue<Int>()
        for (priority in 1..3) {
            repeat(4) { queue.add(priority, it) }
        }
        val before = queue.iterator()
        queue.removeIf(2) { it % 2 == 0 }
        assertEquals(listOf(0, 1, 2, 3, 1, 3, 0, 1, 2, 3), queue.toList())
        assertEquals(10, queue.size)
        assertEquals(0, before.next())
        queue.removeIf { it % 2 == 1 }
        assertEquals(listOf(0, 2, 0, 2), queue.toList())
        assertTrue(queue.isEmpty(2))
        assertEquals(4, queue.size)
    }

    @Test
    internal fun selfRemovalAndRegistrationDuringIteration() {
        val queue = createPriorityConcurrentQueue<String>()
        queue.add(2, "keep")
        queue.add(1, "self")
        val current = queue.iterator()
        assertEquals("self", current.next())
        queue.remove(1, "self")
        queue.add(3, "new")

        assertEquals(listOf("keep", "new"), queue.toList())
        // 旧迭代器可以继续遍历原有优先级，也可能看见新优先级。
        assertEquals("keep", current.next())
        if (current.hasNext()) assertEquals("new", current.next())
        assertFalse(current.hasNext())
        assertFailsWith<NoSuchElementException> { current.next() }
    }

    @Test
    internal fun bucketChangesPreserveDuplicatesAndOrder() {
        val queue = createPriorityConcurrentQueue<String>()
        queue.add(2, "a")
        queue.add(2, "b")
        queue.add(2, "a")
        queue.add(1, "a")
        assertEquals(listOf("a", "a", "b", "a"), queue.toList())
        queue.remove(2, "a")
        assertEquals(listOf("a", "b", "a"), queue.toList())
        queue.removeIf(1) { it == "a" }
        assertTrue(queue.isEmpty(1))
        assertEquals(2, queue.size)
        assertEquals(listOf("b", "a"), queue.toList())
        queue.add(1, "c")
        assertEquals(listOf("c", "b", "a"), queue.toList())
        queue.clear()
        assertTrue(queue.isEmpty())
        assertEquals(0, queue.size)
        assertTrue(queue.toList().isEmpty())
        queue.add(2, "new")
        assertEquals(listOf("new"), queue.toList())
    }

    @Test
    internal fun failedRemovalAcrossBucketsKeepsCountsConsistent() {
        val queue = createPriorityConcurrentQueue<Int>()
        queue.add(1, 0)
        queue.add(2, 1)
        queue.add(2, 2)
        assertEquals(listOf(0, 1, 2), queue.toList())
        assertFailsWith<IllegalStateException> {
            queue.removeIf {
                check(it != 2)
                it == 0
            }
        }

        // 首桶可能已删除，计数和新迭代器必须反映相同的结果。
        val remaining = queue.toList()
        assertEquals(remaining.size, queue.size)
        assertEquals(0 !in remaining, queue.isEmpty(1))
        queue.remove(0)
        queue.add(1, 3)
        assertEquals(listOf(3, 1, 2), queue.toList())
    }

    @Test
    fun removeAcrossPriorities() {
        val queue = createPriorityConcurrentQueue<String>()
        queue.remove("missing")
        queue.add(1, "same")
        queue.add(2, "same")
        queue.add(3, "keep")
        queue.remove("same")
        assertTrue(queue.isEmpty(1))
        assertFalse(queue.isEmpty(2))
        queue.removeIf { it == "same" }
        assertEquals(listOf("keep"), queue.toList())
    }


    @Test
    fun priorityConcurrentQueueIteratorTest_3_priority() {
        val queue = createPriorityConcurrentQueue<String>()

        val priorities = listOf(5, 10, 1)

        priorities.forEach { priority ->
            for (c in 'A'..'C') {
                queue.add(priority, "$priority-$c")
            }
        }

        val joinStr = queue.joinToString(", ")
        assertEquals("1-A, 1-B, 1-C, 5-A, 5-B, 5-C, 10-A, 10-B, 10-C", joinStr)

        queue.add(0, "0-A")

        val joinStr2 = queue.joinToString(", ")
        assertEquals("0-A, 1-A, 1-B, 1-C, 5-A, 5-B, 5-C, 10-A, 10-B, 10-C", joinStr2)
    }

    @Test
    fun priorityConcurrentQueueIteratorTest_remove_in_async() = runTest {
        val queue = createPriorityConcurrentQueue<String>()

        val removeJob = launch {
            while (true) {
                queue.removeIf(1) { it == "1-VALUE" }
                delay(Random.nextLong(10L, 50L).milliseconds)
            }
        }

        val addJobs = mutableListOf<Job>()

        repeat(100) {
            val addJob = launch {
                val priority = Random.nextInt(1, 3)
                queue.add(priority, "$priority-VALUE")
            }
            addJobs.add(addJob)
        }


        addJobs.joinAll()
        delay(100.milliseconds)
        removeJob.cancel()

        queue.forEach { value ->
            assertFalse { value == "1-VALUE" }
        }

    }


    @OptIn(ExperimentalSimbotCollectionApi::class)
    @Test
    fun priorityConcurrentQueueIteratorTest_iterator_next() {
        val queue = createPriorityConcurrentQueue<String>()
        val iterator = queue.iterator()
        assertFalse(iterator.hasNext())
        queue.add(1, "A")
        assertFalse(iterator.hasNext())
        val newIterator = queue.iterator()
        assertTrue(newIterator.hasNext())
        assertEquals("A", newIterator.next())
        assertFalse(newIterator.hasNext())
    }

}
