plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ofoq.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ofoq.app"
        minSdk = 26
        targetSdk = 28
        versionCode = 7
        versionName = "1.0.6"
    }

    // Let the Android Gradle Plugin create/use its local debug keystore.
    // Never commit signing keys or passwords to the repository.

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
