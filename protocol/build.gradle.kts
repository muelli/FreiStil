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

dependencies {
    testImplementation(kotlin("test"))  // the base's commonTest files use kotlin.test
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.truth)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
