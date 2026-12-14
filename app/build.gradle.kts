import java.util.Properties

plugins {
    alias(libs.plugins.dijo.android.application)
    alias(libs.plugins.dijo.android.compose)
}

// Version comes from the release tag (vX.Y.Z), passed as -Pdijo.version=X.Y.Z by CI. Local builds are 0.1.0.
val appVersion = AppVersion.parse(providers.gradleProperty("dijo.version").getOrElse("0.1.0"))

android {
    namespace = "app.dijo.tv"
    buildFeatures.buildConfig = true
    defaultConfig {
        applicationId = "app.dijo.tv"
        versionCode = appVersion.code
        versionName = appVersion.name
    }

    // Release signing only when the key is provided (CI secrets, never the repo). See ARCHITECTURE.md 10.3.
    val keystorePath = providers.environmentVariable("DIJO_KEYSTORE_PATH").orNull
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("DIJO_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("DIJO_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("DIJO_KEY_PASSWORD").get()
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }
}

// update.json for the release (release.yml): -Pdijo.apkUrl is where the release will serve the APK.
tasks.register<WriteUpdateManifest>("writeUpdateManifest") {
    dependsOn("assembleRelease")
    apkDir.set(layout.buildDirectory.dir("outputs/apk/release"))
    versionName.set(appVersion.name)
    apkUrl.set(providers.gradleProperty("dijo.apkUrl"))
    output.set(layout.buildDirectory.file("release/update.json"))
}

dependencies {
    implementation(project(":feature:home"))
    implementation(project(":feature:settings"))
    implementation(project(":core:network"))
    implementation(project(":data:config"))
    implementation(project(":data:favorites"))
    implementation(project(":data:preferences"))
    implementation(project(":data:weather"))
    implementation(project(":data:update"))
    implementation(project(":system:homecapture"))
    implementation(project(":system:location"))
    implementation(project(":system:tv"))
    implementation(project(":system:media"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.profileinstaller)
}
