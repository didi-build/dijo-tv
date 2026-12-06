plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dijo.spike.hybrid"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.dijo.spike.hybrid"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "spike-001"
    }
    buildTypes {
        release {
            // Measured as a release build (optimized), signed with the debug key for sideloading.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":kit"))
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
}
