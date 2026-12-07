plugins {
    alias(libs.plugins.dijo.android.library)
}

// Fetches and caches Open-Meteo weather for the configured location.
dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:model"))
}
