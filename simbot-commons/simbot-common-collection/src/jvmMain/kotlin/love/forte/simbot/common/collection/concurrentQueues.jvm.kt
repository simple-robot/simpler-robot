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

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ConcurrentSkipListMap

@OptIn(ExperimentalSimbotCollectionApi::class)
internal class ConcurrentQueueImpl<T> : ConcurrentQueue<T> {
    private val queue = ConcurrentLinkedQueue<T & Any>()

    override val size: Int
        get() = queue.size

    override fun isEmpty(): Boolean =
        queue.isEmpty()

    override fun add(value: T) {
        queue.add(value)
    }

    override fun remove(value: T) {
        queue.remove(value)
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        queue.removeIf(predicate)
    }

    override fun clear() {
        queue.clear()
    }

    override fun iterator(): Iterator<T> = queue.iterator()

    override fun toString(): String = queue.toString()
}

/**
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalSimbotCollectionApi::class)
internal class PriorityConcurrentQueueImpl<T> : PriorityConcurrentQueue<T> {
    private val queueMap = ConcurrentSkipListMap<Int, ConcurrentLinkedQueue<T & Any>>()

    override val size: Int
        get() = queueMap.values.sumOf { it.size }

    override fun isEmpty(priority: Int): Boolean =
        queueMap[priority]?.isEmpty() ?: true

    override fun isEmpty(): Boolean =
        queueMap.values.all { it.isEmpty() }

    override fun add(priority: Int, value: T) {
        // 从取得队列到入队期间，同一优先级的空队列不能被回收。
        synchronized(queueMap) {
            queueMap.computeIfAbsent(priority) { ConcurrentLinkedQueue() }.add(value)
        }
    }

    // 在锁外执行元素比较和用户谓词，只在回收空队列时与入队互斥。
    private fun removeEmptyQueue(priority: Int, queue: ConcurrentLinkedQueue<T & Any>) {
        synchronized(queueMap) {
            if (queue.isEmpty()) {
                queueMap.remove(priority, queue)
            }
        }
    }

    override fun remove(priority: Int, target: T) {
        val queue = queueMap[priority] ?: return
        if (queue.remove(target)) {
            removeEmptyQueue(priority, queue)
        }
    }

    override fun removeIf(priority: Int, predicate: (T) -> Boolean) {
        val queue = queueMap[priority] ?: return
        if (queue.removeIf(predicate)) {
            removeEmptyQueue(priority, queue)
        }
    }

    override fun remove(target: T) {
        for ([priority, queue] in queueMap) {
            if (queue.remove(target)) {
                removeEmptyQueue(priority, queue)
                break
            }
        }
    }

    override fun removeIf(predicate: (T) -> Boolean) {
        for ([priority, queue] in queueMap) {
            if (queue.removeIf(predicate)) {
                removeEmptyQueue(priority, queue)
            }
        }
    }

    override fun clear() {
        synchronized(queueMap) {
            queueMap.clear()
        }
    }

    override fun iterator(): Iterator<T> {
        return Iter()
    }

    private inner class Iter : Iterator<T> {
        private val entries = queueMap.entries.iterator()

        @Volatile
        private var currentIter: Iterator<T>? = nextIter()

        private fun nextIter(): Iterator<T>? {
            return entries.takeIf { it.hasNext() }?.next()?.value?.iterator()
        }

        override fun hasNext(): Boolean {
            var ci = currentIter
            while (ci != null && !ci.hasNext()) {
                ci = nextIter()
                currentIter = ci
            }

            return ci != null
        }

        override fun next(): T {
            if (!hasNext()) {
                throw NoSuchElementException()
            }

            return currentIter!!.next()
        }
    }

    override fun toString(): String = queueMap.toString()

}
