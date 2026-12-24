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

/**
 * 可在遍历期间增删元素的并发队列。元素按入队顺序遍历。
 *
 * 迭代器不保证能看到创建后的变更。元素的相等性判断应快速返回，且不得修改当前队列。
 * 非 JVM 平台的实现仍处于试验阶段。
 *
 * @author ForteScarlet
 */
@ExperimentalSimbotCollectionApi
public interface ConcurrentQueue<T> : Iterable<T> {
    /**
     * 当前元素数量。
     */
    public val size: Int

    /**
     * 队列是否为空。
     */
    public fun isEmpty(): Boolean

    /**
     * 将 [value] 添加到队尾。
     */
    public fun add(value: T)

    /**
     * 移除第一个与 [value] 相等的元素。
     */
    public fun remove(value: T)

    /**
     * 移除满足 [predicate] 的元素。
     *
     * [predicate] 应快速返回，且不得修改当前队列。并发更新时，同一元素可能被多次判断。
     */
    public fun removeIf(predicate: (T) -> Boolean)

    /**
     * 返回允许在遍历期间修改队列的迭代器。
     */
    override fun iterator(): Iterator<T>

    /**
     * 移除全部元素。
     */
    public fun clear()
}

/**
 * 按优先级数值从小到大遍历的并发队列。同一优先级的元素按入队顺序遍历。
 *
 * 遍历期间可以增删元素，但迭代器不保证能看到其创建后产生的变更。
 * 元素的相等性判断应快速返回，且不得修改当前队列。
 *
 * 注意：非 JVM 平台的实现仍处于试验阶段。
 *
 * @author ForteScarlet
 */
@ExperimentalSimbotCollectionApi
public interface PriorityConcurrentQueue<T> : Iterable<T> {
    /**
     * 所有优先级的元素总数。
     */
    public val size: Int

    /**
     * 优先级 [priority] 下是否没有元素。
     */
    public fun isEmpty(priority: Int): Boolean

    /**
     * 整个队列是否为空。
     */
    public fun isEmpty(): Boolean

    /**
     * 将 [value] 添加到优先级 [priority] 的队尾。
     */
    public fun add(priority: Int, value: T)

    /**
     * 在优先级 [priority] 下移除第一个与 [target] 相等的元素。
     */
    public fun remove(priority: Int, target: T)

    /**
     * 仅移除优先级为 [priority] 且满足 [predicate] 的元素。
     *
     * [predicate] 应快速返回，且不得修改当前队列。并发更新时，同一元素可能被多次判断。
     */
    public fun removeIf(priority: Int, predicate: (T) -> Boolean)

    /**
     * 按遍历顺序移除第一个与 [target] 相等的元素。
     */
    public fun remove(target: T)

    /**
     * 移除所有优先级下满足 [predicate] 的元素。
     *
     * [predicate] 应快速返回，且不得修改当前队列。并发更新时，同一元素可能被多次判断。
     */
    public fun removeIf(predicate: (T) -> Boolean)

    /**
     * 返回允许在遍历期间修改队列的迭代器。
     */
    override fun iterator(): Iterator<T>

    /**
     * 移除全部元素。
     */
    public fun clear()
}

/**
 * 避免调用方通过 [MutableIterator] 修改共享的底层列表的快照迭代器。
 */
internal fun <T> List<T>.snapshotIterator(): Iterator<T> {
    if (isEmpty()) return emptyList<T>().iterator()
    return object : Iterator<T> {
        private var index = 0

        override fun hasNext(): Boolean = index < size

        override fun next(): T {
            if (!hasNext()) throw NoSuchElementException()
            return get(index++)
        }
    }
}
