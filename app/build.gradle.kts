plugins {
    alias(libs.plugins.android.application)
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
        versionCode = 2
        versionName = "0.1.0-rc2"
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

    testImplementation(libs.junit4)
}
