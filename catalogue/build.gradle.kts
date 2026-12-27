import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

val releaseKeystore = System.getenv("LOCALICA_RELEASE_KEYSTORE")?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.anastaci1a.localica.catalogue"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.anastaci1a.localica.catalogue"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("LOCALICA_RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("LOCALICA_RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("LOCALICA_RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig =
                signingConfigs.getByName(if (releaseKeystore == null) "debug" else "release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    lint {
        warningsAsErrors = true
        disable += "AndroidGradlePluginVersion"
        disable += "GradleDependency"
        disable += "NewerVersionAvailable"
        disable += "OldTargetApi"
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":ui_spec"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.activity)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    testImplementation(libs.junit)
}
