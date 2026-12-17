/*
 *     Copyright (c) 2024-2025. ForteScarlet.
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

package love.forte.simbot.quantcat.common.filter

import love.forte.simbot.annotations.DataClassCompatibilities

/**
 * Filter properties 相关的类型的构造器应当仅由内部调用，对外不保证兼容性。
 * @since 4.15.0
 */
@Retention(AnnotationRetention.RUNTIME)
@RequiresOptIn(message = "Filter properties 相关的类型的构造器应当仅由内部调用，对外不保证兼容性。")
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CONSTRUCTOR, AnnotationTarget.ANNOTATION_CLASS)
@MustBeDocumented
public annotation class FilterPropertiesConstructor

/**
 * 参考注解 `@Filter` 中的属性说明。
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class FilterProperties @FilterPropertiesConstructor public constructor(
    public val value: String,
    public val mode: FilterMode,
    public val priority: Int,
    public val targets: List<FilterTargetsProperties>,
    public val ifNullPass: Boolean,
    public val matchType: MatchType,
    public val regexOptions: Set<RegexOption>
) {
    /**
     * 构造。
     *
     * 与 4.15.0 之前的构造兼容。
     * @since 4.15.0
     */
    @FilterPropertiesConstructor
    public constructor(
        value: String,
        mode: FilterMode,
        priority: Int,
        targets: List<FilterTargetsProperties>,
        ifNullPass: Boolean,
        matchType: MatchType,
    ) : this(value, mode, priority, targets, ifNullPass, matchType, emptySet())

    override fun equals(other: Any?): Boolean =
        other is FilterProperties &&
            value == other.value &&
            mode == other.mode &&
            priority == other.priority &&
            targets == other.targets &&
            ifNullPass == other.ifNullPass &&
            matchType == other.matchType &&
            regexOptions == other.regexOptions

    override fun hashCode(): Int {
        var result = value.hashCode()
        result = 31 * result + mode.hashCode()
        result = 31 * result + priority.hashCode()
        result = 31 * result + targets.hashCode()
        result = 31 * result + ifNullPass.hashCode()
        result = 31 * result + matchType.hashCode()
        result = 31 * result + regexOptions.hashCode()
        return result
    }

    override fun toString(): String =
        "FilterProperties(value=$value, mode=$mode, priority=$priority, targets=$targets, " +
            "ifNullPass=$ifNullPass, matchType=$matchType, regexOptions=$regexOptions)"

    /**
     * 解构得到 [value]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("value"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = value

    /**
     * 解构得到 [mode]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("mode"), level = DeprecationLevel.ERROR)
    public operator fun component2(): FilterMode = mode

    /**
     * 解构得到 [priority]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("priority"), level = DeprecationLevel.ERROR)
    public operator fun component3(): Int = priority

    /**
     * 解构得到 [targets]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("targets"), level = DeprecationLevel.ERROR)
    public operator fun component4(): List<FilterTargetsProperties> = targets

    /**
     * 解构得到 [ifNullPass]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("ifNullPass"), level = DeprecationLevel.ERROR)
    public operator fun component5(): Boolean = ifNullPass

    /**
     * 解构得到 [matchType]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("matchType"), level = DeprecationLevel.ERROR)
    public operator fun component6(): MatchType = matchType

    /**
     * 解构得到 [regexOptions]。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("regexOptions"),
        level = DeprecationLevel.ERROR
    )
    public operator fun component7(): Set<RegexOption> = regexOptions

    /**
     * 创建副本。
     */
    @OptIn(FilterPropertiesConstructor::class)
    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        value: String = this.value,
        mode: FilterMode = this.mode,
        priority: Int = this.priority,
        targets: List<FilterTargetsProperties> = this.targets,
        ifNullPass: Boolean = this.ifNullPass,
        matchType: MatchType = this.matchType,
        regexOptions: Set<RegexOption> = this.regexOptions
    ): FilterProperties = FilterProperties(
        value,
        mode,
        priority,
        targets,
        ifNullPass,
        matchType,
        regexOptions
    )
}

