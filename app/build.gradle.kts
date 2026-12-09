plugins {
    id("com.android.application")
}

android {
    namespace = "com.vidiftmax.aibridgebrowser"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.vidiftmax.aibridgebrowser"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
    testImplementation("junit:junit:4.13.2")
    // Android's org.json methods are stubs in local JVM tests; use the real JSON implementation.
    testImplementation("org.json:json:20240303")
}
