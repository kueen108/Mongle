import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 업로드 키는 저장소 밖에 둔다. keystore.properties: storeFile, storePassword, keyAlias, keyPassword
val upload = Properties().apply { rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load) }

android {
    namespace = "com.kokomasoft.mongle"
    compileSdk = 36

    defaultConfig {
        // 갈라져 나온 앱은 -Pmongle.appId로 자기 이름을 쓴다.
        applicationId = providers.gradleProperty("mongle.appId").getOrElse("com.kokomasoft.mongle")
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.8"
        // 스토어에 내기 전에 gradle.properties에서 채운다.
        buildConfigField("String", "REPORT_URL", "\"${providers.gradleProperty("mongle.reportUrl").getOrElse("")}\"")
        buildConfigField("String", "SOURCE_URL", "\"${providers.gradleProperty("mongle.sourceUrl").getOrElse("")}\"")
        buildConfigField("String", "PRIVACY_URL", "\"${providers.gradleProperty("mongle.privacyUrl").getOrElse("")}\"")
    }
    signingConfigs {
        if (!upload.isEmpty) create("upload") {
            storeFile = rootProject.file(upload.getProperty("storeFile"))
            storePassword = upload.getProperty("storePassword")
            keyAlias = upload.getProperty("keyAlias")
            keyPassword = upload.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            // 업로드 키가 없으면 폰에 바로 깔아 볼 수 있게 debug 키로 서명한다.
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // 앱 안에서 언어를 바꿀 수 있으므로 모든 언어를 함께 내려준다.
    bundle { language { enableSplit = false } }
    buildFeatures { compose = true; buildConfig = true }
}

// 빠뜨린 채로 스토어용 파일을 만들면 알려 준다.
tasks.matching { it.name == "bundleRelease" }.configureEach {
    val missing = listOf("mongle.reportUrl", "mongle.privacyUrl", "mongle.sourceUrl").filter { providers.gradleProperty(it).getOrElse("").isBlank() } +
        listOfNotNull("keystore.properties".takeIf { upload.isEmpty })
    doLast { if (missing.isNotEmpty()) logger.warn("출시 전에 채울 것: ${missing.joinToString()}") }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.work)
    implementation(libs.androidx.browser)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.serialization)
    testImplementation(libs.junit)
}
