/*
 *     Copyright (c) 2022-2024. ForteScarlet.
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

@file:JvmName("MessageReceipts")

package love.forte.simbot.message

import love.forte.simbot.ability.DeleteOption
import kotlin.jvm.JvmName


/**
 * 将多个 [SingleMessageReceipt] 聚合为 [AggregatedMessageReceipt].
 *
 * @see SingleMessageReceipt
 * @see AggregatedMessageReceipt
 */
public fun List<SingleMessageReceipt>.aggregation(): AggregatedMessageReceipt {
    return when (size) {
        0 -> EmptyAggregatedMessageReceipt
        1 -> SingleElementAggregatedMessageReceipt(first())
        else -> ListAggregatedMessageReceipt(this)
    }
}

/**
 * 将多个 [SingleMessageReceipt] 聚合为 [AggregatedMessageReceipt].
 *
 * @see SingleMessageReceipt
 * @see AggregatedMessageReceipt
 */
public fun Collection<SingleMessageReceipt>.aggregation(): AggregatedMessageReceipt {
    if (this is List) {
        return aggregation()
    }

    return when (size) {
        0 -> EmptyAggregatedMessageReceipt
        1 -> SingleElementAggregatedMessageReceipt(first())
        else -> CollectionAggregatedMessageReceipt(this)
    }
}

/**
 * 将多个 [SingleMessageReceipt] 聚合为 [AggregatedMessageReceipt].
 *
 * 对于 [Collection] 以外的有限序列，首次访问时按迭代顺序保存所有回执，并在后续使用保存的新快照。
 * 但是我们仍建议优先使用 [Collection] 类型来提供明确的有限序列。在未来此函数可能会拒绝不明确的序列类型。
 *
 * @see SingleMessageReceipt
 * @see AggregatedMessageReceipt
 */
public fun Iterable<SingleMessageReceipt>.aggregation(): AggregatedMessageReceipt {
    if (this is List) {
        return aggregation()
    }

    if (this is Collection) {
        return aggregation()
    }

    return IterableAggregatedMessageReceipt(this)
}

/**
 * 没有元素的 [AggregatedMessageReceipt] 实现。
 */
private object EmptyAggregatedMessageReceipt : AggregatedMessageReceipt() {
    override fun iterator(): Iterator<SingleMessageReceipt> = EmptyIterator

    override val size: Int
        get() = 0

    override fun get(index: Int): SingleMessageReceipt {
        throw IndexOutOfBoundsException("Empty aggregated message receipt has no elements.")
    }

    override suspend fun delete(vararg options: DeleteOption) {
        // nothing.
    }

    override suspend fun deleteAll(vararg options: DeleteOption): Int {
        // nothing.
        return 0
    }

    private object EmptyIterator : Iterator<Nothing> {
        override fun hasNext(): Boolean = false
        override fun next(): Nothing = throw NoSuchElementException("Empty aggregated message receipt has no elements.")
    }
}

/**
 * 只有一个元素的 [AggregatedMessageReceipt] 实现。
 */
private class SingleElementAggregatedMessageReceipt(
    private val value: SingleMessageReceipt,
) : AggregatedMessageReceipt() {
    override fun iterator(): Iterator<SingleMessageReceipt> = SingleElementIterator(value)

    override val size: Int
        get() = 1

    override fun get(index: Int): SingleMessageReceipt {
        if (index != 0) {
            throw IndexOutOfBoundsException("Index $index of size 1")
        }

        return value
    }


    private class SingleElementIterator(value: SingleMessageReceipt) : Iterator<SingleMessageReceipt> {
        private var value: SingleMessageReceipt? = value

        override fun hasNext(): Boolean = value != null
        override fun next(): SingleMessageReceipt {
            return value?.also {
                value = null
            } ?: throw NoSuchElementException()
        }
    }
}

/**
 * 使用 [List] 作为 [SingleMessageReceipt] 集的载体。
 */
private class ListAggregatedMessageReceipt(
    private val list: List<SingleMessageReceipt>,
) : AggregatedMessageReceipt() {
    override fun iterator(): Iterator<SingleMessageReceipt> = list.iterator()

    override val size: Int
        get() = list.size

    override fun get(index: Int): SingleMessageReceipt = list[index]
}


/**
 * 使用 [Collection] 作为 [SingleMessageReceipt] 集的载体。
 *
 * 与 [ListAggregatedMessageReceipt] 不同的是
 * [CollectionAggregatedMessageReceipt] 无法通过索引直接访问元素。
 */
private class CollectionAggregatedMessageReceipt(
    private val collection: Collection<SingleMessageReceipt>,
) : AggregatedMessageReceipt() {
    override fun iterator(): Iterator<SingleMessageReceipt> = collection.iterator()

    override val size: Int
        get() = collection.size

    @Suppress("DestructingShortFormNameMismatch")
    override fun get(index: Int): SingleMessageReceipt {
        val size = collection.size
        if (index !in 0..<size) {
            throw IndexOutOfBoundsException("Index $index of size $size")
        }
        // TODO detekt 暂时不支持 [] 解构或者 (val, val) 解构，
        //  现在使用名称或索引解构会导致 detekt 产生错误，因此暂时使用旧的解构语法，等待 detekt 升级更新。
        for ((currentIndex, receipt) in collection.withIndex()) {
            if (currentIndex == index) {
                return receipt
            }
        }

        throw IndexOutOfBoundsException("Index $index of size $size")
    }
}


/**
 * 首次访问时保存有限回执序列，支持重复访问。
 */
private class IterableAggregatedMessageReceipt(
    iterable: Iterable<SingleMessageReceipt>,
) : AggregatedMessageReceipt() {
    private val receipts by lazy { iterable.toList() }

    override fun iterator(): Iterator<SingleMessageReceipt> = receipts.iterator()

    override val size: Int
        get() = receipts.size

    override fun get(index: Int): SingleMessageReceipt = receipts[index]
}
