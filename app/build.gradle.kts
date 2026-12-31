plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.ayan.dialer"
    // Current Compose needs compileSdk 37.1+, so compile against the latest stable, 37.2.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.ayan.dialer"
        // Built for one phone: Galaxy F62 on Android 13 (API 33).
        minSdk = 33
        targetSdk = 37
        versionCode = 23
        versionName = "0.15.4"
        // Real calls through the InCallService, and the default phone app role (phase 3).
        buildConfigField("boolean", "REAL_CALLS", "true")
        // Call recording (the :recorder module); off only in the noRecorder build.
        buildConfigField("boolean", "RECORDING", "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Sideloaded only: release builds are signed with the debug key for now.
            signingConfig = signingConfigs.getByName("debug")
        }
        // Release without call recording, for other phones (see src/noRecorder/AndroidManifest.xml).
        create("noRecorder") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            versionNameSuffix = "-no-recorder"
            buildConfigField("boolean", "RECORDING", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":recorder"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    testImplementation(libs.junit)
}
