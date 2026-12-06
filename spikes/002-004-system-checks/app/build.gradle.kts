plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The update test builds the same app three times (v3, then v2 containing v3, then v1 containing v2).
// See build-chain.sh. -PspikeVersion picks the version; -PkeystorePath signs all three with one key.
val spikeVersion = (project.findProperty("spikeVersion") as String?)?.toInt() ?: 1
val keystorePath = project.findProperty("keystorePath") as String?

android {
    namespace = "com.dijo.spike.system"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.dijo.spike.system"
        minSdk = 26
        targetSdk = 35
        versionCode = spikeVersion
        versionName = "v$spikeVersion"
        buildConfigField("int", "SPIKE_VERSION", spikeVersion.toString())
    }
    signingConfigs {
        create("spike") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = "spike-only"
                keyAlias = "spike"
                keyPassword = "spike-only"
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (keystorePath != null) signingConfigs.getByName("spike") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += "apk" }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.core:core-ktx:1.15.0")
}
