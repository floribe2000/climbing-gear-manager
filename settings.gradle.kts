pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            // Straight from Maven Central. Looked up by its id it depends on the plugin portal, which once did not
            // find it and failed a build on main.
            if (requested.id.id == "com.github.triplet.play") {
                useModule("com.github.triplet.gradle:play-publisher:${requested.version}")
            }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "climbing-gear"

include(":core", ":contract", ":client", ":server", ":app:android", ":app:web")
