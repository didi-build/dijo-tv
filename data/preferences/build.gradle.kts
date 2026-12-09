plugins {
    alias(libs.plugins.dijo.android.library)
}

// Choices made on the TV in Settings: the home screen theme (and Developer mode, M8 step 5).
dependencies {
    api(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":core:model"))
}