/**
 * 参考注解 `@Filter.Targets` 中的属性说明。
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
@Suppress("TooManyFunctions")
public class FilterTargetsProperties @FilterPropertiesConstructor public constructor(
    public val components: List<String>,
    public val bots: List<String>,
    public val actors: List<String>,
    public val authors: List<String>,
    public val chatRooms: List<String>,
    public val organizations: List<String>,
    public val groups: List<String>,
    public val guilds: List<String>,
    public val contacts: List<String>,
    public val ats: List<String>,
    public val atBot: Boolean,
) {
    override fun equals(other: Any?): Boolean =
        other is FilterTargetsProperties &&
            components == other.components &&
            bots == other.bots &&
            actors == other.actors &&
            authors == other.authors &&
            chatRooms == other.chatRooms &&
            organizations == other.organizations &&
            groups == other.groups &&
            guilds == other.guilds &&
            contacts == other.contacts &&
            ats == other.ats &&
            atBot == other.atBot

    override fun hashCode(): Int {
        var result = components.hashCode()
        result = 31 * result + bots.hashCode()
        result = 31 * result + actors.hashCode()
        result = 31 * result + authors.hashCode()
        result = 31 * result + chatRooms.hashCode()
        result = 31 * result + organizations.hashCode()
        result = 31 * result + groups.hashCode()
        result = 31 * result + guilds.hashCode()
        result = 31 * result + contacts.hashCode()
        result = 31 * result + ats.hashCode()
        result = 31 * result + atBot.hashCode()
        return result
    }

    override fun toString(): String =
        "FilterTargetsProperties(components=$components, bots=$bots, actors=$actors, " +
            "authors=$authors, chatRooms=$chatRooms, organizations=$organizations, groups=$groups, " +
            "guilds=$guilds, contacts=$contacts, ats=$ats, atBot=$atBot)"

    /**
     * 解构得到 [components]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("components"), level = DeprecationLevel.ERROR)
    public operator fun component1(): List<String> = components

    /**
     * 解构得到 [bots]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("bots"), level = DeprecationLevel.ERROR)
    public operator fun component2(): List<String> = bots

    /**
     * 解构得到 [actors]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("actors"), level = DeprecationLevel.ERROR)
    public operator fun component3(): List<String> = actors

    /**
     * 解构得到 [authors]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("authors"), level = DeprecationLevel.ERROR)
    public operator fun component4(): List<String> = authors

    /**
     * 解构得到 [chatRooms]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("chatRooms"), level = DeprecationLevel.ERROR)
    public operator fun component5(): List<String> = chatRooms

    /**
     * 解构得到 [organizations]。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("organizations"),
        level = DeprecationLevel.ERROR
    )
    public operator fun component6(): List<String> = organizations

    /**
     * 解构得到 [groups]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("groups"), level = DeprecationLevel.ERROR)
    public operator fun component7(): List<String> = groups

    /**
     * 解构得到 [guilds]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("guilds"), level = DeprecationLevel.ERROR)
    public operator fun component8(): List<String> = guilds

    /**
     * 解构得到 [contacts]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("contacts"), level = DeprecationLevel.ERROR)
    public operator fun component9(): List<String> = contacts

    /**
     * 解构得到 [ats]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("ats"), level = DeprecationLevel.ERROR)
    public operator fun component10(): List<String> = ats

    /**
     * 解构得到 [atBot]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("atBot"), level = DeprecationLevel.ERROR)
    public operator fun component11(): Boolean = atBot

    /**
     * 创建副本。
     */
    @OptIn(FilterPropertiesConstructor::class)
    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, level = DeprecationLevel.ERROR)
    public fun copy(
        components: List<String> = this.components,
        bots: List<String> = this.bots,
        actors: List<String> = this.actors,
        authors: List<String> = this.authors,
        chatRooms: List<String> = this.chatRooms,
        organizations: List<String> = this.organizations,
        groups: List<String> = this.groups,
        guilds: List<String> = this.guilds,
        contacts: List<String> = this.contacts,
        ats: List<String> = this.ats,
        atBot: Boolean = this.atBot
    ): FilterTargetsProperties = FilterTargetsProperties(
        components,
        bots,
        actors,
        authors,
        chatRooms,
        organizations,
        groups,
        guilds,
        contacts,
        ats,
        atBot
    )
}

/**
 * 参考注解 `@FilterValue` 中的属性说明。
 *
 * @author ForteScarlet
 */
@OptIn(ExperimentalValueClassesApi::class)
@WillBecomeValue
public class FilterValueProperties(
    public val value: String,
    public val required: Boolean = true
) {
    override fun equals(other: Any?): Boolean =
        other is FilterValueProperties &&
            value == other.value &&
            required == other.required

    override fun hashCode(): Int = 31 * value.hashCode() + required.hashCode()

    override fun toString(): String =
        "FilterValueProperties(value=$value, required=$required)"

    /**
     * 解构得到 [value]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("value"), level = DeprecationLevel.ERROR)
    public operator fun component1(): String = value

    /**
     * 解构得到 [required]。
     */
    @Deprecated(DataClassCompatibilities.DEPRECATED_MESSAGE, ReplaceWith("required"), level = DeprecationLevel.ERROR)
    public operator fun component2(): Boolean = required

    /**
     * 创建副本。
     */
    @Deprecated(
        DataClassCompatibilities.DEPRECATED_MESSAGE,
        ReplaceWith("FilterValueProperties(value, required)"),
        level = DeprecationLevel.ERROR
    )
    public fun copy(
        value: String = this.value,
        required: Boolean = this.required
    ): FilterValueProperties = FilterValueProperties(value, required)
}
