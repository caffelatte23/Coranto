plugins {
    alias(libs.plugins.kover)
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.caffelatte23.coranto.data"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        minSdk = 29
    }
    lint {
        warningsAsErrors = true
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    api(project(":core"))
    implementation(libs.okhttp)
    implementation(libs.rssparser)
    implementation(libs.jsoup)
    implementation(libs.serialization.json)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
}
