plugins {
    base
    id("gear.quality")
}

// "quick" and "full" from docs/CI.md: CI and local runs use the same definition of green.
tasks.named("check") {
    dependsOn(gradle.includedBuild("build-logic").task(":test"))
}

tasks.register("fullCheck") {
    group = "verification"
    description = "Everything CI checks before a merge, except the Docker jobs."
    dependsOn(
        "check",
        subprojects.filter { it.buildFile.exists() }.map { "${it.path}:check" },
        ":app:android:assembleDebug",
        ":app:android:lintDebug",
        ":app:web:wasmJsBrowserDistribution",
        ":server:installDist",
    )
}
