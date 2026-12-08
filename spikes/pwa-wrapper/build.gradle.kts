import java.util.Properties

plugins {
    id("com.android.application") version "8.9.1"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}

// Per-PWA values, written by prepare.py. The template itself never changes per PWA.
val pwaDir = layout.projectDirectory.dir("build/pwa")
val pwa = Properties().apply {
    val f = pwaDir.file("config.properties").asFile
    check(f.exists()) { "Run prepare.py <url> first; it writes ${f.path}" }
    f.inputStream().use { load(it) }
}

fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.dijo.pwa"
    compileSdk = 35

    defaultConfig {
        applicationId = pwa.getProperty("packageId")
        minSdk = 24
        targetSdk = 35
        versionCode = pwa.getProperty("versionCode", "1").toInt()
        versionName = "spike-" + pwa.getProperty("versionCode", "1")
        buildConfigField("String", "START_URL", quoted(pwa.getProperty("startUrl")))
        buildConfigField("String", "ALLOWED_HOSTS", quoted(pwa.getProperty("allowedHosts")))
        buildConfigField("boolean", "BLOCK_ADS", pwa.getProperty("blockAds", "true"))
    }

    sourceSets["main"].res.srcDir(pwaDir.dir("res"))
    sourceSets["main"].assets.srcDir(pwaDir.dir("assets"))

    buildFeatures { buildConfig = true }

    buildTypes {
        release {
            // Spike only: signed with this machine's debug key so it can be sideloaded.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
}
