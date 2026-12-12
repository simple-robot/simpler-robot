/*
 *     Copyright (c) 2023-2026. ForteScarlet.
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

package love.forte.simbot.common.time

import js.date.Date


/**
 * 基于 [js.date.Date] 的 [Timestamp] 实现。
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
@Suppress("MemberVisibilityCanBePrivate")
public class DateTimestamp(public val date: Date) : Timestamp {
    override val milliseconds: Long
        get() = date.getTime().toLong()

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        if (other !is Timestamp) return false
        if (other is DateTimestamp) return date == other.date

        return milliseconds == other.milliseconds
    }

    override fun hashCode(): Int = date.hashCode()
    override fun toString(): String = "DateTimestamp(milliseconds=$milliseconds, date=$date)"
}


/**
 * 将 [Date] 转化为 [Timestamp]。
 * @since 5.0
 */
public fun Date.toTimestamp(): Timestamp = DateTimestamp(this)
