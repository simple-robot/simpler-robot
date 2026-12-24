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

import love.forte.simbot.qguild.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessageKeyboardBuilderTest {
    @Test
    fun permissionKeepsIdsWhenBuilderIsReused() {
        val builder = MessageKeyboardActionPermissionBuilder()
            .addSpecifyUserId("u1")
            .addSpecifyRoleId("r1")
        val permission = builder.build()
        builder.addSpecifyUserId("u2").addSpecifyRoleId("r2")
        assertEquals(listOf("u1"), permission.specifyUserIds)
        assertEquals(listOf("r1"), permission.specifyRoleIds)
    }


    @Test
    fun dslBuildTest() {
        val keyboard = buildMessageKeyboard {
            renderData {
                label = "立即查看"
                visitedLabel = "已查看"
                style = 1
            }
            action {
                type = 1
                data = "payload"
                unsupportTips = "当前客户端暂不支持"
                reply = true
                enter = false
                anchor = 1
                permission {
                    type = 0
                    addSpecifyUserId("1001")
                    addSpecifyUserIds("1002", "1003")
                }
            }
        }

        assertNull(keyboard.id)
        assertEquals(
            MessageKeyboard.RenderData(
                label = "立即查看",
                visitedLabel = "已查看",
                buttonStyle = MessageKeyboardStyle.Blue
            ),
            keyboard.renderData
        )
        assertEquals(
            MessageKeyboard.Action(
                permission = MessageKeyboard.ActionPermission(
                    permissionType = MessageKeyboardActionPermissionType.SpecifiedUser,
                    specifyUserIds = listOf("1001", "1002", "1003")
                ),
                data = "payload",
                reply = true,
                enter = false,
                actionAnchor = MessageKeyboardActionAnchor.SelectImage,
                unsupportTips = "当前客户端暂不支持",
                actionType = MessageKeyboardActionType.Callback
            ),
            keyboard.action
        )
    }

    @Test
    fun chainBuildAndFromTest() {
        val source = MessageKeyboardBuilder("template-id")
            .renderData("按钮", style = 1)
            .action(
                data = "command",
                unsupportTips = "unsupport",
                permission = MessageKeyboard.ActionPermission(
                    permissionType = MessageKeyboardActionPermissionType.AllAccessible,
                )
            )
            .build()

        val copied = MessageKeyboardBuilder()
            .from(source)
            .renderData(
                MessageKeyboardRenderDataBuilder()
                    .from(source.renderData!!)
                    .visitedLabel("已点击")
                    .build()
            )
            .action(
                MessageKeyboardActionBuilder()
                    .from(source.action!!)
                    .type(2)
                    .build()
            )
            .build()

        assertEquals("template-id", copied.id)
        assertEquals("按钮", copied.renderData?.label)
        assertEquals("已点击", copied.renderData?.visitedLabel)
        assertEquals(1, copied.renderData?.buttonStyle?.value)
        assertEquals("command", copied.action?.data)
        assertEquals("unsupport", copied.action?.unsupportTips)
        assertEquals(2, copied.action?.actionType?.value)
        assertEquals(
            MessageKeyboard.ActionPermission(permissionType = MessageKeyboardActionPermissionType.AllAccessible),
            copied.action?.permission
        )
    }
}
