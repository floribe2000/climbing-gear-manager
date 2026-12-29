// ktlint and detekt for every module, as part of `check`, and test coverage.
plugins {
    id("org.jlleitschuh.gradle.ktlint")
    id("dev.detekt")
    id("org.jetbrains.kotlinx.kover")
}

ktlint {
    version.set(catalog.version("ktlint"))
    filter {
        exclude(generatedSources())
    }
}

kover {
    currentProject {
        // The same tests run on the JVM, so running them again adds time but no coverage.
        instrumentation { disabledForTestTasks.add("testAndroidHostTest") }
    }
}

detekt {
    buildUponDefaultConfig.set(true)
    config.setFrom(rootProject.file("config/detekt.yml"))
    source.setFrom(files("src", "build.gradle.kts"))
}
