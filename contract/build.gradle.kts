plugins {
    id("gear.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core)
        }
        jvmTest.dependencies {
            implementation(libs.archunit)
        }
    }
}
