# Worker rules

Pasted into every worker brief. Source: PLAN section 5, rule 6 amended on 2026-11-30 (DECISIONS.md D5).

1. **Self-contained brief.** Goal, files to create, reference files with pinned commit and path, acceptance command, out-of-scope list. One page at most. The relevant reference code is pasted into the brief; do not go and find it.
2. **Port, never invent.** Every constant, offset, and byte layout carries a comment citing reference file and line (`<name>@<short hash>:<path>:<line>`, names from REFERENCES.md). If the reference is unclear, stop and report. A guess is a failed task.
3. **Tests exist first.** Golden vectors and test files are written before the implementation and are read-only for the implementing worker.
4. **Done means a command passes.** For example `./gradlew :protocol:test --tests '*Crc16*'`. The lead runs it; a worker's claim is not evidence.
5. **Small diffs.** One module, roughly 400 lines at most per package. Split anything larger.
6. **Standard crypto where it exists; verbatim port where it cannot.** The AES block for the data plane, ECDH, ECDSA and P-256 key generation come from JCA. These are ported verbatim from the base (AndroidAPS-pr5446 @ 1d4cb5d, `plugins/libre3`), never re-derived, and accepted only when the base's own vectors for them pass unchanged: AES-CCM mode over a supplied block function, the table-driven block function (LibAES), the Phase 5 key schedule, everything under `crypto/firstpair/`, and the P-256 scalar multiply on the 70-byte window.
7. **No secrets in logs.** Mask serial and BLE address; log lengths, not key bytes.
8. **Two strikes.** After two failed attempts on a package, the lead escalates to a stronger model or the human instead of retrying.
9. **Never command the sensor on disconnect.** Drop the link only. A shutdown command ends the sensor for good.
10. **Pin references.** Port only from the mirrors and commits in REFERENCES.md.
11. **Short comments in Simplified Technical English.** Comment lines do not exceed the code lines they describe. Write comments in ASD-STE100: short sentences (at most 20 words), one topic per sentence, active voice, present tense, simple approved words. Say why, not what; the code says what.

Also: write only attribution and technical facts in files and commit messages, no assessments (D36). Use only file and shell tools; never call session, agent or scheduling tools. Never edit other modules, tests, or vectors; never add dependencies; every new file is covered by REUSE (an SPDX header, or the bulk entry in REUSE.toml); ported files keep their source's notice as well. `reuse lint` must pass.
