# FreiStil

Free Android reader for FreeStyle Libre 3 and Libre 3 Plus sensors: direct NFC and Bluetooth LE, no account, no cloud, no INTERNET permission.

**Not a medical device. Unofficial, not affiliated with Abbott. So far tested by the developer on one Libre 3 Plus sensor, which FreiStil started itself.**

## Building

```bash
./gradlew assembleUserImportRelease   # default flavour, no key material, what F-Droid builds
git submodule update --init keymaterial
./gradlew assembleBundledDebug        # bundled flavour, key material from the submodule
./gradlew build                       # everything: tests, lint, licence scan (needs the submodule)
scripts/ci-local.sh                   # what CI runs
```

JDK 21, Android SDK with compile SDK 37.1. Modules: `:protocol` (pure JVM), `:transport`, `:store`, `:app`.

### Flavours

- `userImport` (default): ships no key material. The user imports it as a file, checked by SHA-256.
- `bundled`: copies the material from the `keymaterial/` submodule at build time, after checking every byte against `keymaterial-manifest/`. Never built by F-Droid.

No key material is stored in this repository.

## Versioning and releasing

`versionCode` is the total number of commits (`git rev-list --count HEAD`). Untagged builds are named `<code>-rc`; tagged builds `<code>`.

To cut a release:

1. `N=$(git rev-list --count HEAD)`
2. Add release notes at `fastlane/metadata/android/en-US/changelogs/N.txt` (that commit changes N; recount).
3. Tag `vN` and push it, or press *Actions, Cut Release Button*.

The tag runs [`release.yml`](.github/workflows/release.yml) (signed APK, `SHA256SUMS`, Sigstore attestation, GitHub Release), [`publish-fdroid.yml`](.github/workflows/publish-fdroid.yml) and [`reproducible.yml`](.github/workflows/reproducible.yml).

## Continuous integration

- [`ci.yml`](.github/workflows/ci.yml): build, unit tests, lint, dependency licence scan, key-material checks on the APKs, and an F-Droid-style build without submodules.
- [`reproducible.yml`](.github/workflows/reproducible.yml): two independent builds must be byte-identical.
- [`reuse.yml`](.github/workflows/reuse.yml): REUSE compliance.
- [`screenshots.yml`](.github/workflows/screenshots.yml): records the store screenshots (Roborazzi) into the Fastlane metadata and commits them back.
- [`refresh-verification-metadata.yml`](.github/workflows/refresh-verification-metadata.yml): regenerates `gradle/verification-metadata.xml` after a dependency change (manual).
- [`dependabot-verification-metadata.yml`](.github/workflows/dependabot-verification-metadata.yml): does the same automatically on Dependabot pull requests, including `distributionSha256Sum` for Gradle wrapper bumps, then re-runs CI.
- [`transparency-monitor.yml`](.github/workflows/transparency-monitor.yml): daily check of the live F-Droid repository.

## Self-hosted F-Droid repository

Every push to `main` publishes an `-rc` build, and every tag a stable build, to an F-Droid repository on GitHub Pages: `https://muelli.github.io/FreiStil/`. The F-Droid client does not auto-update to `-rc` builds. The workflow keeps the latest 5 stable and 2 `-rc` APKs and rewrites the `fdroid-repo` branch each run, so that branch must allow force pushes.

Next to FreiStil, the repository carries three more apps, signed with the same key (D76): FreiStil Demo (made-up data, no sensor), FreiStil Bundled (key material built in, for testing) and FreiStil key material (the provider app that gives FreiStil its key material once).

## Signing

Two identities, each derived from one high-entropy seed stored as a GitHub Actions secret: the **app key** (`APP_SIGNING_SEED`) and the **repository index key** (`FDROID_SIGNING_SEED`). [`scripts/derive-signing-key.py`](scripts/derive-signing-key.py) derives key, keystore, alias and passphrase; the public certificates are pinned in `signing/`. The seed is the key: back it up, and never change the derivation for an existing seed.

One-time setup:

1. Create two seeds (for example `openssl rand -base64 48`), keep them in a password manager, then:
   ```bash
   gh secret set APP_SIGNING_SEED
   ```
   ```bash
   gh secret set FDROID_SIGNING_SEED
   ```
2. Run *Actions, Bootstrap signing certificates* once and merge the pull request it opens.
3. Push a tag. The first publish creates `fdroid-repo` and tries to enable Pages; otherwise set *Settings, Pages, Source: branch `fdroid-repo`, root*.

Without the seeds, release APKs stay unsigned and the F-Droid publish is skipped.

## Verifying

- Reproducible builds: [docs/REPRODUCIBLE.md](docs/REPRODUCIBLE.md)
- Binary transparency: [docs/TRANSPARENCY.md](docs/TRANSPARENCY.md)

## Project files

- `REFERENCES.md`: pinned upstream commits; every port cites them.

## Licence

AGPL-3.0-or-later, REUSE-compliant. See `LICENSE`, `LICENSES/` and `NOTICE`.
