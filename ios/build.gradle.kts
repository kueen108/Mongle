import java.util.Properties

// Android 앱과 따로 도는 빌드다. 그림과 규칙과 화면은 ../app의 소스를 그대로 읽고, 기기에 닿는 일만 여기서 새로 짠다.
plugins {
    kotlin("multiplatform") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

// 신고와 안내 주소는 Android와 같은 ../gradle.properties에서 읽는다.
val config = tasks.register("config") {
    val from = file("../gradle.properties"); val to = layout.buildDirectory.dir("config")
    inputs.file(from); outputs.dir(to)
    doLast {
        val p = Properties().apply { from.inputStream().use(::load) }
        fun line(name: String, key: String) = "    const val $name = \"${p.getProperty(key, "")}\"\n"
        to.get().asFile.apply { mkdirs() }.resolve("Config.kt").writeText(
            "package com.kokomasoft.mongle.platform\n\nobject Config {\n" + line("REPORT_URL", "mongle.reportUrl") + line("PRIVACY_URL", "mongle.privacyUrl") + line("SOURCE_URL", "mongle.sourceUrl") + "}\n",
        )
    }
}

val shared = tasks.register<Copy>("sharedTests") {
    from("../app/src/test/java/com/kokomasoft/mongle") { include("LifeTest.kt", "PetEngineTest.kt", "RoamTest.kt", "BuddyTest.kt", "WordsTest.kt", "SongTest.kt", "PainterTest.kt", "KeepsakeTest.kt", "GamesTest.kt") }
    into(layout.buildDirectory.dir("tests"))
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
            kotlin.srcDir(config)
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
        iosTest {
            // Android의 테스트 가운데 JVM에 기대지 않는 것은 iOS에서도 그대로 돌린다.
            kotlin.srcDir(shared)
            dependencies { implementation(kotlin("test")) }
        }
    }
}

// 테스트에는 앱 묶음이 없으므로 번역 파일을 실행 파일 옆에 둔다.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    val beside = layout.buildDirectory.dir("bin/iosSimulatorArm64/debugTest/lang"); val from = file("../app/src/main/resources/lang")
    environment("SIMCTL_CHILD_APP_DIR", file("../app").canonicalPath)
    doFirst { from.copyRecursively(beside.get().asFile, overwrite = true) }
}
