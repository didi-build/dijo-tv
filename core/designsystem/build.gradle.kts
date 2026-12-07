plugins {
    alias(libs.plugins.dijo.android.library)
    alias(libs.plugins.dijo.android.compose)
}

// Design tokens from the canvas, theme, tiles, sheets and focus styles.
dependencies {
    implementation(libs.androidx.core.ktx)
}
