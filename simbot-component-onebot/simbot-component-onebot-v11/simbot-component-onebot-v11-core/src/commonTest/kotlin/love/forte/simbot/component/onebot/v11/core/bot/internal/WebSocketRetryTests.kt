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

package love.forte.simbot.component.onebot.v11.core.bot.internal

import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class WebSocketRetryTests {
    @Test
    fun returnsFirstSuccessIncludingLastRetry() = runTest {
        for ([limit, failures] in listOf(-1 to 0, -1 to 3, 0 to 0, 0 to 3, 1 to 1, 2 to 2, Int.MAX_VALUE to 0)) {
            var attempts = 0
            val session = Any()
            val result = connectWithRetry(limit, Duration.ZERO, {}) {
                if (attempts++ < failures) error("connection failed")
                session
            }
            assertSame(session, result)
            assertEquals(failures + 1, attempts)
        }
    }

    @Test
    fun exhaustedRetriesPreserveLastFailure() = runTest {
        var attempts = 0
        val failure = assertFailsWith<IllegalStateException> {
            connectWithRetry<Unit>(2, 1.seconds, {}) {
                error("failure ${++attempts}")
            }
        }
        assertEquals(3, attempts)
        assertEquals("failure 3", failure.cause?.message)
    }

    @Test
    fun cancellationIsNeverRetried() = runTest {
        val cancellation = CancellationException("cancelled")
        val failure = assertFailsWith<CancellationException> {
            connectWithRetry<Unit>(0, Duration.ZERO, { fail("unexpected retry") }) {
                throw cancellation
            }
        }
        assertSame(cancellation, failure)
    }

    @Test
    fun cancellationStopsImmediateFailures() = runTest {
        var attempts = 0
        val connection = launch(start = CoroutineStart.UNDISPATCHED) {
            connectWithRetry(0, Duration.ZERO, {}) {
                attempts++
                error("connection failed")
            }
        }
        connection.cancelAndJoin()
        assertEquals(1, attempts)
    }

    @Test
    fun timeoutInterruptsRetryDelay() = runTest {
        var attempts = 0
        assertFailsWith<TimeoutCancellationException> {
            withTimeout(1.seconds) {
                connectWithRetry<Unit>(0, 5.seconds, {}) {
                    @Suppress("AssignedValueIsNeverRead")
                    attempts++
                    error("connection failed")
                }
            }
        }
        assertEquals(1, attempts)
    }
}
