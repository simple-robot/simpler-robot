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

package love.forte.simbot.component.qguild.message

import love.forte.simbot.event.InteractionMessage

/**
 * 流式发送或回复在消息拦截上下文中的表示。
 *
 * @property message 发送终端将收集的流式正文。
 * @since 5.0
 */
public class QGStreamInteractionMessage private constructor(
    public val message: QGStreamMessage
) : InteractionMessage.Extension() {
    companion {
        public fun create(message: QGStreamMessage): QGStreamInteractionMessage = QGStreamInteractionMessage(message)
    }
}
