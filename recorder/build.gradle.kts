// Experimental call recording, used by the app's test recorder. See CallRecorder.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.ayan.dialer.recorder"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 33
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // For StateFlow (kotlinx-coroutines comes with it, as it already does in the app).
    implementation(libs.androidx.lifecycle.runtime)

    testImplementation(libs.junit)
    // On-device test of the AAC file writer (a synthetic tone; no microphone).
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
