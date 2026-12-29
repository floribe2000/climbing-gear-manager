plugins {
    base
    id("gear.quality")
}

dependencies {
    // Coverage of all modules in one report. The app modules only have entry points.
    listOf(projects.core, projects.contract, projects.client, projects.server).forEach { kover(it) }
}

kover {
    reports {
        filters {
            excludes {
                // Written by Room, Compose and the serialization plugin.
                annotatedBy("*Generated*")
                classes("*.client.resources.*", "*\$\$serializer", "*_Impl", "*_Impl\$*", "*ComposableSingletons*")
            }
        }
    }
}

// "quick" and "full" from docs/CI.md: CI and local runs use the same definition of green.
tasks.named("check") {
    dependsOn(gradle.includedBuild("build-logic").task(":check"))
}

tasks.register("fullCheck") {
    group = "verification"
    description = "Everything CI builds and tests before a merge, except the emulator tests."
    dependsOn(
        "check",
        subprojects.filter { it.buildFile.exists() }.map { "${it.path}:check" },
        ":app:android:assembleDebug",
        ":app:android:lintDebug",
        ":app:web:wasmJsBrowserDistribution",
        ":server:installDist",
    )
}
