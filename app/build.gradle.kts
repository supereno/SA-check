plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.sacheck"
    compileSdk = 34
    defaultConfig { applicationId = "com.example.sacheck"; minSdk = 31; targetSdk = 34; versionCode = 13; versionName = "1.6" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
}
