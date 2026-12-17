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

package love.forte.simbot.annotations

/**
 * 一个尚在试验阶段的API。试验阶段的API可能存在漏洞、缺陷，或实现不稳定，
 * 且有可能在未来被修改、删除，且没有兼容性保证。
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(
    message = "一个尚在试验阶段的API。" +
        "试验阶段的API可能存在漏洞、缺陷，或实现不稳定，且有可能在未来被修改、删除，且没有兼容性保证。"
)
@MustBeDocumented
public annotation class ExperimentalSimbotAPI

/**
 * 一个仅供 simbot 内部使用的API。
 * 它可能会随时变更、删除，且不保证兼容性。
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(message = "一个仅供 simbot 内部使用的API。它可能会随时变更、删除，且不保证兼容性。")
@MustBeDocumented
public annotation class InternalSimbotAPI

/**
 * 实现了一个应当仅供内部实现的API。虽然超类对外可能稳定，但是不保证第三方实现稳定。
 * 通常被使用在 [SubclassOptInRequired] 中。
 * @since 4.7.0
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(
    message = "实现了一个应当仅供内部实现的API。虽然超类对外可能稳定，但是不保证第三方实现稳定"
)
@MustBeDocumented
public annotation class InternalInheritanceAPI

/**
 * 一个脆弱的、或者具有复杂的须知、备注、条件的API。
 * 这类API通常有很多前提条件以及注意事项，需要谨慎使用。
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(
    message = "一个脆弱的、或者具有复杂的须知、备注、条件的API。" +
        "这类API通常有很多前提条件以及注意事项，需要谨慎使用。",
)
@MustBeDocumented
public annotation class FragileSimbotAPI

/**
 * 一个设计为仅供 Java 用户使用的API
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(message = "一个设计为仅供 Java 用户使用的API")
@MustBeDocumented
public annotation class Api4J

/**
 * 实验性的响应式桥接 API。使用编译器插件为 `suspend` 函数生成返回值为
 * `org.reactivestreams.Publisher` 的响应式类型来提供对响应式类型更直接的支持。
 *
 * 响应式桥接函数的生成仍是实验性的，它可能会在未来被修改或删除，而不保证任何兼容性。
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(
    "试验性的响应式桥接 API。" +
        "响应式桥接函数的生成仍是实验性的，它可能会在未来被修改或删除，而不保证任何兼容性。"
)
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.CONSTRUCTOR,
    AnnotationTarget.ANNOTATION_CLASS,
    AnnotationTarget.CLASS,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER
)
@MustBeDocumented
public annotation class ExperimentalReactiveBridgingApi

/**
 * 一个设计为仅供 JS 用户使用的API
 */
@Retention(AnnotationRetention.BINARY)
@RequiresOptIn(message = "一个设计为仅供 JS 用户使用的API")
@MustBeDocumented
public annotation class Api4Js

/**
 * 原数据类保留的二进制兼容接口所用的废弃提示。
 */
public object DataClassCompatibilities {
    /**
     * 用于原数据类的解构函数和复制函数。
     */
    public const val DEPRECATED_MESSAGE: String =
        "此类型已改为普通类，原 data class 的生成函数仅用于二进制兼容。"
}
