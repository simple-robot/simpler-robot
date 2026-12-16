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

plugins {
    id("simbot.kotlin-multiplatform")
    id("simbot.kotlin-multiplatform-abi-convention")
    kotlin("plugin.serialization")
    alias(libs.plugins.dokka)
    id("simbot-maven-publish")
}

configJavaCompileWithModule("simbot.core")

kotlin {
    configKotlinJvm(JVMConstants.KT_JVM_TARGET_VALUE)

    configWeb()

    // tier1
    applyTier123()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        // TODO 伴生扩展会使产物带有预发布标记。待该限制解除且需要扩展语法时恢复以下配置。
        // freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
    }

    sourceSets {
        commonMain {
            dependencies {
                api(project(":simbot-commons:simbot-common-annotations"))
                implementation(project(":simbot-commons:simbot-common-collection"))

                api(project(":simbot-api"))
                api(libs.kotlinx.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.kotlinx.serialization.json)
            }
        }

        jvmTest {
            dependencies {
                implementation(project(":simbot-api"))
                implementation(kotlin("test-junit5"))
                implementation(libs.kotlinx.coroutines.reactor)
                implementation(libs.reactor.core)
            }
        }
    }
}
