plugins {
    alias(libs.plugins.dijo.android.library)
    alias(libs.plugins.kotlin.serialization)
}

// Checks the update manifest, downloads and verifies the APK in the background, hands it to PackageInstaller.
dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
