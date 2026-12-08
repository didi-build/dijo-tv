// Standalone spike project: not part of the launcher build (see docs/spikes/005-pwa-tv-wrapper.md).
pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: Maven Central rate-limits shared build machines.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: Maven Central rate-limits shared build machines.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "pwa-wrapper"
