plugins {
    alias(libs.plugins.kover)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint)
}

dependencies {
    api(libs.jsoup)
    testImplementation(libs.junit4)
}

lint {
    warningsAsErrors = true
}

kover {
    reports {
        verify {
            rule {
                minBound(98)
            }
        }
    }
}
