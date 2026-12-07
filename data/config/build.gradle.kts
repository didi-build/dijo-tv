plugins {
    alias(libs.plugins.dijo.android.library)
}

android {
    // The APK carries tv-config/config.json as its built-in config: the same file the TV fetches,
    // so the first start with no network still shows Kojo's favorites and inputs.
    sourceSets["main"].assets.srcDir(rootProject.file("tv-config"))
}

// Fetches, validates and caches the configuration from GitHub.
dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.withType<Test>().configureEach {
    systemProperty("dijo.configFile", rootProject.file("tv-config/config.json").absolutePath)
}
