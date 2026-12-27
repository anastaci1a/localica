plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.detekt)
}

dependencies { testImplementation(libs.junit) }

// The check command calls the tests by the name they have in an Android module.
tasks.register("testDebugUnitTest") { dependsOn("test") }
