plugins {
    alias(libs.plugins.dijo.android.library)
    alias(libs.plugins.kotlin.serialization)
}

// Fetches and caches Open-Meteo weather for the configured location.
dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
