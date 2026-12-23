/*
 *     Copyright (c) 2022-2026. ForteScarlet.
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

package love.forte.simbot.qguild.stdlib

import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.http.*
import kotlinx.serialization.json.Json
import love.forte.simbot.common.function.ConfigurerFunction
import love.forte.simbot.common.function.plus
import love.forte.simbot.qguild.QQGuild
import love.forte.simbot.qguild.common.QQ
import love.forte.simbot.qguild.event.*
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.jvm.JvmName
import kotlin.jvm.JvmSynthetic


/**
 * 对于一个Bot的配置信息。
 * 如果在配置bot之后对内容进行后续修改，可能会影响到当前bot的使用。
 */
@Suppress("MemberVisibilityCanBePrivate")
public class ConfigurableBotConfiguration : BotConfiguration, IntentsAppender {

    /**
     * Context.
     *
     * 如果存在Job，则会被作为parentJob。
     */
    override var coroutineContext: CoroutineContext = EmptyCoroutineContext

    /**
     * 此bot建立的链接所使用的 shard。默认情况下使用 [Shard.FULL].
     */
    override var shard: Shard = Shard.FULL

    /**
     * bot需要订阅的事件 [Intents].
     *
     * 默认订阅如下事件：
     * - [频道相关事件][EventIntents.Guilds]
     * - [频道成员相关事件][EventIntents.GuildMembers]
     * - [公域消息相关事件][EventIntents.PublicGuildMessages]
     */
    @get:JvmSynthetic
    @set:JvmSynthetic
    override var intents: Intents =
        EventIntents.Guilds.intents + EventIntents.GuildMembers.intents + EventIntents.PublicGuildMessages.intents

    override fun appendIntents(intents: Intents) {
        this.intents += intents
    }

    /**
     * bot需要订阅的事件 [Intents] （的整型字面值）.
     *
     * 是 [intents] 的兼容性属性，用于兼容那些不支持内联类型的目标，例如JVM平台。
     *
     * @see intents
     */
    public override var intentsValue: Int
        get() = intents.value
        set(value) {
            intents = Intents(value)
        }

    /**
     * 向 [intents] 中添加一个 [Intents] 值。
     */
    @JvmName("addIntents")
    public fun addIntents(intents: Intents): ConfigurableBotConfiguration = apply {
        this.intents += intents
    }

    /**
     * @suppress 未实现
     */
    @Deprecated("Not implemented")
    override var exceptionHandler: ExceptionProcessor? = null

    /**
     * 用作 [Signal.Identify.Data.properties] 中的参数。
     *
     */
    override var clientProperties: Map<String, String> = emptyMap()

    /**
     * 请求的服务器地址。默认为 [QQGuild.URL]. 即正式地址。
     */
    override var serverUrl: Url = Url(QQ.URL)

    /**
     * 使 [BotConfiguration.serverUrl] 为 [QQGuild.SANDBOX_URL]
     */
    @Suppress("DEPRECATION", "DeprecatedCallableAddReplaceWith")
    @Deprecated("官方文档 `20260810` 更新后，不再有独立的‘沙箱’环境的接口域名。")
    public fun useSandboxServerUrl() {
        serverUrl = QQGuild.SANDBOX_URL
    }

    /**
     * 用于API请求的 [HttpClient] 所使用的[引擎](https://ktor.io/docs/http-client-engines.html)。
     *
     * 如果 [apiClientEngine] 和 [apiClientEngineFactory] 都为null，则会尝试使用一个默认引擎。
     *
     */
    override var apiClientEngine: HttpClientEngine? = null

    /**
     * 用于API请求的 [HttpClient] 所使用的[引擎](https://ktor.io/docs/http-client-engines.html) 工厂。
     *
     * 如果 [apiClientEngine] 和 [apiClientEngineFactory] 都为null，则会尝试使用一个默认引擎。
     *
     */
    override var apiClientEngineFactory: HttpClientEngineFactory<*>? = null


    /**
     * API请求中的超时请求配置。
     *
     * 如果 [apiHttpRequestTimeoutMillis]、[apiHttpRequestTimeoutMillis]、[apiHttpRequestTimeoutMillis] 都为null，则不会配置timeout。
     *
     * @see HttpTimeoutConfig.requestTimeoutMillis
     */
    override var apiHttpRequestTimeoutMillis: Long? = null


    /**
     * API请求中的超时请求配置。
     *
     * 如果 [apiHttpConnectTimeoutMillis]、[apiHttpConnectTimeoutMillis]、[apiHttpConnectTimeoutMillis] 都为null，则不会配置timeout。
     *
     * @see HttpTimeoutConfig.connectTimeoutMillis
     */
    override var apiHttpConnectTimeoutMillis: Long? = null

    /**
     * API请求中的超时请求配置。
     *
     * 如果 [apiHttpSocketTimeoutMillis]、[apiHttpSocketTimeoutMillis]、[apiHttpSocketTimeoutMillis] 都为null，则不会配置timeout。
     *
     * @see HttpTimeoutConfig.socketTimeoutMillis
     */
    override var apiHttpSocketTimeoutMillis: Long? = null

    /**
     * 用于ws连接的 [HttpClient] 所使用的[引擎](https://ktor.io/docs/http-client-engines.html)。
     *
     * 如果 [wsClientEngine] 和 [wsClientEngineFactory] 都为null，则会尝试使用一个默认引擎。
     *
     */
    override var wsClientEngine: HttpClientEngine? = null

