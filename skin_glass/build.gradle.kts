plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

android {
    namespace = "io.github.anastaci1a.localica.skin.glass"
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    api(project(":ui_skin"))
    implementation(project(":skin_android"))
    implementation(libs.compose.foundation)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test> {
    // ScatterTest reads them.
    inputs.files(fileTree("..") { include("*/src/main/**/*.kt") })
    // Without it Robolectric draws no blur.
    systemProperty("robolectric.pixelCopyRenderMode", "hardware")
    // Each picture takes memory outside of the heap, so a full heap would come too late.
    jvmArgs("-XX:+UseG1GC", "-XX:G1PeriodicGCInterval=1000")
}
