plugins {
    alias(libs.plugins.dijo.android.library)
}

// Fetches, validates and caches the configuration from GitHub.
dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:model"))
}
