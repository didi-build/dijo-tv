plugins {
    alias(libs.plugins.dijo.android.library)
}

// Kojo's favorites and their order, stored on the TV; seeded from config on first run; the launch log behind Recent.
dependencies {
    api(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":data:config"))
    implementation(project(":core:model"))
}
