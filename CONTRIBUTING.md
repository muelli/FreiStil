# Contributing to FreiStil

Contributions of code, bug reports, translations and documentation are welcome.

## Getting started

1. Clone. The key-material submodule is only needed for the `bundled` flavour and the full CI build:
   ```bash
   git clone https://github.com/muelli/FreiStil
   git submodule update --init keymaterial   # optional
   ```
2. You need JDK 21 and the Android SDK (compile SDK 37.1).
3. Build and test:
   ```bash
   ./gradlew build              # needs the submodule
   ./gradlew assembleUserImportRelease   # default flavour, no submodule
   scripts/ci-local.sh          # emulate CI locally
   ```

## Ground rules

- **Licence.** Contributions are licensed under **AGPL-3.0-or-later**.
- **REUSE.** Every file carries licensing information, inline or via `REUSE.toml`. Run `reuse lint`; CI enforces it.
- **No proprietary dependencies.** No Google Play Services, no closed-source libraries, no trackers. Dependency licences are checked by `licensee` in `./gradlew build`.
- **No key material in this repository.** Only hashes, in `keymaterial-manifest/`.
- **Reproducible builds.** Nothing that makes the release build non-deterministic; `reproducible.yml` checks it.
- **Dependency verification.** A new or bumped dependency needs `gradle/verification-metadata.xml` refreshed: run the *Refresh dependency verification metadata* workflow on your branch. Dependabot pull requests get this automatically.
- **Comments.** Comment lines do not exceed the code lines they describe. Write them in [ASD-STE100](https://www.asd-ste100.org/) Simplified Technical English: short sentences, active voice, present tense, simple words. Say why, not what.
- **Not a medical device.** No dosing, no treatment advice. Alarms follow D79 and the app says that they can fail.

## Pull requests

- Branch from `main`, one concern per commit, clear commit messages.
- `./gradlew build` and `reuse lint` pass.

## Translations

All user-visible text lives in `app/src/main/res/values/strings.xml`. To add a language, copy it to `values-<code>/strings.xml` and translate; missing entries fall back to English. The store listing can be translated by copying `fastlane/metadata/android/en-US/` to a sibling locale directory.

## Bugs and security issues

- Bugs: open a [GitHub issue](https://github.com/muelli/FreiStil/issues).
- Security problems: follow [`SECURITY.md`](SECURITY.md), not a public issue.

## Code of conduct

This project follows the [Code of Conduct](CODE_OF_CONDUCT.md).
