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

@file:JvmName("QGStreamMessages")
@file:JvmMultifileClass

package love.forte.simbot.component.qguild.message

import love.forte.simbot.annotations.Api4J
import love.forte.simbot.annotations.ExperimentalReactiveBridgingApi
import love.forte.simbot.common.collectable.asCollectable
import org.reactivestreams.Publisher
import java.time.Duration
import kotlin.time.toKotlinDuration

/**
 * 构建按指定间隔交付分段的纯文本流式消息。
 *
 * @param elementInterval 正文分段的交付间隔。
 */
@Api4J
public fun textChunks(chunks: Iterable<String>, elementInterval: Duration): QGStreamMessage =
    QGStreamMessage.textChunks(chunks, elementInterval.toKotlinDuration())

/**
 * 构建按指定间隔交付分段的 Markdown 流式消息。
 *
 * @param elementInterval 正文分段的交付间隔。
 */
@Api4J
public fun markdownChunks(chunks: Iterable<String>, elementInterval: Duration): QGStreamMessage =
    QGStreamMessage.markdownChunks(chunks, elementInterval.toKotlinDuration())


/**
 * 从 [publisher] 构建纯文本流式消息。发送时才会订阅正文来源。
 *
 * 如需使用需确保 classpath 中存在 `org.jetbrains.kotlinx:kotlinx-coroutines-reactive`。
 *
 * @since 5.0
 */
@Api4J
@ExperimentalReactiveBridgingApi
public fun text(publisher: Publisher<String>): QGStreamMessage =
    QGStreamMessage.text(publisher.asCollectable())

/**
 * 从 [publisher] 构建 Markdown 流式消息。发送时才会订阅正文来源。
 *
 * 如需使用需确保 classpath 中存在 `org.jetbrains.kotlinx:kotlinx-coroutines-reactive`。
 *
 * @since 5.0
 */
@Api4J
@ExperimentalReactiveBridgingApi
public fun markdown(publisher: Publisher<String>): QGStreamMessage =
    QGStreamMessage.markdown(publisher.asCollectable())
