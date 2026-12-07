plugins {
    alias(libs.plugins.dijo.android.library)
}

// Checks the update manifest, downloads and verifies the APK in the background, hands it to PackageInstaller.
dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:model"))
}
