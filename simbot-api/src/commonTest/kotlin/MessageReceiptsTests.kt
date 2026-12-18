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

import love.forte.simbot.ability.DeleteOption
import love.forte.simbot.common.id.IntID.Companion.ID
import love.forte.simbot.message.SingleMessageReceipt
import love.forte.simbot.message.aggregation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * 聚合回执的重复访问行为。
 */
class MessageReceiptsTests {
    /**
     * 首次访问前保留惰性，后续访问共享同一批回执。
     */
    @Test
    fun oneShotReceiptsCanBeCountedIndexedAndIterated() {
        val first = Receipt(1)
        val expected = listOf(first, Receipt(2), first)
        var started = false
        val receipts = sequence {
            started = true
            yieldAll(expected)
        }.constrainOnce().asIterable().aggregation()

        assertFalse(started)
        assertEquals(3, receipts.size)
        assertEquals(expected, (0 until receipts.size).map { receipts[it] })
        assertEquals(expected, receipts.toList())
        assertFailsWith<IndexOutOfBoundsException> { receipts[-1] }
        assertFailsWith<IndexOutOfBoundsException> { receipts[3] }
    }

    private class Receipt(value: Int) : SingleMessageReceipt() {
        override val id = value.ID
        override suspend fun delete(vararg options: DeleteOption) = Unit
    }
}
