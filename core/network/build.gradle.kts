plugins {
    alias(libs.plugins.dijo.android.library)
}

// Shared HTTP client, ETag support and the Online / Limited / Offline connectivity state.
dependencies {
    api(libs.okhttp)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.okhttp.mockwebserver)
}
