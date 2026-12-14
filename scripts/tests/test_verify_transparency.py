# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests for scripts/verify-transparency.sh with fake curl, gh and apksigner."""

import os
import shlex
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent.parent / "verify-transparency.sh"
DIGEST = "ab" * 32
INDEX = ('{"packages": {"p": {"versions": {"v": {"manifest": {"versionCode": 211},'
         ' "file": {"name": "/freistil-211-rc.apk"}}}}}}')

# Logs its arguments, then writes the file named after -o.
FAKE_CURL = """#!/usr/bin/env bash
printf '%s\\n' "$*" >> "$LOG"
out=""; url=""
while [ $# -gt 0 ]; do
  case "$1" in
    -o) out="$2"; shift 2 ;;
    http*) url="$1"; shift ;;
    *) shift ;;
  esac
done
case "$url" in
  *.apk) [ -n "${FAIL_APK:-}" ] && exit 22 ;;
esac
case "$url" in
  *index-v2.json) printf '%s' "$INDEX" > "$out" ;;
  *) printf 'x' > "$out" ;;
esac
"""

FAKE_GH = "#!/usr/bin/env bash\nexit 0\n"

FAKE_APKSIGNER = """#!/usr/bin/env bash
echo "Signer #1 certificate SHA-256 digest: $DIGEST"
"""


class VerifyTransparencyTest(unittest.TestCase):

    def run_script(self, **extra):
        with tempfile.TemporaryDirectory() as tmp:
            bin_dir = Path(tmp) / "bin"
            bin_dir.mkdir()
            for name, text in (("curl", FAKE_CURL), ("gh", FAKE_GH), ("apksigner", FAKE_APKSIGNER)):
                path = bin_dir / name
                path.write_text(text)
                path.chmod(0o755)
            log = Path(tmp) / "curl.log"
            env = dict(os.environ, PATH=f"{bin_dir}:{os.environ['PATH']}", LOG=str(log),
                       INDEX=INDEX, DIGEST=DIGEST, CERT_SHA256=DIGEST, ANDROID_HOME="/nonexistent")
            env.pop("GH_TOKEN", None)
            env.update(extra)
            result = subprocess.run(["bash", str(SCRIPT)], env=env, capture_output=True, text=True)
            calls = log.read_text().splitlines() if log.exists() else []
            return result, [shlex.split(c) for c in calls]

    def test_all_checks_pass_with_matching_files(self):
        result, calls = self.run_script()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("All transparency checks passed.", result.stdout)
        # Index, entry.jar, APK and the git branch copy.
        self.assertEqual(len(calls), 4)

    def test_every_download_retries_temporary_errors(self):
        _, calls = self.run_script()
        for args in calls:
            self.assertIn("--retry", args, args)
            self.assertGreaterEqual(int(args[args.index("--retry") + 1]), 3, args)
            self.assertIn("--retry-connrefused", args, args)

    def test_downloads_still_fail_on_http_errors(self):
        # -f makes curl exit non-zero on an HTTP error after the last retry.
        _, calls = self.run_script()
        for args in calls:
            self.assertTrue(any(a.startswith("-") and not a.startswith("--") and "f" in a for a in args), args)

    def test_an_apk_that_stays_missing_fails_the_check(self):
        result, _ = self.run_script(FAIL_APK="1")
        self.assertNotEqual(result.returncode, 0)
        self.assertNotIn("All transparency checks passed.", result.stdout)


if __name__ == "__main__":
    unittest.main()
