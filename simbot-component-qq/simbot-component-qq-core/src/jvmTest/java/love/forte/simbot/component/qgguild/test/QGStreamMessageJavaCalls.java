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

package love.forte.simbot.component.qgguild.test;

import love.forte.simbot.component.qguild.event.QGC2CMessageCreateEvent;
import love.forte.simbot.component.qguild.friend.QGFriend;
import love.forte.simbot.component.qguild.message.QGMessageReceipt;
import love.forte.simbot.component.qguild.message.QGStreamMessage;
import love.forte.simbot.component.qguild.message.QGStreamMessages;
import org.reactivestreams.Publisher;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 通过 Java 编译验证流式工厂和异步入口。
 */
final class QGStreamMessageJavaCalls {
    /**
     * 使用共同工厂构建消息并调用好友异步发送入口。
     */
    static CompletableFuture<? extends QGMessageReceipt> send(QGFriend friend) {
        return friend.sendAsync(QGStreamMessage.textChunks(List.of("第一段", "第二段")));
    }

    /**
     * 使用 Java 时长工厂构建消息并调用事件异步回复入口。
     */
    static CompletableFuture<? extends QGMessageReceipt> reply(QGC2CMessageCreateEvent event) {
        return event.replyAsync(QGStreamMessages.textChunks(List.of("第一段", "第二段"), Duration.ofMillis(650)));
    }

    /**
     * 从响应式正文来源构建 Markdown 流式消息。
     */
    static QGStreamMessage markdown(Publisher<String> publisher) {
        return QGStreamMessages.markdown(publisher);
    }
}
