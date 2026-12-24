/*
 *     Copyright (c) 2024. ForteScarlet.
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

package love.forte.simbot.common.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer
import kotlin.reflect.KClass

/**
 * 根据 [value] 的运行时类型推断用于编码该值的序列化器，优先使用 [module] 中注册的上下文序列化器。
 *
 * 同层集合元素共享推断结果，Map 的键和值分别推断。空集合和 null 无法决定或推断元素类型，
 * 如果最终仍未确定的类型则会使用 String。推断结果无法还原声明类型及泛型参数，因此仅建议用于编码当前值。
 *
 * @throws IllegalStateException 同一位置出现不兼容的元素类型时。
 * @throws kotlinx.serialization.SerializationException 找不到对应的序列化器时。
 */
@Suppress("UNCHECKED_CAST")
public fun guessSerializer(value: Any?, module: SerializersModule): KSerializer<Any> {
    val inference = SerializerInference()
    inference.accept(value, module)
    return inference.serializer() as KSerializer<Any>
}

private enum class Container {
    LIST, SET, ARRAY, MAP
}

/**
 * 每个元素位置共享一份推断状态，让后续集合可以补全空集合的元素类型和可空性。
 */
private class SerializerInference {
    private var nullable = false
    private var selected: KSerializer<*>? = null
    private var selectedType: KClass<*>? = null
    private var container: Container? = null
    private lateinit var elements: SerializerInference
    private lateinit var keys: SerializerInference

    @OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
    fun accept(value: Any?, module: SerializersModule) {
        if (value == null) {
            nullable = true
            return
        }

        val type = value::class
        // 同一位置的同类型叶子节点只需查找一次序列化器。
        if (type == selectedType) return
        val contextual = module.getContextual(type)
        when {
            contextual != null -> select(type, contextual)
            // JsonObject 和 JsonArray 也实现了集合接口，需保留 JSON 自身的编码规则。
            value is JsonElement -> select(type, JsonElement.serializer())
            value is List<*> -> {
                prepare(Container.LIST)
                for (element in value) elements.accept(element, module)
            }

            value is Set<*> -> {
                prepare(Container.SET)
                for (element in value) elements.accept(element, module)
            }

            value is Array<*> -> {
                prepare(Container.ARRAY)
                for (element in value) elements.accept(element, module)
            }

            value is Map<*, *> -> {
                prepare(Container.MAP)
                for ((key, value) in value) {
                    keys.accept(key, module)
                    elements.accept(value, module)
                }
            }

            else -> select(type, type.serializer())
        }
    }

    private fun prepare(kind: Container) {
        if (container == kind) return

        check(container == null && selected == null) {
            "Incompatible element types: ${container ?: selected?.descriptor} and $kind"
        }
        container = kind
        elements = SerializerInference()
        if (kind == Container.MAP) keys = SerializerInference()
    }

    private fun select(type: KClass<*>, candidate: KSerializer<*>) {
        val previous = selected
        // 不同类型即使描述符相同，也只有共享同一序列化器时才能安全地混合编码。
        check(container == null && (previous == null || previous === candidate)) {
            "Incompatible element types: ${container ?: selectedType} and $type"
        }
        selectedType = type
        selected = candidate
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Suppress("UNCHECKED_CAST")
    fun serializer(): KSerializer<*> {
        val result = when (container) {
            Container.LIST -> ListSerializer(elements.serializer())
            Container.SET -> SetSerializer(elements.serializer())
            // 推断仅用于编码，无法从空数组中取得声明的元素类型。
            Container.ARRAY -> ArraySerializer(Any::class, elements.serializer())
            Container.MAP -> MapSerializer(keys.serializer(), elements.serializer())
            null -> selected ?: String.serializer()
        }
        return if (nullable && !result.descriptor.isNullable) {
            (result as KSerializer<Any>).nullable
        } else {
            result
        }
    }
}
