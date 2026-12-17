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

package love.forte.simbot.bot.configuration

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import love.forte.simbot.annotations.DataClassCompatibilities


/**
 * 得到一个与 [Ktor proxy](https://ktor.io/docs/proxy.html#http_proxy) 类似的配置结果的配置类。
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
@Serializable
public sealed class ProxyConfiguration {
    /**
     * 得到配置结果
     */
    public abstract val value: ProxyValue

    /**
     * Http 代理
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue
    @Serializable
    @SerialName("http")
    public class Http(public val url: String) : ProxyConfiguration() {
        override val value: ProxyValue.Http
            get() = ProxyValue.Http(url)

        override fun equals(other: Any?): Boolean = other is Http && url == other.url

        override fun hashCode(): Int = url.hashCode()

        override fun toString(): String = "Http(url=$url)"

        /**
         * 解构得到 [url]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("url"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = url

        /**
         * 创建副本。
         */
        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(url: String = this.url): Http = Http(url)
    }

    /**
     * socks 代理
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue
    @Serializable
    @SerialName("socks")
    public class Socks(public val host: String, public val port: Int) : ProxyConfiguration() {
        override val value: ProxyValue.Socks
            get() = ProxyValue.Socks(host, port)

        override fun equals(other: Any?): Boolean = other is Socks && host == other.host && port == other.port

        override fun hashCode(): Int = 31 * host.hashCode() + port.hashCode()

        override fun toString(): String = "Socks(host=$host, port=$port)"

        /**
         * 解构得到 [host]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("host"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = host

        /**
         * 解构得到 [port]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("port"), level = DeprecationLevel.ERROR)
        public operator fun component2(): Int = port

        /**
         * 创建副本。
         */
        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(host: String = this.host, port: Int = this.port): Socks = Socks(host, port)
    }
}


/**
 * [ProxyConfiguration] 的配置结果类型。
 *
 * @see ProxyConfiguration
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public sealed class ProxyValue {
    /**
     * HTTP proxy
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue
    public class Http(public val url: String) : ProxyValue() {
        override fun equals(other: Any?): Boolean = other is Http && url == other.url

        override fun hashCode(): Int = url.hashCode()

        override fun toString(): String = "Http(url=$url)"

        /**
         * 解构得到 [url]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("url"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = url

        /**
         * 创建副本。
         */
        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(url: String = this.url): Http = Http(url)
    }

    /**
     * socks proxy.
     */
    @OptIn(ExperimentalValueClassesApi::class)
    @WillBecomeValue
    public class Socks(public val host: String, public val port: Int) : ProxyValue() {
        override fun equals(other: Any?): Boolean = other is Socks && host == other.host && port == other.port

        override fun hashCode(): Int = 31 * host.hashCode() + port.hashCode()

        override fun toString(): String = "Socks(host=$host, port=$port)"

        /**
         * 解构得到 [host]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("host"), level = DeprecationLevel.ERROR)
        public operator fun component1(): String = host

        /**
         * 解构得到 [port]。
         */
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("port"), level = DeprecationLevel.ERROR)
        public operator fun component2(): Int = port

        /**
         * 创建副本。
         */
        @Suppress("DeprecatedCallableAddReplaceWith")
        @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
        public fun copy(host: String = this.host, port: Int = this.port): Socks = Socks(host, port)
    }
}
