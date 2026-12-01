plugins {
    id("com.android.application")
}

val releaseStoreFile = providers.environmentVariable("TABLET_RELEASE_STORE_FILE").orNull
val releaseStorePassword = providers.environmentVariable("TABLET_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("TABLET_RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("TABLET_RELEASE_KEY_PASSWORD").orNull
val releaseSigningReady = !releaseStoreFile.isNullOrBlank()
        && !releaseStorePassword.isNullOrBlank()
        && !releaseKeyAlias.isNullOrBlank()
        && !releaseKeyPassword.isNullOrBlank()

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

    if (releaseSigningReady) {
        signingConfigs {
            create("release") {
                storeFile = file(requireNotNull(releaseStoreFile))
                storePassword = requireNotNull(releaseStorePassword)
                keyAlias = requireNotNull(releaseKeyAlias)
                keyPassword = requireNotNull(releaseKeyPassword)
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // Keep the existing debug variant behavior unchanged.
        }
        getByName("release") {
            isDebuggable = false
            // Keep shrinking disabled until WebRTC, Accessibility and MediaProjection
            // have dedicated minification regression coverage.
            isMinifyEnabled = false
            isShrinkResources = false
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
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
