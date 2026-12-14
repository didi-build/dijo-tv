pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "dijo-tv"

include(
    ":app",
    ":feature:home",
    ":feature:settings",
    ":system:homecapture",
    ":system:location",
    ":system:tv",
    ":system:media",
    ":data:config",
    ":data:favorites",
    ":data:preferences",
    ":data:weather",
    ":data:update",
    ":core:model",
    ":core:network",
    ":core:designsystem",
)
