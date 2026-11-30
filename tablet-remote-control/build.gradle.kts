plugins {
    id("com.android.application")
}

android {
    namespace = "com.vidiftmax.tabletremotecontrol"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.vidiftmax.tabletremotecontrol"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += setOf("arm64-v8a", "armeabi-v7a")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("io.github.webrtc-sdk:android:150.7871.09")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
