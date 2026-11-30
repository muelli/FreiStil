# FreiStil

Free Android reader for FreeStyle Libre 3 and Libre 3 Plus sensors: direct NFC and Bluetooth LE, no account, no cloud, no INTERNET permission.

**Not a medical device. Unofficial, not affiliated with Abbott. Nothing here has been confirmed on a real sensor yet.**

## Build

```sh
./gradlew assembleUserImportRelease          # default flavour, no key material, what F-Droid builds
git submodule update --init keymaterial
./gradlew assembleBundledDebug               # bundled flavour, key material from the submodule
./gradlew build                              # everything, including tests, lint, licence scan (needs the submodule)
```

Modules: `:protocol` (pure JVM), `:transport`, `:store`, `:app`.

## Project files

- `REFERENCES.md`: pinned upstream commits; every port cites them.
- `DECISIONS.md`: decisions so far.
- `docs/WORKER_RULES.md`: rules for every work package.
- `keymaterial-manifest/`: hashes of the material the `bundled` flavour accepts. No key material is stored in this repository.

## Licence

AGPL-3.0-or-later. See `LICENSE` and `NOTICE`.
