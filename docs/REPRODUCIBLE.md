# Verifying a reproducible build

The `userImport` release build is byte-for-byte reproducible: the same tagged source and
toolchain give an identical APK, apart from the signature. Adapted from KabelWacht's
`docs/REPRODUCIBLE.md` (commit e3046a9).

## Toolchain

- JDK 21 (Temurin)
- Android SDK, compile SDK 37.1, target SDK 35
- Gradle via the committed wrapper

## Steps

1. Get the published signed APK, `freistil-<versionCode>.apk`, from the
   [F-Droid repository](https://muelli.github.io/FreiStil/) or the GitHub Release.
2. Check out the matching tag. No submodules are needed:
   ```bash
   git clone https://github.com/muelli/FreiStil
   cd FreiStil
   git checkout v<versionCode>
   ```
3. Build:
   ```bash
   ./gradlew clean :app:assembleUserImportRelease
   # app/build/outputs/apk/userImport/release/app-userImport-release-unsigned.apk
   ```
4. Compare, ignoring the signature, with [apksigcopier](https://github.com/obfusk/apksigcopier):
   ```bash
   pip install apksigcopier
   apksigcopier compare freistil-<versionCode>.apk --unsigned app/build/outputs/apk/userImport/release/app-userImport-release-unsigned.apk
   ```
   Exit code 0 means the published binary matches the source.

## CI

[`reproducible.yml`](../.github/workflows/reproducible.yml) builds the release APK twice from two
independent checkouts on every push to `main`, every pull request and every tag, and fails unless
the results are byte-identical.
