/*
 *     Copyright (c) 2024. ForteScarlet.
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

package love.forte.simbot.common.collection

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlin.concurrent.AtomicReference

/**
 * 写入和快照重建共用的一把锁。读取已发布的快照无需加锁，旧迭代器可继续遍历原有元素。
 * 每次重建都使用新列表，提交删除时可通过引用判断快照是否仍然有效。
 */
private class QueueState<T> : SynchronizedObject() {
    private val cached = AtomicReference<List<T>?>(emptyList())

    fun invalidate() {
        if (cached.value != null) cached.value = null
    }

    inline fun snapshot(copy: () -> List<T>): List<T> =
        cached.value ?: synchronized(this) {
            cached.value ?: copy().also { cached.value = it }
        }

    fun isCurrent(snapshot: List<T>): Boolean = cached.value === snapshot

    // 用户提交的 predicate 在锁外执行。期间有写入时，旧下标不能再用于当前队列。
    inline fun commit(snapshot: List<T>, apply: () -> Unit): Boolean = synchronized(this) {
        if (!isCurrent(snapshot)) {
            false
        } else {
            apply()
            invalidate()
            true
        }
    }
}

/**
 * 首次匹配后再分配标记，每轮对同一位置只判断一次。
 */
private fun <T> List<T>.removals(predicate: (T) -> Boolean, range: IntRange = indices): BooleanArray? {
    val first = range.firstOrNull { predicate(this[it]) } ?: return null
    val removed = BooleanArray(range.last - range.first + 1)
    removed[first - range.first] = true
    for (i in first + 1..range.last) removed[i - range.first] = predicate(this[i])
    return removed
}

@ExperimentalSimbotCollectionApi
internal class ConcurrentQueueImpl<T> : ConcurrentQueue<T> {
    private val state = QueueState<T>()
    private val values = ArrayList<T>()

    override val size: Int
        get() = synchronized(state) { values.size }

    override fun isEmpty(): Boolean = size == 0

    override fun add(value: T) {
        synchronized(state) {
            values.add(value)
            state.invalidate()
        }
    }

    override fun remove(value: T) {
        synchronized(state) {
            if (values.remove(value)) state.invalidate()
        }
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        while (true) {
            val snapshot = snapshot()
            val removed = snapshot.removals(predicate) ?: return
            val done = state.commit(snapshot) {
                var index = 0
                values.removeAll { removed[index++] }
            }
            if (done) return
        }
    }

    override fun clear() {
        synchronized(state) {
            values.clear()
            state.invalidate()
        }
    }

    private fun snapshot(): List<T> = state.snapshot { ArrayList(values) }

    override fun iterator(): Iterator<T> = snapshot().snapshotIterator()

    override fun toString(): String = snapshot().toString()
}

/**
 * 按优先级维护有序桶。首次遍历时将各桶合并为只读快照，后续遍历复用到下一次修改为止。
 */
@ExperimentalSimbotCollectionApi
internal class PriorityConcurrentQueueImpl<T> : PriorityConcurrentQueue<T> {
    private class Bucket<T>(val priority: Int, val values: ArrayList<T>)

    private val state = QueueState<T>()
    private val buckets = ArrayList<Bucket<T>>()
    private var count = 0

    override val size: Int
        get() = synchronized(state) { count }

    override fun isEmpty(priority: Int): Boolean = synchronized(state) { find(priority) < 0 }

    override fun isEmpty(): Boolean = size == 0

    private fun find(priority: Int): Int = buckets.binarySearchBy(priority) { it.priority }

    private fun recordChange(delta: Int) {
        count += delta
        state.invalidate()
    }

    override fun add(priority: Int, value: T) {
        synchronized(state) {
            val index = find(priority)
            if (index < 0) {
                buckets.add(index.inv(), Bucket(priority, arrayListOf(value)))
            } else {
                buckets[index].values.add(value)
            }
            recordChange(1)
        }
    }

    override fun remove(priority: Int, target: T) {
        synchronized(state) {
            val index = find(priority)
            if (index >= 0) removeAt(index, target)
        }
    }

    override fun remove(target: T) {
        synchronized(state) {
            for (index in buckets.indices) {
                if (removeAt(index, target)) break
            }
        }
    }

    private fun removeAt(index: Int, target: T): Boolean {
        val values = buckets[index].values
        if (!values.remove(target)) return false
        if (values.isEmpty()) buckets.removeAt(index)
        recordChange(-1)
        return true
    }

    override fun removeIf(priority: Int, predicate: (T) -> Boolean) {
        while (true) {
            val snapshot = snapshot()
            // 先确认桶的位置仍对应这份快照，再将桶内下标映射到平铺列表。
            val range = synchronized(state) {
                if (!state.isCurrent(snapshot)) return@synchronized null
                val index = find(priority)
                if (index < 0) return
                var start = 0
                for (i in 0 until index) start += buckets[i].values.size
                start until start + buckets[index].values.size
            } ?: continue
            val removed = snapshot.removals(predicate, range) ?: return
            val done = state.commit(snapshot) {
                val index = find(priority)
                val values = buckets[index].values
                var offset = 0
                values.removeAll { removed[offset++] }
                count -= removed.size - values.size
                if (values.isEmpty()) buckets.removeAt(index)
            }
            if (done) return
        }
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        while (true) {
            val snapshot = snapshot()
            val removed = snapshot.removals(predicate) ?: return
            val done = state.commit(snapshot) {
                // 标记按快照顺序排列，所有桶共用一个下标。
                var offset = 0
                count = 0
                for (bucket in buckets) {
                    bucket.values.removeAll { removed[offset++] }
                    count += bucket.values.size
                }
                buckets.removeAll { it.values.isEmpty() }
            }
            if (done) return
        }
    }

    override fun clear() {
        synchronized(state) {
            buckets.clear()
            count = 0
            state.invalidate()
        }
    }

    private fun snapshot(): List<T> = state.snapshot {
        ArrayList<T>(count).also { flat ->
            for (bucket in buckets) flat.addAll(bucket.values)
        }
    }

    override fun iterator(): Iterator<T> = snapshot().snapshotIterator()
}
