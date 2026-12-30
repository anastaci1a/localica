plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

android {
    namespace = "io.github.anastaci1a.localica.ui.renderer"
    testOptions {
        targetSdk = 36
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets["test"].kotlin.srcDir("src/androidTest/kotlin")
    defaultConfig { testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
}

configurations.testImplementation { extendsFrom(configurations.androidTestImplementation.get()) }

dependencies {
    api(project(":ui_skin"))
    implementation(libs.androidx.activity)
    implementation(libs.compose.foundation)
    testImplementation(libs.archunit)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    androidTestImplementation(project(":skin_android"))
    androidTestImplementation(project(":skin_glass"))
    androidTestImplementation(libs.androidx.espresso)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test> {
    // PartsTest reads it.
    inputs.file("../docs/parts.md")
    useJUnit { excludeCategories("${android.namespace}.Phone") }
}
