# References

Pinned on 2026-11-30 (xDrip on 2026-12-02). Every port cites `<name>@<short hash>:<path>:<line>`.
Local mirrors: `/home/user/refs/<name>` (session container; not durable).
PR refs were fetched as `refs/pull/<n>/head`; the hash below is what was fetched.

| Name | Upstream | Ref fetched | Commit | Commit date | Licence |
|---|---|---|---|---|---|
| AndroidAPS-pr5446 | https://github.com/nightscout/AndroidAPS | pull/5446/head | 1d4cb5da01bf33b963de8bd861e32205b28b2b8e | 2026-11-18 | AGPL-3.0 (LICENSE.txt) |
| LibreCRKit | https://github.com/pov-it/LibreCRKit | trio (only branch) | 24d5617f703089a36f4261c3ab84f2ac505a8f1a | 2026-09-02 | MIT |
| LibreCRKit (port pin) | same | commit | a86b92f9e0807b2a6e12a896360833aeef49f5ba | 2026-08-05 | MIT |
| LoopKit-LibreLoop-pr14 | https://github.com/LoopKit/LibreLoop | pull/14/head | c99fabf1102b86b10ca44206efd6e0b65889866c | 2026-10-04 | MIT |
| Trio-pr1602 | https://github.com/nightscout/Trio | pull/1602/head | 427efedc39f3f72c950246d4b2719ce37ffd1897 | 2026-10-03 | MIT |
| trioneer-LibreLoop | https://github.com/trioneer-dev/LibreLoop | HEAD | 8bb5cdb5c65267bed26fb40ee5c03c57b9e67185 | 2026-08-16 | MIT |
| LibreCRDroid | https://github.com/dugamarian/LibreCRDroid | HEAD | 30b909178779099b313c9413147e654c02da8f96 | 2026-11-25 | none found |
| Juggluco | https://github.com/j-kaltes/Juggluco | HEAD | 81f59687334771a44a6e348994f95f0065a671b5 | 2026-11-15 | GPL-3.0 |
| anomaly51-Juggluco | https://github.com/anomaly51/Juggluco | HEAD | 583aa24250e207d87a2e5af9a638bc802f02002f | 2026-10-18 | GPL-3.0 |
| JugglucoNG-pr230 | https://github.com/ctqvva/JugglucoNG | pull/230/head | 7db7c34a6107f7f03f2d6e911f955b62a8d01c3c | 2026-08-28 | GPL-3.0 |
| libre3-auth-android-server | https://github.com/poml88/libre3-auth-android-server | HEAD | 19a88846eb51b5bad98946ef54fe6b5e257ce443 | 2026-05-20 | MIT |
| DiaBLE | https://github.com/gui-dos/DiaBLE | HEAD | e6a909c88faeada49f461d30834174cd95db4042 | 2026-07-30 | MIT |
| xDrip | https://github.com/NightscoutFoundation/xDrip | master | bc85cfc418577877addbec96b38029ccf442d050 | 2026-11-30 | GPL-3.0 |
| KabelWacht | https://github.com/muelli/KabelWacht | HEAD | e3046a97dde8e27818326a8ddcd596120bc118e4 | 2026-11-30 | AGPL-3.0-or-later |
| material-design-icons | https://github.com/google/material-design-icons | HEAD | 10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7 | 2026-10-23 | Apache-2.0 |

Not code, not mirrored: JugglucoNG issue 3 (pannal/JugglucoNG#3), DiaBLE discussion 22, Juggluco discussion 304.

## Build and release infrastructure

KabelWacht @ e3046a9 is the reference implementation of the fdroid-app skill. Workflows, signing
derivation, REUSE setup and docs are adapted from it; each adapted file names its source.

## Base for porting

AndroidAPS-pr5446 `plugins/libre3` at 1d4cb5d. Its NOTICE pins LibreCRKit at a86b92f
(original upstream airedev326/LibreCRKit, now 404) and LibreLoop at e4a4642.

## Key material (bundled flavour)

Source: LibreCRKit @ a86b92f (present in the pov-it mirror, branch `trio`).

- 36 files under `Sources/LibreCRKit/Resources/RuntimeTables/`, the exact set AndroidAPS ships
  in `plugins/libre3/src/commonMain/resources/libre3/`. Byte-identical at a86b92f and at mirror HEAD.
  Git tree of that directory at a86b92f: becc13add09278554f315dc0bbbe88776e9502a0 (contains 57 files;
  21 are unused by the base).
- Per-file SHA-256: `keymaterial-manifest/SHA256SUMS`. SHA-256 of that manifest:
  1b41d45b9e00c25d9c73f4069e59d2e1b883fc64931b681a5cd4208af47bcc3c
- Phone certificate: `phone_cert_162b.bin` (162 bytes, prefix 03 03), one of the 36.
- Static scalar: not a file. 32 bytes in source, `Sources/LibreCRKit/Pairing/PhoneCert.swift:95-100`
  at a86b92f, zero-padded to a 70-byte window (lines 104-106). Same digits in
  AndroidAPS `crypto/Libre3PhoneCert.kt:120-122`.

## Icons

The Material Symbols vectors under `app/src/main/res/drawable/ic_symbol_*.xml` come from
`symbols/android/` at google/material-design-icons 10ecc14. Each file is unchanged except
the tint attribute, which uses `?android:attr/colorControlNormal` (no AppCompat).

The launcher shortcut glyphs `app/src/main/res/drawable/ic_shortcut_glyph_*.xml` come from the same
source and commit, with the tint removed and a fixed fill colour (`freistil_shortcut_foreground`).
