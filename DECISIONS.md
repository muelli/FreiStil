# Decisions

WP0 and later decisions. "Human" means decided by the project owner; "Lead" means proposed by the lead and open to correction.

| # | Date | By | Decision |
|---|---|---|---|
| D1 | 2026-11-28 | Human | Key material: two flavours. `userImport` (default) ships none; the user imports a file checked by SHA-256. `bundled` takes it from the `keymaterial/` submodule (pov-it/LibreCRKit pinned at a86b92f), hash-checked against `keymaterial-manifest/` at build time. F-Droid builds `userImport` without submodules. |
| D2 | 2026-11-30 | Human | Licence AGPL-3.0-or-later. REUSE-compliant (`REUSE.toml`, `LICENSES/`). |
| D3 | 2026-11-30 | Human | Application ID `io.github.muelli.freistil`; `bundled` adds `.bundled`. Immutable once published. |
| D4 | 2026-11-30 | Lead | Base: AndroidAPS PR 5446, `plugins/libre3` at 1d4cb5d (Kotlin, AGPL-3.0, 302 tests, NOTICE). The human had no preference. |
| D5 | 2026-11-30 | Human | Rule 6 amended (docs/WORKER_RULES.md): CCM mode, LibAES, Phase 5 schedule, `crypto/firstpair/` and the P-256 window multiply are ported verbatim from the base under its vectors. WP7 (about 11,700 lines in the base) is split into about 8 packages. |
| D6 | 2026-11-30 | Human | The 32-byte static scalar is parsed at build time from `keymaterial/Sources/LibreCRKit/Pairing/PhoneCert.swift` and checked against `keymaterial-manifest/STATIC_SCALAR.sha256`. |
| D7 | 2026-11-30 | Human | The LibreCRKit mirror is not copied. If it disappears, `bundled` stops building; `userImport` is unaffected. |
| D8 | 2026-11-30 | Human | CI, automatic release, reproducible-build check and automatic screenshots are set up in WP1. WP15 keeps the fdroiddata merge request and final store text. |
| D9 | 2026-11-30 | Lead | Toolchain follows the base: Gradle 9.8.2, AGP 9.5.1, Kotlin 2.4.21, KSP 2.3.12, JDK 21, compileSdk 37, minSdk 31, targetSdk 35. |
| D10 | 2026-11-30 | Lead | Dependency licences allowed (licensee): Apache-2.0, MIT, BSD-2-Clause, BSD-3-Clause, EPL-2.0. |
| D11 | 2026-11-30 | Human | Screenshots: Roborazzi on Robolectric (no emulator), written to `fastlane/metadata/android/en-US/images/phoneScreenshots/`; the Screenshots workflow commits changes back to the branch. Deviates from the fdroid-app skill's emulator script: the app has no sensor in CI, and rendering composables with fixed state needs no demo backend. Confirmed by the human. |
| D12 | 2026-11-30 | Human | Build, release and distribution follow the fdroid-app skill (reference: KabelWacht @ e3046a9): versionCode = commit count, tags `v<versionCode>`, changelog in `changelogs/<versionCode>.txt`; app and repo-index keys derived from `APP_SIGNING_SEED` / `FDROID_SIGNING_SEED` (`scripts/derive-signing-key.py`, namespace `freistil-signing-v1`), public certificates in `signing/`; Sigstore attestations; self-hosted F-Droid repo on GitHub Pages (`fdroid-repo` branch); SHA-pinned actions; Dependabot; Gradle dependency verification. No Google Play target, so no `play` key. |
| D13 | 2026-11-30 | Human | Commits are authored and committed by the project owner; no attribution trailers; no em-dashes in any file. |
| D14 | 2026-11-30 | Human | Commits made by workflows (screenshots, verification metadata, signing bootstrap) may be authored by github-actions[bot]. |
| D15 | 2026-11-30 | Human | Project notes (this file, worker rules) live on the orphan branch `project-meta`, never in `main`'s history. `REFERENCES.md` stays in `main` as provenance. |
| D16 | 2026-11-30 | Human | Keep Room (and KSP) for `:store`, against the fdroid-app skill's file-storage advice: about 20,000 readings per sensor, dedup and backfill merge. |
| D17 | 2026-11-30 | Lead | WP2 done by the lead with a script (`scripts/ported_tests.py`) instead of a worker: a mechanical copy cannot invent. 40 base tests (4,976 lines) wait in `protocol/src/pendingTest`; each implementing package first moves its tests to `src/test`. CI checks every ported file against the base's SHA-256. Not ported: `Libre3CgmDriversStagingTest` (AndroidAPS registry); `reconnect/*` and `Libre3MacArbiterTest` go with WP9 (`:transport`). |
| D18 | 2026-11-30 | Human | Ported AndroidAPS files carry `AGPL-3.0-or-later`: AndroidAPS states AGPL v3 without a version restriction, and AGPL section 14 then allows any published version. Confirmed 2026-12-01. |
| D19 | 2026-11-30 | Human | Dependabot PRs get verification metadata (and the Gradle wrapper checksum) refreshed automatically by `dependabot-verification-metadata.yml`. |
| D20 | 2026-12-01 | Lead | Production files that need no adaptation are ported mechanically like the tests (`scripts/port_from_base.py`, SHA-256 checked in CI); workers adapt only files that need changes, citing base file and lines. WP3 was such a case. |
| D21 | 2026-12-01 | Human | New WP16 after WP12: export all stored readings as CSV through the system file picker (no new permission). |
| D22 | 2026-12-01 | Lead | Gap found in WP3: the base reports NFC refusals with their code but has no distinct "wrong receiver ID" (0xB1, LibreCRKit@a86b92f:protocol.md:34-38). Add a small check citing that passage with the takeover flow (WP8/WP10). The classic-app receiver ID fold equals the base's `receiverIdFrom` only over the lowercased account ID. |
