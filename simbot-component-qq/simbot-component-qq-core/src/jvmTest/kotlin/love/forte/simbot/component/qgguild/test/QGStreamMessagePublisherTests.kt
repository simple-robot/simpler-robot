/*
 *     Copyright (c) 2026. ForteScarlet.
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

package love.forte.simbot.component.qgguild.test

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import love.forte.simbot.qguild.api.message.user.UserStreamMessageContentType
import org.reactivestreams.Publisher
import org.reactivestreams.Subscription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QGStreamMessagePublisherTests {
    @Test
    fun javaFactorySubscribesOnCollectionAndCancelsUpstream() = runTest {
        var subscribed = false
        var cancelled = false
        val publisher = Publisher<String> { subscriber ->
            subscribed = true
            subscriber.onSubscribe(object : Subscription {
                private var emitted = false

                override fun request(n: Long) {
                    if (n > 0 && !emitted) {
                        emitted = true
                        subscriber.onNext("正文")
                    }
                }

                override fun cancel() {
                    cancelled = true
                }
            })
        }

        val message = QGStreamMessageJavaCalls.markdown(publisher)

        assertFalse(subscribed)
        assertEquals(UserStreamMessageContentType.MARKDOWN, message.contentType)
        assertEquals("正文", message.content.asFlow().first())
        assertTrue(subscribed)
        assertTrue(cancelled)
    }
}
