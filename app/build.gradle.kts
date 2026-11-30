// SPDX-License-Identifier: AGPL-3.0-or-later
import java.security.MessageDigest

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
    }

    // userImport: default, ships no key material, the only flavour F-Droid builds.
    // bundled: compiles in the material from the keymaterial/ submodule after a hash check.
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
    }

    buildTypes {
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

    buildFeatures { compose = true }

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

/**
 * Copies the key material for the bundled flavour out of the keymaterial/ submodule, after checking
 * every byte against keymaterial-manifest/. Fails with a clear message when the submodule is absent.
 * Output: assets/keymaterial/<36 table files> and assets/keymaterial/static_scalar.bin (32 bytes).
 */
abstract class PrepareBundledKeyMaterial : DefaultTask() {
    @get:Internal
    abstract val submoduleDir: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val submoduleFiles: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tableManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val scalarManifest: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @TaskAction
    fun prepare() {
        val root = submoduleDir.get().asFile
        val tables = root.resolve("Sources/LibreCRKit/Resources/RuntimeTables")
        val phoneCertSwift = root.resolve("Sources/LibreCRKit/Pairing/PhoneCert.swift")
        if (!tables.isDirectory || !phoneCertSwift.isFile) {
            throw GradleException(
                "The bundled flavour needs the key-material submodule at keymaterial/, which is missing.\n" +
                    "Run: git submodule update --init keymaterial\n" +
                    "The default flavour (userImport) needs no submodule: ./gradlew assembleUserImportRelease"
            )
        }
        val out = outputDir.get().asFile.resolve("keymaterial")
        out.deleteRecursively()
        out.mkdirs()

        val problems = mutableListOf<String>()
        tableManifest.get().asFile.readLines().filter { it.isNotBlank() }.forEach { line ->
            val (expected, name) = line.trim().split(Regex("\\s+"), limit = 2)
            val file = tables.resolve(name)
            if (!file.isFile) {
                problems += "missing: $name"
                return@forEach
            }
            val bytes = file.readBytes()
            if (sha256(bytes) != expected) problems += "hash mismatch: $name" else out.resolve(name).writeBytes(bytes)
        }

        // The scalar is a Swift array literal, not a file: LibreCRKit@a86b92f PhoneCert.swift:95-100.
        val literal = Regex("""firstPairIndex1Prefix: \[UInt8] = \[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
            .find(phoneCertSwift.readText())?.groupValues?.get(1)
        val scalar = literal?.let { body ->
            Regex("0x([0-9a-fA-F]{2})").findAll(body).map { it.groupValues[1].toInt(16).toByte() }.toList().toByteArray()
        }
        val expectedScalar = scalarManifest.get().asFile.readText().trim().split(Regex("\\s+"))[0]
        when {
            scalar == null -> problems += "static scalar: array firstPairIndex1Prefix not found in PhoneCert.swift"
            scalar.size != 32 -> problems += "static scalar: expected 32 bytes, found ${scalar.size}"
            sha256(scalar) != expectedScalar -> problems += "static scalar: hash mismatch"
            else -> out.resolve("static_scalar.bin").writeBytes(scalar)
        }

        if (problems.isNotEmpty()) {
            out.deleteRecursively()
            throw GradleException(
                "Key material in keymaterial/ does not match keymaterial-manifest/ " +
                    "(submodule moved off its pin?):\n  " + problems.joinToString("\n  ")
            )
        }
    }
}

val prepareBundledKeyMaterial = tasks.register<PrepareBundledKeyMaterial>("prepareBundledKeyMaterial") {
    val sub = rootProject.layout.projectDirectory.dir("keymaterial")
    submoduleDir.set(sub)
    submoduleFiles.from(sub.dir("Sources/LibreCRKit/Resources/RuntimeTables"), sub.file("Sources/LibreCRKit/Pairing/PhoneCert.swift"))
    tableManifest.set(rootProject.layout.projectDirectory.file("keymaterial-manifest/SHA256SUMS"))
    scalarManifest.set(rootProject.layout.projectDirectory.file("keymaterial-manifest/STATIC_SCALAR.sha256"))
    outputDir.set(layout.buildDirectory.dir("generated/keymaterial"))
}

androidComponents {
    onVariants { variant ->
        if (variant.flavorName == "bundled") {
            variant.sources.assets?.addGeneratedSourceDirectory(prepareBundledKeyMaterial, PrepareBundledKeyMaterial::outputDir)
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

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
