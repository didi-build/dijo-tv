plugins {
    alias(libs.plugins.dijo.android.library)
    alias(libs.plugins.dijo.android.compose)
    alias(libs.plugins.paparazzi)
}

// Settings sheet, Network page, About and help, Switch back confirm, Come back screen.
dependencies {
    implementation(project(":data:update"))
    implementation(project(":data:config"))
    implementation(project(":data:weather"))
    implementation(project(":system:homecapture"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
