import com.android.build.api.dsl.ApplicationExtension
import com.github.triplet.gradle.androidpublisher.ReleaseStatus

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.play.publisher)
    id("gear.quality")
    id("gear.versioning")
}

kotlin {
    jvmToolchain(
        libs.versions.java
            .get()
            .toInt(),
    )
}

/** An address that can be replaced for local tests, for example with `-Pgear.serverUrl=http://10.0.2.2:8080`. */
fun addressOf(
    property: String,
    default: String,
) = "\"" + providers.gradleProperty(property).getOrElse(default) + "\""

configure<ApplicationExtension> {
    namespace = "com.floribe2000.climbinggear.android"
    compileSdk {
        version =
            release(
                libs.versions.android.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.android.compileSdkMinor
                        .get()
                        .toInt()
            }
    }

    defaultConfig {
        applicationId = "com.floribe2000.climbinggear"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        // The scheme of the redirect address climbinggear://auth, which the login library listens to.
        manifestPlaceholders["oidcRedirectScheme"] = "climbinggear"
        buildConfigField("String", "SERVER_URL", addressOf("gear.serverUrl", "https://gear.floribe2000.com"))
        buildConfigField(
            "String",
            "OIDC_ISSUER",
            addressOf("gear.issuer", "https://auth.floribe2000.com/realms/gear"),
        )
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // The key is never in the repository. GitHub Actions gets it from the secrets of the repository.
        val keystore = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
                keyAlias = "upload"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Can be installed next to the signed app, so that trying something out never touches real data.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }
}

// Only android-alpha.yml uploads (docs/CI.md §3). It gets access from Google's login action.
play {
    useApplicationDefaultCredentials = true
    defaultToAppBundles = true
    track = "internal"
    releaseStatus = ReleaseStatus.COMPLETED
}

dependencies {
    implementation(projects.client)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotest.runner.junit5)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.work.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
