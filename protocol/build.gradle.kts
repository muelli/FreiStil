// SPDX-License-Identifier: AGPL-3.0-or-later
// Pure JVM: no Android imports allowed here. Plain JUnit tests run with ./gradlew :protocol:test
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.truth)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
