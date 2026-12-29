// ktlint and detekt for every module. Both run as part of `check`.
plugins {
    id("org.jlleitschuh.gradle.ktlint")
    id("dev.detekt")
}

ktlint {
    version.set(catalog.version("ktlint"))
    filter {
        exclude(generatedSources())
    }
}

detekt {
    buildUponDefaultConfig.set(true)
    config.setFrom(rootProject.file("config/detekt.yml"))
    source.setFrom(files("src", "build.gradle.kts"))
}
