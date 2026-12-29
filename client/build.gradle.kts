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
            api(libs.androidx.room.runtime)
        }
        androidMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        jvmMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        wasmJsMain.dependencies {
            implementation(libs.androidx.sqlite.web)
            npm("climbing-gear-sqlite-worker", layout.projectDirectory.dir("sqlite-worker").asFile)
        }
        commonTest.dependencies {
            implementation(libs.compose.ui.test)
        }
        jvmTest.dependencies {
            implementation(libs.archunit)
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
