pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "FitBud"

include(":app")
include(":wear")
include(":core:domain")
include(":core:ble")
include(":core:wearable")
include(":core:data")
include(":core:ui")
include(":feature:device-discovery")
include(":feature:rowing-workout")
include(":feature:strength-workout")
include(":feature:workout-history")
