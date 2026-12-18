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

import kotlin.test.*


/**
 * 验证普通队列的遍历、修改和快照隔离。
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class)
class ConcurrentQueueTests {
    @Test
    internal fun snapshotCursorsAreIndependentAndReadOnly() {
        val snapshot = arrayListOf("a", "b")
        val first = snapshot.snapshotIterator()
        val second = snapshot.snapshotIterator()
        assertFalse(first is MutableIterator<*>)
        assertEquals("a", first.next())
        assertEquals("b", first.next())
        assertEquals("a", second.next())
        assertFailsWith<NoSuchElementException> { first.next() }
    }

    @Test
    internal fun selfRemovalAndRegistrationDuringIteration() {
        val queue = createConcurrentQueue<String>()
        queue.add("self")
        queue.add("keep")
        val current = queue.iterator()
        assertEquals("self", current.next())
        queue.remove("self")
        queue.add("new")

        assertEquals(listOf("keep", "new"), queue.toList())
        // 旧迭代器可见或不可见新增项，但必须保留未注销的项。
        assertEquals("keep", current.next())
        if (current.hasNext()) assertEquals("new", current.next())
        assertFalse(current.hasNext())
        assertFailsWith<NoSuchElementException> { current.next() }
    }

    @Test
    internal fun duplicatesAndClearInvalidateCachedContents() {
        val queue = createConcurrentQueue<String>()
        queue.add("a")
        queue.add("b")
        queue.add("a")
        assertEquals(listOf("a", "b", "a"), queue.toList())
        queue.remove("a")
        assertEquals(listOf("b", "a"), queue.toList())
        assertEquals(2, queue.size)
        queue.removeIf { it == "b" }
        assertEquals(listOf("a"), queue.toList())
        queue.clear()
        assertTrue(queue.isEmpty())
        assertTrue(queue.toList().isEmpty())
        queue.add("c")
        assertEquals(listOf("c"), queue.toList())
    }

    @Test
    internal fun failedRemovalKeepsSizeAndIterationConsistent() {
        val queue = createConcurrentQueue<Int>()
        repeat(4) { queue.add(it) }
        assertEquals(listOf(0, 1, 2, 3), queue.toList())
        assertFailsWith<IllegalStateException> {
            queue.removeIf {
                check(it != 2)
                it == 0
            }
        }

        // 允许部分删除，异常前已保留的元素不能重复或丢失。
        val remaining = queue.toList()
        assertEquals(remaining.size, queue.size)
        assertEquals(listOf(1, 2, 3), remaining.filterNot { it == 0 })
        queue.remove(0)
        queue.add(4)
        assertEquals(listOf(1, 2, 3, 4), queue.toList())
    }

    @Test
    fun concurrentModifyTest() {
        with(createConcurrentQueue<Int>()) {
            add(1)
            add(2)
            add(3)

            val iterator = iterator()
            assertTrue(iterator.hasNext())
            val n1 = iterator.next()
            assertEquals(1, n1)
            add(4)
            add(5)
            assertTrue(iterator.hasNext())
            assertEquals(2, iterator.next())
            remove(4)
            assertEquals(3, iterator.next())
            assertEquals(listOf(1, 2, 3, 5), toList())
        }

        with(createConcurrentQueue<Int>()) {
            add(1)
            add(2)
            add(3)

            var times = 0
            for (i in this) {
                if (i == 1) {
                    add(4)
                    add(5)
                }
                if (i == 2) {
                    remove(4)
                }
                times++
            }
            assertTrue(times >= 3)
        }
    }

    @Test
    fun queueSizeTest() {
        with(createConcurrentQueue<Int>()) {
            assertEquals(0, size)
            repeat(10) {
                add(it)
            }
            assertEquals(10, size)
            repeat(10) {
                add(it)
            }
            assertEquals(20, size)
            clear()
            assertEquals(0, size)
        }
    }

}
