plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(
        libs.versions.java
            .get()
            .toInt(),
    )
}

dependencies {
    implementation(libs.gradle.android)
    implementation(libs.gradle.compose)
    implementation(libs.gradle.composeCompiler)
    implementation(libs.gradle.detekt)
    implementation(libs.gradle.kotest)
    implementation(libs.gradle.kotlin)
    implementation(libs.gradle.kotlinSerialization)
    implementation(libs.gradle.kover)
    implementation(libs.gradle.ksp)
    implementation(libs.gradle.ktlint)
    implementation(libs.gradle.room)

    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotest.runner.junit5)
}

ktlint {
    version.set(libs.versions.ktlint.asProvider())
    filter {
        exclude { it.file.path.contains("/build/") }
    }
}

tasks.test {
    useJUnitPlatform()
}
