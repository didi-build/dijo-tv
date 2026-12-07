plugins {
    alias(libs.plugins.dijo.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

// Config schema, validation and the update manifest model. Pure Kotlin: no Android imports.
dependencies {
    implementation(libs.kotlinx.serialization.json)
}

// The config tests also check the real tv-config/config.json, so a bad edit fails CI before it reaches the TV.
tasks.test {
    systemProperty("dijo.configFile", rootProject.file("tv-config/config.json").absolutePath)
    inputs.file(rootProject.file("tv-config/config.json"))
}
