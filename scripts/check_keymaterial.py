# SPDX-License-Identifier: AGPL-3.0-or-later
"""Check APKs for the key material of the bundled flavour.

usage: check_keymaterial.py absent|present <material-dir> <apk>...

<material-dir> is the output of `./gradlew :app:prepareBundledKeyMaterial`
(app/build/generated/keymaterial/keymaterial): the 36 table files and static_scalar.bin.

absent:  fail if any APK entry equals a material file, or contains a 32-byte window from the
         start of one, or the scalar as bytes or as hex text.
present: fail unless every material file appears byte for byte as an APK entry (positive control,
         proves the absent check would notice).
"""
import hashlib
import pathlib
import sys
import zipfile

WINDOW = 32


def main(argv):
    if len(argv) < 4 or argv[1] not in ("absent", "present"):
        sys.exit(__doc__)
    mode, material = argv[1], pathlib.Path(argv[2])
    files = sorted(p for p in material.iterdir() if p.is_file())
    if len(files) != 37:
        sys.exit(f"expected 37 material files in {material}, found {len(files)}")
    by_hash = {hashlib.sha256(p.read_bytes()).hexdigest(): p.name for p in files}
    needles = {}
    for p in files:
        data = p.read_bytes()
        needles[data[:WINDOW]] = f"{p.name}[0:{WINDOW}]"
        if p.name == "static_scalar.bin":
            needles[data.hex().encode()] = "static scalar as hex"
            needles[data.hex().upper().encode()] = "static scalar as HEX"
    failed = False
    for apk in argv[3:]:
        found_files, hits = set(), []
        with zipfile.ZipFile(apk) as z:
            for info in z.infolist():
                body = z.read(info)
                name = by_hash.get(hashlib.sha256(body).hexdigest())
                if name:
                    found_files.add(name)
                    hits.append(f"{info.filename} == {name}")
                    continue
                hits += [f"{info.filename} contains {label}" for needle, label in needles.items() if needle in body]
        if mode == "absent" and hits:
            failed = True
            print(f"FAIL {apk}: key material found")
            for h in hits:
                print("  " + h)
        elif mode == "present" and len(found_files) != len(files):
            failed = True
            print(f"FAIL {apk}: {len(found_files)}/{len(files)} material files found")
        else:
            print(f"ok   {apk}: {mode}")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main(sys.argv)
