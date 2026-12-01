plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "gr.deftero.alarm"
    compileSdk = 35

    defaultConfig {
        applicationId = "gr.deftero.alarm"
        minSdk = 26
        // ΣΚΟΠΙΜΑ 28: μόνο έτσι επιτρέπει το Android σε μια εφαρμογή να ανοίγει
        // μόνη της το WiFi και να συνδέεται σε αποθηκευμένο δίκτυο.
        // Για προσωπική χρήση (sideload) είναι μια χαρά, δεν ανεβαίνει σε Play Store.
        targetSdk = 28
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Υπογραφή με το debug key ώστε το release APK να εγκαθίσταται κατευθείαν.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Αναπαραγωγή του live stream (Icecast MP3)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
}
