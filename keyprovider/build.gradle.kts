// SPDX-License-Identifier: AGPL-3.0-or-later
// D64: the key-material provider app. No GUI; one read-only ContentProvider.

// Version: the same scheme as :app. Ported from KabelWacht@e3046a9:app/build.gradle.kts:9-28.
val appVersionCode = try {
    providers.exec {
        commandLine("git", "rev-list", "--count", "HEAD")
        workingDir = rootProject.rootDir
    }.standardOutput.asText.get().trim().toInt()
} catch (e: Exception) {
    // Source tarball without .git
    1
}

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.muelli.freistil.keyprovider"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        // Application ID: immutable once published. FreiStil finds the provider by its authority.
        applicationId = "io.github.muelli.freistil.keyprovider"
        minSdk = 31
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionCode.toString()
    }

    buildTypes {
        release {
            // Unsigned, as :app. No code worth shrinking.
            isMinifyEnabled = false
            vcsInfo { include = false }
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests { isIncludeAndroidResources = true }
    }

    lint {
        abortOnError = true
        disable += setOf("OldTargetApi", "ExpiredTargetSdkVersion")
    }
}

// Reproducible builds, as :app.
tasks.configureEach {
    if (name.contains("ArtProfile")) enabled = false
    if (name.startsWith("test") && name.endsWith("ReleaseUnitTest")) enabled = false
}

// The 37 files, checked against keymaterial-manifest/ before they reach the assets.
val prepareKeyMaterial = registerPrepareKeyMaterial("prepareKeyMaterial")

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(prepareKeyMaterial, PrepareKeyMaterial::outputDir)
    }
}

dependencies {
    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
}
