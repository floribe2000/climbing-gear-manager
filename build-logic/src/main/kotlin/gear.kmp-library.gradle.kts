import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// Kotlin Multiplatform library for Android, JVM and the browser, with Kotest on every target.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("io.kotest")
    id("gear.quality")
}

kotlin {
    jvmToolchain(catalog.version("java").toInt())

    compilerOptions {
        // Still marked as beta by Kotlin, but Room cannot do without it.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    jvm()

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            testTask {
                useKarma { useChromeHeadless() }
            }
        }
    }

    android {
        namespace = "com.floribe2000.climbinggear." + project.name
        compileSdk {
            version =
                release(catalog.version("android-compileSdk").toInt()) {
                    minorApiLevel = catalog.version("android-compileSdkMinor").toInt()
                }
        }
        minSdk = catalog.version("android-minSdk").toInt()
        withHostTest { }
    }

    sourceSets {
        commonTest.dependencies {
            implementation(catalog.library("kotest-engine"))
            implementation(catalog.library("kotest-assertions"))
            implementation(catalog.library("kotest-property"))
            implementation(catalog.library("kotlinx-coroutines-test"))
        }
        jvmTest.dependencies {
            implementation(catalog.library("kotest-runner-junit5"))
        }
        getByName("androidHostTest").dependencies {
            implementation(catalog.library("kotest-runner-junit5"))
        }
    }
}

val onCi = providers.environmentVariable("CI")

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Property tests try new values on every local run, but a build in CI can be repeated.
    // Not available in the browser.
    if (onCi.isPresent) systemProperty("kotest.proptest.default.seed", "20261229")
}
