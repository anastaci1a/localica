plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.detekt)
}

android { namespace = "io.github.anastaci1a.localica.skin.glass" }

dependencies {
    api(project(":ui_skin"))
    implementation(project(":skin_android"))
    implementation(libs.compose.foundation)
    testImplementation(libs.junit)
}

// ScatterTest reads them.
tasks.withType<Test> { inputs.files(fileTree("..") { include("*/src/main/**/*.kt") }) }
