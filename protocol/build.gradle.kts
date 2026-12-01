// SPDX-License-Identifier: AGPL-3.0-or-later
// Pure JVM: no Android imports allowed here. Plain JUnit tests run with ./gradlew :protocol:test
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
    // Tests ported from the base wait in src/pendingTest until the work package implementing the
    // code under test moves them to src/test. -PpendingTests compiles them anyway (WP2 check).
    if (providers.gradleProperty("pendingTests").isPresent) {
        sourceSets["test"].kotlin.srcDir("src/pendingTest/kotlin")
    }
}

// Tests read the key material from the classpath folder /keymaterial, as the app reads its assets.
// The material comes from the keymaterial/ submodule after the hash check; it is never committed.
if (rootProject.file("keymaterial/Sources/LibreCRKit/Pairing/PhoneCert.swift").exists()) {
    val prepareTestKeyMaterial = registerPrepareKeyMaterial("prepareTestKeyMaterial")
    sourceSets["test"].resources.srcDir(prepareTestKeyMaterial.flatMap { it.outputDir })
}

dependencies {
    testImplementation(kotlin("test"))  // the base's commonTest files use kotlin.test
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.truth)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
