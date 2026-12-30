plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

android {
    namespace = "io.github.anastaci1a.localica.ui.renderer"
    testOptions { targetSdk = 36 }
    defaultConfig { testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
}

dependencies {
    api(project(":ui_skin"))
    implementation(libs.androidx.activity)
    implementation(libs.compose.foundation)
    testImplementation(project(":skin_android"))
    testImplementation(project(":skin_glass"))
    testImplementation(libs.archunit)
    testImplementation(libs.junit)
    androidTestImplementation(project(":skin_android"))
    androidTestImplementation(project(":skin_glass"))
    androidTestImplementation(libs.androidx.espresso)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.manifest)
}

// PartsTest reads it.
tasks.withType<Test> { inputs.file("../docs/parts.md") }
