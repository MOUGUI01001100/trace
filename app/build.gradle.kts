plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.lahcen.trace"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lahcen.trace"
        minSdk = 33
        targetSdk = 34
        // Each GitHub build gets a higher version so it installs as an update.
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = run
        versionName = "0.$run"
        // Phones only: 64-bit and 32-bit ARM. Leaves out emulator (x86) libraries, which are a big part of the size.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // One fixed key for every build, so new APKs update the installed app.
    signingConfigs {
        getByName("debug") {
            storeFile = file("trace.keystore")
            storePassword = "tracepass"
            keyAlias = "trace"
            keyPassword = "tracepass"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // R8: drop unused code and resources to make the APK smaller.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // In-app camera viewfinder
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // Read text in photos, on the phone (bundled model, works offline)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Spot objects and describe photos, on the phone
    implementation("com.google.mlkit:object-detection:17.0.2")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    // "Plain background" in the editor: cuts the main object out, on the phone.
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    // Pull-to-refresh around the results pages
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    // Real background blur for Liquid Glass (RenderEffect on Android 12+)
    implementation("dev.chrisbanes.haze:haze:1.1.1")
}
