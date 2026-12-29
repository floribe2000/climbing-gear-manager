import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("gear.kmp-library")
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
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
        }
        commonTest.dependencies {
            implementation(libs.compose.ui.test)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.archunit)
        }
    }
}

compose.resources {
    packageOfResClass = "com.floribe2000.climbinggear.client.resources"
}