    /**
     * 用于ws连接的 [HttpClient] 所使用的[引擎](https://ktor.io/docs/http-client-engines.html) 工厂。
     *
     * 如果 [apiClientEngine] 和 [apiClientEngineFactory] 都为null，则会尝试使用一个默认引擎。
     *
     */
    override var wsClientEngineFactory: HttpClientEngineFactory<*>? = null

    /**
     * Bot 启动成功后遇到连接故障时如何处理，默认采用 [GatewayFailurePolicy.RETRY_RECOVERABLE]。
     * 主动关闭 Bot 或重新启动时，旧连接会停止重试。
     *
     * @since 5.0
     */
    override var gatewayFailurePolicy: GatewayFailurePolicy = GatewayFailurePolicy.RETRY_RECOVERABLE

    /**
     * 从发起 WebSocket 连接到可以接收事件的最长等待时间，单位为毫秒。默认 30 秒，设为 null 时不限制等待时间。
     * 这段时间包括等待服务器的第一条通知（HELLO）。首次登录时还要等服务器确认登录成功（READY）。
     * 获取访问令牌与网关地址的 HTTP 请求单独计时。
     *
     * @since 5.0
     */
    override var wsHandshakeTimeoutMillis: Long? = DEFAULT_HANDSHAKE_TIMEOUT_MILLIS
        set(value) {
            require(value == null || value > 0) { "wsHandshakeTimeoutMillis must be positive or null" }
            field = value
        }

    override var disableWs: Boolean = false

    /**
     * 用于API请求结果反序列化的 [Json].
     *
     * 如果为null则会使用默认 Json [QQGuild.DefaultJson]
     *
     */
    override var apiDecoder: Json = QQ.DefaultJson

    /**
     * 控制各消息目的地是否将普通内容作为 Markdown 发送。
     *
     * @since 4.5.0
     */
    override val contentAsMarkdown: MutableMap<MessageDestination, Boolean> = mutableMapOf()

    /**
     * 为全部消息目的地设置普通内容的 Markdown 发送行为。
     *
     * @since 4.5.0
     */
    public fun contentAsMarkdownAll(value: Boolean = true): ConfigurableBotConfiguration = apply {
        MessageDestination.entries.forEach { destination ->
            contentAsMarkdown[destination] = value
        }
    }

    /**
     * 构建 API 客户端时追加的 Ktor 配置。
     *
     * @since 4.5.0
     */
    override var apiClientAdditionalConfiguration: ConfigurerFunction<HttpClientConfig<*>> = ConfigurerFunction {}

    /**
     * 向 [apiClientAdditionalConfiguration] 追加配置逻辑。
     *
     * @since 4.5.0
     */
    public fun apiClientAdditionalConfiguration(configurer: ConfigurerFunction<HttpClientConfig<*>>) {
        apiClientAdditionalConfiguration += configurer
    }

    @Suppress("DEPRECATION")
    internal fun release(): BotConfiguration = BotConfigurationImpl(
        coroutineContext = coroutineContext,
        shard = shard,
        intents = intents,
        exceptionHandler = exceptionHandler,
        clientProperties = clientProperties,
        serverUrl = serverUrl,
        apiClientEngine = apiClientEngine,
        apiClientEngineFactory = apiClientEngineFactory,
        apiHttpRequestTimeoutMillis = apiHttpRequestTimeoutMillis,
        apiHttpConnectTimeoutMillis = apiHttpConnectTimeoutMillis,
        apiHttpSocketTimeoutMillis = apiHttpSocketTimeoutMillis,
        wsClientEngine = wsClientEngine,
        wsClientEngineFactory = wsClientEngineFactory,
        gatewayFailurePolicy = gatewayFailurePolicy,
        wsHandshakeTimeoutMillis = wsHandshakeTimeoutMillis,
        disableWs = disableWs,
        apiDecoder = apiDecoder,
        contentAsMarkdown = contentAsMarkdown.toMap(),
        apiClientAdditionalConfiguration = apiClientAdditionalConfiguration,
    )

    public companion object
}

private class BotConfigurationImpl(
    override val coroutineContext: CoroutineContext,
    override val shard: Shard,
    override val intents: Intents,
    override val exceptionHandler: ExceptionProcessor?,
    override val clientProperties: Map<String, String>,
    override val serverUrl: Url,
    override val apiClientEngine: HttpClientEngine?,
    override val apiClientEngineFactory: HttpClientEngineFactory<*>?,
    override val apiHttpRequestTimeoutMillis: Long?,
    override val apiHttpConnectTimeoutMillis: Long?,
    override val apiHttpSocketTimeoutMillis: Long?,
    override val wsClientEngine: HttpClientEngine?,
    override val wsClientEngineFactory: HttpClientEngineFactory<*>?,
    override val gatewayFailurePolicy: GatewayFailurePolicy,
    override val wsHandshakeTimeoutMillis: Long?,
    override val disableWs: Boolean,
    override val apiDecoder: Json,
    override val contentAsMarkdown: Map<MessageDestination, Boolean>,
    override val apiClientAdditionalConfiguration: ConfigurerFunction<HttpClientConfig<*>>,
) : BotConfiguration

private const val DEFAULT_HANDSHAKE_TIMEOUT_MILLIS = 30_000L

/**
 * Bot 启动成功后的网关故障处理策略。首次启动失败时，[Bot.start] 会直接抛出异常。
 *
 * @since 5.0
 */
public enum class GatewayFailurePolicy {
    /**
     * 遇到临时故障时逐步延长重试间隔。遇到无法恢复的故障时关闭 Bot。
     */
    RETRY_RECOVERABLE,

    /**
     * 即使发生无法恢复的故障也会继续重试，重试间隔逐步延长。配置错误或权限不足时，需要手动处理。
     */
    ALWAYS_RETRY
}
