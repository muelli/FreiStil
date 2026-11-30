#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Mechanical port of the base's unit tests, and the check that keeps them untouched.

    ported_tests.py port <AndroidAPS checkout at 1d4cb5d>   # write protocol/src/pendingTest + manifest
    ported_tests.py check                                   # verify every ported test is unmodified

A ported file is the base file with two changes only: the four-line header below is prepended,
and the package prefix app.aaps.plugins.libre3 becomes io.github.muelli.freistil.protocol.
`check` reverses both and compares the SHA-256 with the manifest
protocol/ported-tests.sha256, which records the base files' hashes. It looks in
protocol/src/pendingTest (not compiled by default) and protocol/src/test (moved there by the
work package that implements the code under test), so a test edited after porting fails CI.
"""
import hashlib
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE_COMMIT = "1d4cb5da01bf33b963de8bd861e32205b28b2b8e"
BASE_PREFIX = "plugins/libre3/src"
OLD_PKG = "app.aaps.plugins.libre3"
NEW_PKG = "io.github.muelli.freistil.protocol"
MANIFEST = ROOT / "protocol/ported-tests.sha256"
DIRS = [ROOT / "protocol/src/pendingTest/kotlin", ROOT / "protocol/src/test/kotlin"]

# Base test files that belong to :protocol (pure JVM). Left out on purpose:
#   androidHostTest Libre3CgmDriversStagingTest.kt   AndroidAPS driver registry, not ported
#   androidHostTest reconnect/*, session/Libre3MacArbiterTest.kt   :transport (WP9)
FILES = [
    ("commonTest", "Libre3HexTest.kt"),
    ("commonTest", "Libre3LogMaskTest.kt"),
    ("commonTest", "crypto/Libre3SharedCryptoTest.kt"),
    ("commonTest", "nfc/Libre3NfcAnswerFlagTest.kt"),
    ("commonTest", "session/Libre3PairingTraceTest.kt"),
    ("androidHostTest", "crypto/Libre3AesCcmTest.kt"),
    ("androidHostTest", "crypto/Libre3DataPlaneCryptoTest.kt"),
    ("androidHostTest", "crypto/Libre3EphemeralKeysTest.kt"),
    ("androidHostTest", "crypto/Libre3LibAesTest.kt"),
    ("androidHostTest", "crypto/Libre3PairingMessagesTest.kt"),
    ("androidHostTest", "crypto/Libre3Phase5KeyScheduleTest.kt"),
    ("androidHostTest", "crypto/Libre3PhoneCertTest.kt"),
    ("androidHostTest", "crypto/Libre3SensorCertTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPair633fa8NullTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPair6388f0StreamTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPair63c278Test.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPair642f60Test.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPair6473d0Test.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairCallerRowsTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairDigestTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairFinalizerTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairHighSeedTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairLowSeedTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairProcess2P5PublicTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairSourceTest.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairTestSupport.kt"),
    ("androidHostTest", "crypto/firstpair/Libre3FirstPairWorkspacesTest.kt"),
    ("androidHostTest", "gatt/Libre3BleFramingTest.kt"),
    ("androidHostTest", "nfc/Libre3NfcCommandsTest.kt"),
    ("androidHostTest", "nfc/Libre3NfcSessionTest.kt"),
    ("androidHostTest", "parse/Libre3DataFrameTest.kt"),
    ("androidHostTest", "parse/Libre3GlucoseFrameAssemblerTest.kt"),
    ("androidHostTest", "parse/Libre3GlucoseParserTest.kt"),
    ("androidHostTest", "parse/Libre3PatchStatusParserTest.kt"),
    ("androidHostTest", "session/Libre3BleSessionFirstPairTest.kt"),
    ("androidHostTest", "session/Libre3DisconnectPolicyTest.kt"),
    ("androidHostTest", "session/Libre3GattHandshakeTransportTest.kt"),
    ("androidHostTest", "session/Libre3SessionAuthTest.kt"),
    ("androidHostTest", "session/Libre3SessionStartPolicyTest.kt"),
    ("androidHostTest", "warmup/Libre3WarmupClockTest.kt"),
]


def base_path(source_set: str, rel: str) -> str:
    return f"{BASE_PREFIX}/{source_set}/kotlin/{OLD_PKG.replace('.', '/')}/{rel}"


# REUSE-IgnoreStart
def header(source_set: str, rel: str) -> str:
    return (
        "// SPDX-FileCopyrightText: AndroidAPS contributors\n"
        "// SPDX-License-Identifier: AGPL-3.0-or-later\n"
        f"// Ported from AndroidAPS-pr5446@{BASE_COMMIT[:7]}:{base_path(source_set, rel)}\n"
        f"// Mechanical port: {OLD_PKG} renamed to {NEW_PKG}; nothing else changed. Read-only.\n"
    )
# REUSE-IgnoreEnd


def sha256(text: str) -> str:
    return hashlib.sha256(text.encode()).hexdigest()


def port(base_root: pathlib.Path) -> None:
    lines = []
    for source_set, rel in FILES:
        src = base_root / base_path(source_set, rel)
        text = src.read_text()
        if NEW_PKG in text:
            sys.exit(f"{src}: already contains {NEW_PKG}; the rename would not be reversible")
        dst = DIRS[0] / NEW_PKG.replace(".", "/") / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_text(header(source_set, rel) + text.replace(OLD_PKG, NEW_PKG))
        lines.append(f"{sha256(text)}  {base_path(source_set, rel)}")
    MANIFEST.write_text(
        f"# SHA-256 of the base test files, AndroidAPS-pr5446@{BASE_COMMIT}. Checked by scripts/ported_tests.py.\n"
        + "\n".join(lines) + "\n"
    )
    print(f"ported {len(FILES)} files")


def check() -> int:
    expected = {}
    for line in MANIFEST.read_text().splitlines():
        if line and not line.startswith("#"):
            digest, path = line.split(maxsplit=1)
            expected[path] = digest
    failed = 0
    for source_set, rel in FILES:
        bp = base_path(source_set, rel)
        found = [d / NEW_PKG.replace(".", "/") / rel for d in DIRS]
        found = [p for p in found if p.is_file()]
        if len(found) != 1:
            print(f"FAIL {rel}: expected in exactly one of pendingTest/test, found {len(found)}")
            failed += 1
            continue
        text = found[0].read_text()
        head = header(source_set, rel)
        if not text.startswith(head):
            print(f"FAIL {found[0].relative_to(ROOT)}: header changed")
            failed += 1
            continue
        original = text[len(head):].replace(NEW_PKG, OLD_PKG)
        if sha256(original) != expected.get(bp):
            print(f"FAIL {found[0].relative_to(ROOT)}: differs from the base file")
            failed += 1
    print(f"ported tests: {len(FILES) - failed}/{len(FILES)} unmodified")
    return 1 if failed else 0


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "port":
        port(pathlib.Path(sys.argv[2]))
    elif len(sys.argv) == 2 and sys.argv[1] == "check":
        sys.exit(check())
    else:
        sys.exit(__doc__)
