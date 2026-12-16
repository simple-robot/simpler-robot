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

package love.forte.simbot.qguild.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import love.forte.simbot.qguild.common.ApiModel
import love.forte.simbot.qguild.common.ApiModelConstructor
import love.forte.simbot.qguild.common.DataClassCompatibilities
import kotlin.jvm.JvmField
import kotlin.jvm.JvmStatic

/**
 * [频道身份组对象(Role)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
 *
 *
 *
 * @property id 身份组ID
 * @property name 名称
 * @property color ARGB的HEX十六进制颜色值转换后的十进制数值
 * @property hoist 是否在成员列表中单独展示: 0-否, 1-是
 * @property number 人数
 * @property memberLimit 成员上限
 * @author ForteScarlet
 */
@ApiModel
@Serializable
public class Role @ApiModelConstructor constructor(
    public val id: String,
    public val name: String,
    @Serializable(ColorIntSerializer::class) public val color: Int,
    public val hoist: Int,
    public val number: Int,
    @SerialName("member_limit") public val memberLimit: Int,
) {

    /**
     * 是否在成员列表中单独展示
     *
     * @see hoist
     */
    public val isHoistBool: Boolean get() = hoist == 1

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Role) return false

        if (id != other.id) return false
        if (name != other.name) return false
        if (color != other.color) return false
        if (hoist != other.hoist) return false
        if (number != other.number) return false
        if (memberLimit != other.memberLimit) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + color
        result = 31 * result + hoist
        result = 31 * result + number
        result = 31 * result + memberLimit
        return result
    }

    override fun toString(): String {
        return "Role(" +
            "id='$id', " +
            "name='$name', " +
            "color=$color, " +
            "hoist=$hoist, " +
            "number=$number, " +
            "memberLimit=$memberLimit)"
    }

    //region data-class 兼容
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("id"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = id

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("name"), level = DeprecationLevel.ERROR)
    public operator fun component2(): String = name

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("color"), level = DeprecationLevel.ERROR)
    public operator fun component3(): Int = color

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("hoist"), level = DeprecationLevel.ERROR)
    public operator fun component4(): Int = hoist

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("number"), level = DeprecationLevel.ERROR)
    public operator fun component5(): Int = number

    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("memberLimit"), level = DeprecationLevel.ERROR)
    public operator fun component6(): Int = memberLimit

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        id: String = this.id,
        name: String = this.name,
        color: Int = this.color,
        hoist: Int = this.hoist,
        number: Int = this.number,
        memberLimit: Int = this.memberLimit,
    ): Role = Role(id, name, color, hoist, number, memberLimit)
    //endregion

    public companion object {
        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 1: 全体成员
         */
        public const val DEFAULT_ID_ALL_MEMBER: String = "1"

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 2: 管理员
         */
        public const val DEFAULT_ID_ADMIN: String = "2"

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 4: 群主/创建者
         */
        public const val DEFAULT_ID_OWNER: String = "4"

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 5: 子频道管理员
         */
        public const val DEFAULT_ID_CHANNEL_ADMIN: String = "5"

        private val defaults = arrayOf(
            DEFAULT_ID_ALL_MEMBER,
            DEFAULT_ID_ADMIN,
            DEFAULT_ID_OWNER,
            DEFAULT_ID_CHANNEL_ADMIN
        )

        /**
         * 判断 [id] 是否为如下所列的默认身分组ID:
         * - [`"1"`: 全体成员][DEFAULT_ID_ALL_MEMBER]
         * - [`"2"`: 管理员][DEFAULT_ID_ADMIN]
         * - [`"4"`: 群主/创建者][DEFAULT_ID_OWNER]
         * - [`"5"`: 子频道管理员][DEFAULT_ID_CHANNEL_ADMIN]
         *
         */
        @JvmStatic
        public fun isDefault(id: String): Boolean = id in defaults


        /**
         * 判断 [id] 是否为如下所列的默认身分组ID:
         * - [`"1"`: 全体成员][DEFAULT_ID_ALL_MEMBER]
         * - [`"2"`: 管理员][DEFAULT_ID_ADMIN]
         * - [`"4"`: 群主/创建者][DEFAULT_ID_OWNER]
         * - [`"5"`: 子频道管理员][DEFAULT_ID_CHANNEL_ADMIN]
         *
         */
        @get:JvmStatic
        public val Role.isDefault: Boolean get() = isDefault(id)

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 此为一个默认构造的离线类型，其中的部分属性使用默认值填充。
         *
         * 1: 全体成员
         *
         * @see DEFAULT_ID_ALL_MEMBER
         */
        @JvmField
        public val DefaultAllMember: Role =
            Role(
                id = DEFAULT_ID_ALL_MEMBER,
                name = "全体成员",
                color = 0,
                hoist = 0,
                number = -1,
                memberLimit = -1
            )

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 此为一个默认构造的离线类型，其中的部分属性使用默认值填充。
         *
         * 2: 管理员
         *
         * @see DEFAULT_ID_ADMIN
         */
        @JvmField
        public val DefaultAdmin: Role =
            Role(
                id = DEFAULT_ID_ADMIN,
                name = "管理员",
                color = 0,
                hoist = 0,
                number = -1,
                memberLimit = -1
            )

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 此为一个默认构造的离线类型，其中的部分属性使用默认值填充。
         *
         * 4: 群主/创建者
         *
         * @see DEFAULT_ID_OWNER
         */
        @JvmField
        public val DefaultOwner: Role =
            Role(
                id = DEFAULT_ID_OWNER,
                name = "群主/创建者",
                color = 0,
                hoist = 0,
                number = -1,
                memberLimit = -1
            )

        /**
         * [DefaultRoleIDs(系统默认生成下列身份组ID)](https://bot.q.qq.com/wiki/develop/api/openapi/guild/role_model.html)
         *
         * 此为一个默认构造的离线类型，其中的部分属性使用默认值填充。
         *
         * 5: 子频道管理员
         *
         * @see DEFAULT_ID_CHANNEL_ADMIN
         */
        @JvmField
        public val DefaultChannelAdmin: Role =
            Role(
                id = DEFAULT_ID_CHANNEL_ADMIN,
                name = "子频道管理员",
                color = 0,
                hoist = 0,
                number = -1,
                memberLimit = -1
            )

        /**
         * 得到一个 [id] 对应的默认角色实例。
         *
         * - [DefaultAllMember]
         * - [DefaultAdmin]
         * - [DefaultOwner]
         * - [DefaultChannelAdmin]
         *
         * @throws IllegalArgumentException 如果 `id` 不在 [isDefault] 范围内。
         */
        public fun defaultRole(id: String): Role = when (id) {
            DEFAULT_ID_ALL_MEMBER -> DefaultAllMember
            DEFAULT_ID_ADMIN -> DefaultAdmin
            DEFAULT_ID_OWNER -> DefaultOwner
            DEFAULT_ID_CHANNEL_ADMIN -> DefaultChannelAdmin
            else -> throw IllegalArgumentException("Id $id is not a default role id.")
        }
    }
}

/**
 *
 */
public object ColorIntSerializer : KSerializer<Int> {
    private val serializer = UInt.serializer()

    override fun deserialize(decoder: Decoder): Int {
        return serializer.deserialize(decoder).toInt()
    }

    override val descriptor: SerialDescriptor = serializer.descriptor

    override fun serialize(encoder: Encoder, value: Int) {
        serializer.serialize(encoder, value.toUInt())
    }
}
