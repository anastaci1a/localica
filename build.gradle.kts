plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.detekt) apply false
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
