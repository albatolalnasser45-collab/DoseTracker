plugins {
    id("com.android.application")
}

android {
    namespace = "com.cs526.dosetracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cs526.dosetracker"
        minSdk = 26          // Android 8.0 – needed for java.time and notification channels
        targetSdk = 35
        versionCode = 4
        versionName = "3.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // The app itself uses only the Android SDK (no external libraries).
    testImplementation("junit:junit:4.13.2")
}
