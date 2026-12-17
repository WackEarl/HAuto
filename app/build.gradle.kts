plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

android {
    lint {
        // Voice search is intentionally unsupported: actions must never be
        // triggered by free-form voice input, only by whitelisted menu entries.
        disable += setOf("MissingIntentFilterForMediaSearch", "MissingOnPlayFromSearch")
    }

    namespace = "com.wackearl.hauto"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.wackearl.hauto"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.1.0-rc4"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media)
    implementation(libs.androidx.recyclerview)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
}
