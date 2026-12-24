/*
 *     Copyright (c) 2024-2026. ForteScarlet.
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


/**
 * 基于延迟缓存和快照的 Web 平台 [ConcurrentQueue] 实现。
 */
@ExperimentalSimbotCollectionApi
internal class ConcurrentQueueImpl<T> : ConcurrentQueue<T> {
    private var list = ArrayList<T>()
    private var snapshot: List<T>? = null

    override val size: Int
        get() = list.size

    override fun isEmpty(): Boolean = list.isEmpty()

    override fun add(value: T) {
        list.add(value)
        snapshot = null
    }

    override fun remove(value: T) {
        if (list.remove(value)) {
            snapshot = null
        }
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        list = list.retainedAfterRemoval(predicate) ?: return
        snapshot = null
    }

    override fun clear() {
        list.clear()
        snapshot = null
    }

    override fun iterator(): Iterator<T> {
        val view = snapshot ?: list.toList().also { snapshot = it }
        return view.snapshotIterator()
    }

    override fun toString(): String = list.toString()
}

/**
 * 基于优先级分桶和有序快照的 Web 平台 [PriorityConcurrentQueue] 实现。
 */
@ExperimentalSimbotCollectionApi
internal class PriorityConcurrentQueueImpl<T> : PriorityConcurrentQueue<T> {
    private val lists = mutableMapOf<Int, ArrayList<T>>()

    // 只有优先级增减时才需要重新排序。同一优先级内的变更只使元素快照失效。
    private var priorities: List<Int>? = null
    private var snapshot: List<T>? = null

    override var size: Int = 0
        private set

    override fun isEmpty(priority: Int): Boolean = priority !in lists

    override fun isEmpty(): Boolean = size == 0

    override fun add(priority: Int, value: T) {
        val list = lists.getOrPut(priority) {
            priorities = null
            ArrayList()
        }
        list.add(value)
        size++
        snapshot = null
    }

    override fun remove(priority: Int, target: T) {
        removeFirst(priority, target)
    }

    private fun removeFirst(priority: Int, target: T): Boolean {
        val list = lists[priority] ?: return false
        if (!list.remove(target)) return false
        if (list.isEmpty()) removeBucket(priority)
        size--
        snapshot = null
        return true
    }

    override fun removeIf(priority: Int, predicate: (T) -> Boolean) {
        val list = lists[priority] ?: return
        val retained = list.retainedAfterRemoval(predicate) ?: return
        replaceBucket(priority, retained)
    }

    override fun remove(target: T) {
        for (priority in sortedPriorities()) {
            if (removeFirst(priority, target)) return
        }
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        if (lists.size == 1) return removeIf(lists.keys.first(), predicate)

        // 所有优先级的谓词都执行成功后再替换，避免异常留下部分修改。
        val changes = mutableMapOf<Int, ArrayList<T>>()
        for (priority in sortedPriorities()) {
            val retained = lists.getValue(priority).retainedAfterRemoval(predicate) ?: continue
            changes[priority] = retained
        }
        changes.forEach { [priority, retained] -> replaceBucket(priority, retained) }
    }

    private fun replaceBucket(priority: Int, retained: ArrayList<T>) {
        size -= lists.getValue(priority).size - retained.size
        snapshot = null
        if (retained.isEmpty()) removeBucket(priority) else lists[priority] = retained
    }

    private fun removeBucket(priority: Int) {
        lists.remove(priority)
        priorities = null
    }

    override fun clear() {
        lists.clear()
        size = 0
        priorities = null
        snapshot = null
    }

    private fun sortedPriorities(): List<Int> = priorities ?: lists.keys.sorted().also { priorities = it }

    private fun copyElements(): List<T> = when (lists.size) {
        0 -> emptyList()
        1 -> lists.values.first().toList()
        else -> {
            val result = ArrayList<T>(size)
            for (priority in sortedPriorities()) {
                val list = lists.getValue(priority)
                for (i in list) result.add(i)
            }
            result
        }
    }

    override fun iterator(): Iterator<T> {
        val view = snapshot ?: copyElements().also { snapshot = it }
        return view.snapshotIterator()
    }

    override fun toString(): String = lists.toString()
}

/**
 * 首次匹配后才复制保留的元素。无匹配时返回 null，谓词抛出异常时原列表保持不变。
 */
private fun <T> ArrayList<T>.retainedAfterRemoval(predicate: (T) -> Boolean): ArrayList<T>? {
    val first = indexOfFirst(predicate)
    if (first < 0) return null

    val retained = ArrayList<T>(size - 1)
    for (i in 0 until first) retained.add(this[i])
    for (i in first + 1 until size) {
        val value = this[i]
        if (!predicate(value)) retained.add(value)
    }
    return retained
}
