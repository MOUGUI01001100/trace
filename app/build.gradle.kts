plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.lahcen.trace"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lahcen.trace"
        minSdk = 33
        targetSdk = 35
        // Each GitHub build gets a higher version so it installs as an update.
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = run
        versionName = "0.$run"
        // Phones only, 64-bit ARM (every phone from the last several years). Leaving out 32-bit and emulator
        // libraries makes the APK several MB smaller. Add "armeabi-v7a" back if an old 32-bit phone needs Trace.
        ndk { abiFilters += listOf("arm64-v8a") }
        // Device tests (devices.yml) run on x86_64 emulators: built with -Pemulator only, never in the APK people get.
        if (project.hasProperty("emulator")) ndk { abiFilters += listOf("x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release key lives only in GitHub secrets (TRACE_KEYSTORE_B64, TRACE_KEYSTORE_PASSWORD, TRACE_KEY_ALIAS);
    // build.yml writes it to release.jks for the build. Nothing secret is in the repo.
    signingConfigs {
        create("release") {
            val ks = file("release.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("TRACE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TRACE_KEY_ALIAS") ?: "trace-release"
                keyPassword = System.getenv("TRACE_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // R8: drop unused code and resources to make the APK smaller (not for device tests, which need every class).
            val forTests = project.hasProperty("emulator")
            isMinifyEnabled = !forTests
            isShrinkResources = !forTests
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The APK people install: not debuggable (much faster Compose), shrunk by R8, with a baseline
        // profile so start-up and first scrolls are compiled ahead of time. Same key as before, so it
        // Signed with the private release key from GitHub secrets.
        release {
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    // The similarity model is read straight from the APK, so it mustn't be compressed.
    androidResources { noCompress += "tflite" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // The screenshot tests draw many full screens; the default 512 MB ran out now and then.
        unitTests.all {
            it.maxHeapSize = "2g"
            // A fresh JVM every 6 test classes (every class was too slow): the screenshot classes draw dozens of full screens, and memory left
            // over from one class ran the next out of memory now and then.
            it.setForkEvery(6)
            it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; showStackTraces = true }
        }
    }
    // Lint runs as its own CI check (not inside every release build), so a warning never blocks an APK.
    // ProduceStateDoesNotAssignValue: wrongly flags every produceState here (they all assign value) with Kotlin 2.1.
    lint { disable += "ProduceStateDoesNotAssignValue"; checkReleaseBuilds = false; abortOnError = true; textReport = true; textOutput = file("build/reports/lint-results-release.txt"); explainIssues = false }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.10.1")
    // Splash that glides into home, and the start-up profile installed even on APKs from GitHub (not only Play).
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Installs the baseline profile (app/src/main/baseline-prof.txt + the libraries' own) on first launch.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    // In-app camera viewfinder
    val camerax = "1.4.2"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // Read text in photos, on the phone. Play-services version: the model comes with Google Play
    // (downloaded at install, see the manifest), not inside the APK — several MB smaller.
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    // Spot objects and describe photos, on the phone
    implementation("com.google.mlkit:object-detection:17.0.2")
    implementation("com.google.android.gms:play-services-mlkit-image-labeling:16.0.8")
    // "Plain background" in the editor: cuts the main object out, on the phone.
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    // Ads (AdMob) and the consent form needed in the EU/UK
    implementation("com.google.android.gms:play-services-ads:24.3.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    // The ads library swaps in an empty Guava "listenablefuture"; CameraX needs the real ListenableFuture.
    implementation("com.google.guava:guava:33.4.8-android")
    // WebView profiles, for incognito's separate signed-out session
    implementation("androidx.webkit:webkit:1.13.0")
    // "All" sorted by how much each result looks like your photo: a small picture-embedding model, on the phone.
    // The model file (mobilenet_v3_small.tflite) is downloaded by CI into app/src/main/assets.
    implementation("com.google.mediapipe:tasks-vision:0.10.21")
    // Pull-to-refresh around the results pages
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // Unit tests (app/src/test): plain JVM, run by CI before each build.
    testImplementation("junit:junit:4.13.2")
    // Starts the real MainActivity in a simulated Android, to catch start-up crashes in CI.
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("androidx.test:core:1.6.1")

    // Device tests (app/src/androidTest): the real app on emulated phones of different sizes (devices.yml).
    androidTestImplementation(bom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Smoother screens: Compose skips redrawing parts whose inputs didn't change (see compose-stability.conf).
composeCompiler {
    stabilityConfigurationFiles.add(project.layout.projectDirectory.file("compose-stability.conf"))
}
