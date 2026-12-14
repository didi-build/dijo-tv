plugins {
    alias(libs.plugins.dijo.android.library)
}

// Reads what other apps are playing (Android's media sessions) and sends them play and pause;
// opens Spotify on a playlist. Needs notification access, which the TV owner grants.
dependencies {
    implementation(libs.androidx.core.ktx)
}
