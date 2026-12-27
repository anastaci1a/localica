plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.detekt)
}

android { namespace = "io.github.anastaci1a.localica.ui.skin" }

dependencies {
    api(project(":ui_spec"))
    api(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    testImplementation(libs.junit)
}
