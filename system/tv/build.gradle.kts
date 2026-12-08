plugins {
    alias(libs.plugins.dijo.android.library)
}

// Lists installed TV apps and HDMI inputs, builds launch and input-switch intents.
dependencies {
    implementation(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
}
