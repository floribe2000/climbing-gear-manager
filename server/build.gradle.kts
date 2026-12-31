plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
    id("gear.quality")
}

kotlin {
    jvmToolchain(
        libs.versions.java
            .get()
            .toInt(),
    )
}

application {
    mainClass = "com.floribe2000.climbinggear.server.shell.ApplicationKt"
}

dependencies {
    implementation(projects.contract)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.json)
    implementation(libs.exposed.kotlinDatetime)
    implementation(libs.flyway.core)
    implementation(libs.hikari)
    implementation(libs.kermit)
    implementation(libs.kotlinx.coroutines.slf4j)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.server.authJwt)
    implementation(libs.ktor.server.bodyLimit)
    implementation(libs.ktor.server.callId)
    implementation(libs.ktor.server.callLogging)
    implementation(libs.ktor.server.conditionalHeaders)
    implementation(libs.ktor.server.contentNegotiation)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.statusPages)
    implementation(libs.logback.classic)
    runtimeOnly(platform(libs.jackson.bom))
    runtimeOnly(libs.flyway.postgresql)
    runtimeOnly(libs.logstash.logback.encoder)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.archunit)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.ktor.server.testHost)
    testImplementation(libs.testcontainers.postgresql)
}

tasks.test {
    useJUnitPlatform()
}
