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
        versionCode = 2
        versionName = "0.1.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}