// SPDX-License-Identifier: AGPL-3.0-or-later
// Build logic shared by :app (bundled flavour) and :protocol (tests).
plugins {
    kotlin("jvm") version "2.4.21"
}

repositories {
    mavenCentral()
}

dependencies {
    // Both ship with the Gradle distribution; nothing is downloaded.
    implementation(gradleApi())
    implementation(gradleKotlinDsl())
}
