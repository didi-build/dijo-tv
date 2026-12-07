plugins {
    alias(libs.plugins.dijo.android.library)
}

// The accessibility service that brings dijo-tv forward on Home.
dependencies {
    implementation(libs.kotlinx.coroutines.core)
}
