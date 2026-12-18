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

import kotlinx.coroutines.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalSimbotCollectionApi::class)
internal class PriorityConcurrentQueueSnapshotTests {
    @Test
    fun addDuringLastElementRemovalSurvivesSnapshotRetry() = runBlocking {
        val queue = createPriorityConcurrentQueue<String>()
        queue.add(1, "old")
        val matching = CompletableDeferred<Unit>()
        val added = CompletableDeferred<Unit>()
        val removal = launch(Dispatchers.Default) {
            queue.removeIf(1) { value ->
                // 在锁外判断期间让另一线程完成入队，旧快照上的删除必须重试。
                if (matching.complete(Unit)) awaitAddition(added)
                value == "old"
            }
        }
        withTimeout(5.seconds) { matching.await() }
        queue.add(0, "earlier")
        queue.add(1, "new")
        added.complete(Unit)
        removal.join()
        assertEquals(listOf("earlier", "new"), queue.toList())
    }

    private fun awaitAddition(added: CompletableDeferred<Unit>) = runBlocking {
        withTimeout(5.seconds) { added.await() }
    }

    @Test
    fun concurrentReadersSeeOrderedSnapshots() = runBlocking {
        val queue = createPriorityConcurrentQueue<Int>()
        val start = CompletableDeferred<Unit>()
        val readers = List(2) {
            launch(Dispatchers.Default) {
                start.await()
                repeat(300) {
                    val snapshot = queue.toList()
                    assertTrue((1 until snapshot.size).all { snapshot[it - 1] < snapshot[it] })
                }
            }
        }
        // 两个线程分别维护自己的优先级，先注册再移除临时项。
        val writers = List(2) { priority ->
            launch(Dispatchers.Default) {
                start.await()
                repeat(300) { index ->
                    val value = priority * 300 + index
                    queue.add(priority, value)
                    if (index % 2 == 0) queue.remove(priority, value)
                }
            }
        }
        start.complete(Unit)
        (readers + writers).joinAll()
        assertEquals((1 until 600 step 2).toList(), queue.toList())
        assertEquals(300, queue.size)
    }
}
