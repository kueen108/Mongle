// Android 앱과 따로 도는 빌드다. 그림과 규칙과 화면은 ../app의 소스를 그대로 읽고, 기기에 닿는 일만 여기서 새로 짠다.
plugins {
    kotlin("multiplatform") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "MongleKit"
            isStatic = true
            binaryOption("bundleId", "com.kokomasoft.mongle.kit")
        }
    }
    sourceSets {
        iosMain {
            for (part in listOf("core", "art", "ai", "ui")) kotlin.srcDir("../app/src/main/java/com/kokomasoft/mongle/$part")
            dependencies {
                implementation("org.jetbrains.compose.ui:ui:1.13.0")
                implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
                implementation("org.jetbrains.compose.animation:animation:1.13.0")
                implementation("org.jetbrains.compose.material3:material3:1.13.0")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
        }
    }
}
