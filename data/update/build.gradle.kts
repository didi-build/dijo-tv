plugins {
    alias(libs.plugins.dijo.android.library)
}

// Checks the update manifest, downloads and verifies the APK in the background, hands it to PackageInstaller.
dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
