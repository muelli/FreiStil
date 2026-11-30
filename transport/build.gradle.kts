// SPDX-License-Identifier: AGPL-3.0-or-later
// Android transport: NfcV reader (WP8), GATT client (WP9).
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.muelli.freistil.transport"
    // API 37.1: required by Compose 1.13 (compose-bom 2026.11.01). Syntax as in
    // KabelWacht@e3046a9:app/build.gradle.kts.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig { minSdk = 31 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    api(project(":protocol"))
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit4)
    testImplementation(libs.truth)
}
