import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

buildscript {
    // ビルドの道具が引く古い版に既知の脆弱性があるので、直った版にそろえる。上流が上げたら消す。アプリには入らない
    val patchedTools by extra(
        listOf(
            "com.google.guava:guava:33.7.2-jre",
            "org.apache.commons:commons-lang3:3.18.0",
            "org.apache.httpcomponents:httpclient:4.5.14",
            "org.bitbucket.b_c:jose4j:0.9.6",
            "org.bouncycastle:bcpkix-jdk18on:1.85",
            "org.bouncycastle:bcprov-jdk18on:1.85",
            "org.bouncycastle:bcutil-jdk18on:1.85",
            "org.freemarker:freemarker:2.3.35",
            "org.jdom:jdom2:2.0.6.1",
        ),
    )
    configurations.classpath { resolutionStrategy.force(patchedTools) }
}

plugins {
    alias(libs.plugins.kover)
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless)
}

val patchedTools: List<String> by extra
allprojects {
    configurations.configureEach { resolutionStrategy.force(patchedTools) }
}

// ktlint はファイル単位で全モジュールを見る（AGP 内蔵 Kotlin のソースセットに依存しない）
spotless {
    val ktlint =
        libs.versions.ktlint.cli
            .get()
    kotlin {
        target("*/src/**/*.kt")
        ktlint(ktlint).customRuleSets(listOf("io.nlopez.compose.rules:ktlint:${libs.versions.compose.rules.get()}"))
    }
    kotlinGradle {
        target("*.gradle.kts", "*/*.gradle.kts")
        ktlint(ktlint)
    }
    format("misc") {
        target("*.md", "*.toml", "*.pkl", "docs/**/*.md", "config/**/*.yml", ".github/**/*.yml", "*/src/**/*.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// 全モジュール共通の静的チェック。`./gradlew check` で全部走る
subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt.yml"))
        source.setFrom("src")
    }

    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors = true
    }
}

dependencies {
    kover(project(":core"))
    kover(project(":data"))
    kover(project(":app"))
}
