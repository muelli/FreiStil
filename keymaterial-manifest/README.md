# Key-material manifest

Hashes only. No key material lives in this repository.

The `bundled` flavour reads its material from the `keymaterial/` submodule
(LibreCRKit mirror, pinned commit, see REFERENCES.md) and refuses to build
unless every file matches.

- `SHA256SUMS`: the 36 files taken from
  `keymaterial/Sources/LibreCRKit/Resources/RuntimeTables/`.
- `STATIC_SCALAR.sha256`: the 32-byte static scalar parsed at build time from
  `keymaterial/Sources/LibreCRKit/Pairing/PhoneCert.swift` (array
  `firstPairIndex1Prefix`, lines 95-100 at a86b92f).
