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
        versionCode = 3
        versionName = "1.0.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
storeFile=file("${rootDir}/debug.keystore")
storePassword=android
keyAlias=androiddebugkey
keyPassword=android
}
android {
    signingConfigs {
        debug {
