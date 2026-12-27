import com.android.build.api.dsl.CommonExtension
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.detekt) apply false
}

subprojects {
    pluginManager.withPlugin("io.gitlab.arturbosch.detekt") {
        configure<DetektExtension> {
            config.setFrom(rootProject.file("gradle/detekt.yml"))
            buildUponDefaultConfig = true
            source.setFrom("src")
        }
    }
    pluginManager.withPlugin("org.jetbrains.kotlin.android") {
        configure<KotlinAndroidProjectExtension> { jvmToolchain(17) }
        extensions.configure<CommonExtension<*, *, *, *, *, *>>("android") {
            compileSdk = 36
            defaultConfig { minSdk = 26 }
            lint {
                warningsAsErrors = true
                disable +=
                    setOf(
                        "AndroidGradlePluginVersion",
                        "GradleDependency",
                        "NewerVersionAvailable",
                        "OldTargetApi",
                    )
            }
        }
    }
}

val ktfmt: Configuration by configurations.creating {
    attributes {
        attribute(
            Bundling.BUNDLING_ATTRIBUTE,
            objects.named(Bundling::class.java, Bundling.SHADOWED),
        )
    }
}

dependencies { ktfmt(libs.ktfmt) }

val kotlinFiles = fileTree(rootDir)

kotlinFiles.include("**/*.kt", "**/*.kts")

kotlinFiles.exclude("**/build/**", "**/.gradle/**")

fun ktfmtTask(name: String, vararg options: String) {
    tasks.register<JavaExec>(name) {
        classpath = ktfmt
        mainClass = "com.facebook.ktfmt.cli.Main"
        args("--kotlinlang-style", *options)
        argumentProviders.add(CommandLineArgumentProvider { kotlinFiles.map { it.path } })
    }
}

ktfmtTask("ktfmtCheck", "--dry-run", "--set-exit-if-changed")

ktfmtTask("ktfmtFormat")
