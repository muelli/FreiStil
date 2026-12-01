#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Mechanical port of base files into :protocol, and the check that keeps them untouched.

    port_from_base.py port <AndroidAPS checkout at 1d4cb5d>   # (re)write ported files + manifest
    port_from_base.py check                                   # verify every ported file is unmodified

A ported file is the base file with three changes only: a four-line header is prepended, the
package prefix app.aaps.plugins.libre3 becomes io.github.muelli.freistil.protocol, and every
em-dash becomes a hyphen (project rule). `check` reverses the first two and compares the SHA-256
with protocol/ported-from-base.sha256, which records the hashes of the base files with that same
em-dash replacement, so an edit after porting fails CI.

Tests live in protocol/src/pendingTest (not compiled by default) until the work package that
implements the code under test moves them to protocol/src/test. Production files that need no
adaptation are ported straight into protocol/src/main. A production file that needs changes is
not listed here: a worker adapts it, citing the base file and lines.
"""
import hashlib
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE_COMMIT = "1d4cb5da01bf33b963de8bd861e32205b28b2b8e"
BASE_PREFIX = "plugins/libre3/src"
OLD_PKG = "app.aaps.plugins.libre3"
NEW_PKG = "io.github.muelli.freistil.protocol"
MANIFEST = ROOT / "protocol/ported-from-base.sha256"
EM_DASH = "\u2014"


def normalize(text: str) -> str:
    """The base text as FreiStil keeps it: em-dashes become hyphens."""
    return text.replace(EM_DASH, "-")
TEST_DIRS = [ROOT / "protocol/src/pendingTest/kotlin", ROOT / "protocol/src/test/kotlin"]
MAIN_DIR = ROOT / "protocol/src/main/kotlin"

# Production files ported unchanged (no platform or AndroidAPS types), by work package.
MAIN_FILES = [
    # WP3: hex helpers, NFC command constants, NFC frames, CRC16, reply parsers
    ("commonMain", "Libre3Hex.kt"),
    ("commonMain", "nfc/Libre3NfcUids.kt"),
    ("commonMain", "nfc/Libre3NfcCommands.kt"),
    # WP4: BLE framing, sensor GATT UUIDs, the GATT client interface (no shutdown command)
    ("commonMain", "gatt/Libre3BleFraming.kt"),
    ("commonMain", "gatt/Libre3BluetoothUuids.kt"),
    ("commonMain", "gatt/Libre3GattClient.kt"),
    # WP-L: log masking and markers (Libre3Log itself is adapted by a worker, not ported)
    ("commonMain", "Libre3LogMask.kt"),
    ("commonMain", "Libre3LogMarkers.kt"),
    # WP5: AES-CCM data plane, data frames, realtime glucose and patch status parsers, warm-up clock
    # (Libre3StandardAes.kt and parse/Libre3GlucoseFrameAssembler.kt are adapted by a worker)
    ("commonMain", "crypto/Libre3AesCcm.kt"),
    ("commonMain", "crypto/Libre3DataPlaneCrypto.kt"),
    ("commonMain", "parse/Libre3DataFrame.kt"),
    ("commonMain", "parse/Libre3GlucoseParser.kt"),
    ("commonMain", "parse/Libre3PatchStatusParser.kt"),
    ("commonMain", "Libre3GlucoseSample.kt"),
    ("commonMain", "warmup/Libre3WarmupClock.kt"),
    # WP6: sensor certificate parse and verify (Libre3Ec.kt and Libre3RandomSource.kt are adapted
    # by a worker; the P-256 scalar multiply and the ephemeral keys belong to WP7)
    ("commonMain", "crypto/Libre3SensorCert.kt"),
    # WP7 L1: runtime tables, LibAES, Phase 5 key schedule, pairing messages, first-pair tables and
    # constants (the table reader itself, Libre3TableSource.kt, is adapted by a worker)
    ("commonMain", "crypto/Libre3RuntimeTables.kt"),
    ("commonMain", "crypto/Libre3LibAes.kt"),
    ("commonMain", "crypto/Libre3LibAesTables.kt"),
    ("commonMain", "crypto/Libre3Phase5KeySchedule.kt"),
    ("commonMain", "crypto/Libre3PairingMessages.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairTables.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairConstants.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairSources.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairBytes.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairVm.kt"),
    # WP7 L2: the rest of the first-pair scheme and the ephemeral keys (the P-256 window multiply is
    # adapted by a worker)
    ("commonMain", "crypto/Libre3EphemeralKeys.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair633fa8Null.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair633fa8Tail.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair6388f0Stream.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair63c278.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair63c278Words.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair6421c0.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair642f60.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair642f60Words.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair6473d0.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPair6473d0Words.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairArithmetic.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairCallerRows.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairDigest.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairDigestHelpers.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairLowSeed.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairP256.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairProcess2P5Public.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairStreamSeeds.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairStreamStart.kt"),
    ("commonMain", "crypto/firstpair/Libre3FirstPairWorkspaces.kt"),
    # WP7 L3: Phase 5 source (Libre3PhoneCert.kt is adapted by a worker: the scalar comes from the
    # key-material source, D1)
    ("commonMain", "crypto/Libre3FirstPairPhase5Source.kt"),
    # WP7 L4: sensor identity types and the session (Libre3MacArbiter.kt waits for WP9; the store
    # interfaces are lines 13-76 of identity/Libre3SensorStore.kt, see identity/Libre3SessionStores.kt)
    # WP10a: driver contract, callbacks, warm-up state and platform seam
    ("commonMain", "Libre3CgmDriver.kt"),
    ("commonMain", "Libre3GlucoseWatcher.kt"),
    ("commonMain", "Libre3WarmupState.kt"),
    ("commonMain", "Libre3Platform.kt"),
    ("commonMain", "identity/Libre3SensorIdentity.kt"),
    ("commonMain", "identity/Libre3SensorPrefs.kt"),
    ("commonMain", "session/Libre3BleSession.kt"),
    ("commonMain", "session/Libre3DisconnectPolicy.kt"),
    ("commonMain", "session/Libre3GattHandshakeTransport.kt"),
    ("commonMain", "session/Libre3PairingBlocks.kt"),
    ("commonMain", "session/Libre3PairingTrace.kt"),
    ("commonMain", "session/Libre3SessionAuth.kt"),
    ("commonMain", "session/Libre3SessionStartPolicy.kt"),
]

# Base test files that belong to :protocol (pure JVM). Left out on purpose:
#   androidHostTest Libre3CgmDriversStagingTest.kt   AndroidAPS driver registry, not ported
#   androidHostTest reconnect/Libre3ReconnectPolicySlotTest.kt   AndroidAPS two-slot feature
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
    ("androidHostTest", "reconnect/Libre3ReconnectPolicyTest.kt"),
    ("androidHostTest", "reconnect/Libre3ScanBudgetTest.kt"),
    ("androidHostTest", "session/Libre3MacArbiterTest.kt"),
]


def base_path(source_set: str, rel: str) -> str:
    return f"{BASE_PREFIX}/{source_set}/kotlin/{OLD_PKG.replace('.', '/')}/{rel}"


# REUSE-IgnoreStart
def header(source_set: str, rel: str) -> str:
    note = " Read-only." if source_set.endswith("Test") else ""
    return (
        "// SPDX-FileCopyrightText: AndroidAPS contributors\n"
        "// SPDX-License-Identifier: AGPL-3.0-or-later\n"
        f"// Ported from AndroidAPS-pr5446@{BASE_COMMIT[:7]}:{base_path(source_set, rel)}\n"
        f"// Mechanical port: {OLD_PKG} renamed to {NEW_PKG}; em-dashes made hyphens; nothing else changed.{note}\n"
    )
# REUSE-IgnoreEnd


def sha256(text: str) -> str:
    return hashlib.sha256(text.encode()).hexdigest()


def candidates(source_set: str, rel: str) -> list:
    dirs = [MAIN_DIR] if source_set.endswith("Main") else TEST_DIRS
    return [d / NEW_PKG.replace(".", "/") / rel for d in dirs]


def port(base_root: pathlib.Path) -> None:
    lines = []
    for source_set, rel in MAIN_FILES + FILES:
        src = base_root / base_path(source_set, rel)
        text = normalize(src.read_text())
        if NEW_PKG in text:
            sys.exit(f"{src}: already contains {NEW_PKG}; the rename would not be reversible")
        existing = [p for p in candidates(source_set, rel) if p.is_file()]
        dst = existing[0] if existing else candidates(source_set, rel)[0]
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_text(header(source_set, rel) + text.replace(OLD_PKG, NEW_PKG))
        lines.append(f"{sha256(text)}  {base_path(source_set, rel)}")
    MANIFEST.write_text(
        f"# SHA-256 of the ported base files, AndroidAPS-pr5446@{BASE_COMMIT}. Checked by scripts/port_from_base.py.\n"
        + "\n".join(lines) + "\n"
    )
    print(f"ported {len(MAIN_FILES)} production and {len(FILES)} test files")


def check() -> int:
    expected = {}
    for line in MANIFEST.read_text().splitlines():
        if line and not line.startswith("#"):
            digest, path = line.split(maxsplit=1)
            expected[path] = digest
    failed = 0
    entries = MAIN_FILES + FILES
    for source_set, rel in entries:
        bp = base_path(source_set, rel)
        found = [p for p in candidates(source_set, rel) if p.is_file()]
        if len(found) != 1:
            print(f"FAIL {source_set} {rel}: expected exactly one ported copy, found {len(found)}")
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
    print(f"ported files: {len(entries) - failed}/{len(entries)} unmodified")
    return 1 if failed else 0


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "port":
        port(pathlib.Path(sys.argv[2]))
    elif len(sys.argv) == 2 and sys.argv[1] == "check":
        sys.exit(check())
    else:
        sys.exit(__doc__)
