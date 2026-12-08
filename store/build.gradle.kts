// SPDX-License-Identifier: AGPL-3.0-or-later
// Room store of readings (WP11).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.github.muelli.freistil.store"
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
    // The migration test reads the schemas as assets.
    sourceSets.getByName("test").assets.srcDir("$projectDir/schemas")
    testOptions {
        unitTests { isIncludeAndroidResources = true }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    api(project(":protocol"))
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
}
