import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("gear.kmp-library")
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.room)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        // Compose refuses to run browser tests without an executable.
        binaries.executable()
    }

    android {
        androidResources.enable = true
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.contract)
            api(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.resources)
            implementation(libs.compose.ui)
            implementation(libs.kermit)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.core)
            implementation(libs.ktor.client.core)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.navigation3.ui)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.navigationevent.compose)
            api(libs.androidx.room.runtime)
        }
        androidMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.work.runtime)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.oidc.appsupport)
        }
        jvmMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        wasmJsMain.dependencies {
            implementation(libs.androidx.sqlite.web)
            implementation(libs.ktor.client.js)
            npm("climbing-gear-sqlite-worker", layout.projectDirectory.dir("sqlite-worker").asFile)
        }
        commonTest.dependencies {
            implementation(libs.compose.ui.test)
            implementation(libs.ktor.client.mock)
        }
        // Needs a database, which the Android tests on the host cannot open.
        listOf(jvmTest, wasmJsTest).forEach { it.configure { kotlin.srcDir("src/databaseTest/kotlin") } }
        jvmTest.dependencies {
            implementation(libs.androidx.room.testing)
            implementation(libs.archunit)
            // Gives the tests a main thread, which is the one that Compose clicks and draws on.
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

compose.resources {
    packageOfResClass = "com.floribe2000.climbinggear.client.resources"
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    listOf("kspAndroid", "kspJvm", "kspWasmJs").forEach { add(it, libs.androidx.room.compiler) }
}
