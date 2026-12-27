plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

val releaseKeystore = System.getenv("LOCALICA_RELEASE_KEYSTORE")?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.anastaci1a.localica.catalogue"
    defaultConfig {
        applicationId = "io.github.anastaci1a.localica.catalogue"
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
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":ui_spec"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.activity)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    testImplementation(libs.junit)
}
