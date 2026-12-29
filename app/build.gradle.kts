import java.util.Properties

plugins {
    alias(libs.plugins.kover)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.caffelatte23.coranto"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.caffelatte23.coranto"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    val signingDir = layout.projectDirectory.dir(providers.systemProperty("user.home").get() + "/.coranto")
    val signing = providers.fileContents(signingDir.file("signing.properties")).asText.orNull
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (signing != null) {
                val properties = Properties().apply { load(signing.reader()) }
                // `op run` は op:// の参照を解決し、同じ名前の環境変数で渡す
                val values =
                    listOf("storePassword", "keyAlias", "keyPassword").associateWith {
                        providers.environmentVariable(it).orNull ?: properties.getProperty(it)
                    }
                // 参照のままなら署名しない。`op run` を通さない check でもリリース版をビルドできる
                if (values.values.none { it.orEmpty().startsWith("op://") }) {
                    signingConfig =
                        signingConfigs.create("release") {
                            storeFile = signingDir.file("release.jks").asFile
                            storePassword = values["storePassword"]
                            keyAlias = values["keyAlias"]
                            keyPassword = values["keyPassword"]
                        }
                }
            }
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric は日本語フォント（約10MB）を直接メモリに読むので、UIテストが増えると既定の上限を超える
        unitTests.all { it.jvmArgs("-XX:MaxDirectMemorySize=1g") }
        // e2e 用のエミュレータ。Gradle が作って起動し、終わったら止める
        managedDevices.localDevices.create("pixelApi36") {
            device = "Pixel 6"
            apiLevel = 36
            systemImageSource = "google"
            testedAbi = "x86_64"
        }
    }

    buildFeatures {
        compose = true
    }

    lint {
        warningsAsErrors = true
        checkDependencies = true
    }
}

dependencies {
    implementation(project(":data"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.browser)
    implementation(libs.coroutines.android)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.serialization.json)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.work.testing)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)

    lintChecks(libs.compose.lint.checks)
}

// `gradlew check` だけで、e2e のコンパイルと R8 を通したリリース版のビルドまで確かめる
tasks.named("check") {
    dependsOn("assembleDebugAndroidTest", "assembleRelease")
}
