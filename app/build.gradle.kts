// SPDX-License-Identifier: AGPL-3.0-or-later

// Version: versionCode is the total number of commits (strictly monotonic, no manual bumps);
// releases are tagged v<versionCode>. Ported from KabelWacht@e3046a9:app/build.gradle.kts:9-28.
val appVersionCode = try {
    providers.exec {
        commandLine("git", "rev-list", "--count", "HEAD")
        workingDir = rootProject.rootDir
    }.standardOutput.asText.get().trim().toInt()
} catch (e: Exception) {
    // Source tarball without .git
    1
}

val isReleaseTag = try {
    providers.exec {
        commandLine("git", "describe", "--tags", "--exact-match", "HEAD")
        workingDir = rootProject.rootDir
        isIgnoreExitValue = true
    }.result.get().exitValue == 0
} catch (e: Exception) {
    false
}

val appVersionName = if (isReleaseTag) appVersionCode.toString() else "$appVersionCode-rc"

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "io.github.muelli.freistil"
    // API 37.1: required by Compose 1.13 (compose-bom 2026.11.01). Syntax as in
    // KabelWacht@e3046a9:app/build.gradle.kts.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        // Application ID: immutable once published.
        applicationId = "io.github.muelli.freistil"
        minSdk = 31
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        // D73: the demo flavour sets this to true. The app code checks it.
        buildConfigField("boolean", "DEMO", "false")
    }

    // userImport: default, ships no key material, the only flavour F-Droid builds.
    // bundled: compiles in the material from the keymaterial/ submodule after a hash check.
    // demo: made-up glucose, no sensor, no Bluetooth, NFC or Health Connect (D73).
    flavorDimensions += "material"
    productFlavors {
        create("userImport") {
            dimension = "material"
            isDefault = true
        }
        create("bundled") {
            dimension = "material"
            applicationIdSuffix = ".bundled"
            versionNameSuffix = "-bundled"
        }
        create("demo") {
            dimension = "material"
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
            buildConfigField("boolean", "DEMO", "true")
        }
    }

    // Generates the per-app language list (Android 13 and later) from the translated resource folders.
    androidResources { generateLocaleConfig = true }

    buildTypes {
        debug {
            // en-XA and ar-XB test strings and right-to-left layout. Release builds have none.
            isPseudoLocalesEnabled = true
        }
        release {
            // Unsigned on purpose: CI signs (release.yml) and F-Droid compares against that signature.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            vcsInfo { include = false }
        }
    }

    // F-Droid: no Google-encrypted dependency metadata block in the APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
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
        // targetSdk follows the base (35). These two only matter for Google Play.
        disable += setOf("OldTargetApi", "ExpiredTargetSdkVersion")
        // A partial translation must fail the build, not ship with English gaps.
        error += setOf(
            "MissingTranslation", "ExtraTranslation", "MissingQuantity",
            "UnusedQuantity", "StringFormatInvalid", "StringFormatCount",
        )
    }
}

// Reproducible builds: the baseline-profile tasks have produced build-dependent bytes in
// assets/dexopt; F-Droid's guidance is to switch them off. The CI job "reproducible" checks the result.
tasks.configureEach {
    if (name.contains("ArtProfile")) enabled = false
}

// Host tests run on debug variants only: the screenshot tests need ui-test-manifest, which is a
// debug-only dependency so it never reaches a release APK.
tasks.configureEach {
    if (name.startsWith("test") && name.endsWith("ReleaseUnitTest")) enabled = false
}

// The shared tests check the sensor flavours. The demo changes that behaviour on purpose,
// so its unit tests run only the demo package.
tasks.withType<Test>().configureEach {
    if (name.startsWith("testDemo")) filter { includeTestsMatching("io.github.muelli.freistil.demo.*") }
}

val prepareBundledKeyMaterial = registerPrepareKeyMaterial("prepareBundledKeyMaterial")
val manifestAssets = registerManifestAssets("manifestAssets")

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(manifestAssets, ManifestAssets::outputDir)
        if (variant.flavorName == "bundled") {
            variant.sources.assets?.addGeneratedSourceDirectory(prepareBundledKeyMaterial, PrepareKeyMaterial::outputDir)
        }
    }
}

dependencies {
    implementation(project(":protocol"))
    implementation(project(":transport"))
    implementation(project(":store"))

    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // D57: optional Health Connect mirror.
    implementation(libs.androidx.health.connect)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
