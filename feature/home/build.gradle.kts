plugins {
    alias(libs.plugins.dijo.android.library)
    alias(libs.plugins.dijo.android.compose)
    alias(libs.plugins.paparazzi)
    alias(libs.plugins.kotlin.serialization)
}

// Home screen, All apps drawer, Edit favorites mode, offline state.
dependencies {
    implementation(project(":data:config"))
    implementation(project(":data:weather"))
    implementation(project(":data:favorites"))
    implementation(project(":data:update"))
    implementation(project(":system:tv"))
    implementation(project(":system:media"))
    implementation(project(":system:homecapture"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
