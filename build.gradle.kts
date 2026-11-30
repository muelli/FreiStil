// SPDX-License-Identifier: AGPL-3.0-or-later
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.licensee) apply false
}

// Dependency licence scan, the same allow-list for every module. `check` runs it.
// Anything not listed fails the build; adding to it is a lead decision, recorded in DECISIONS.md.
subprojects {
    apply(plugin = "app.cash.licensee")
    extensions.configure<app.cash.licensee.LicenseeExtension> {
        allow("Apache-2.0")
        allow("MIT")
        allow("BSD-2-Clause")
        allow("BSD-3-Clause")
        allow("EPL-2.0")
    }
}
