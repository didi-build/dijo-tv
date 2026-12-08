plugins {
    alias(libs.plugins.dijo.android.library)
}

// The TV's approximate location (Wi-Fi based), for the weather.
dependencies {
    implementation(libs.kotlinx.coroutines.core)
}
