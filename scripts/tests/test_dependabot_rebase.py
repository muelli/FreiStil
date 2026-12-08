# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests for scripts/dependabot_rebase.py. Each test builds a small git repo."""

import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent.parent / "dependabot_rebase.py"

DEPENDABOT = ("dependabot[bot]", "49699333+dependabot[bot]@users.noreply.github.com")
ACTIONS = ("github-actions[bot]", "41898282+github-actions[bot]@users.noreply.github.com")
HUMAN = ("Some One", "someone@example.org")
METADATA_SUBJECT = "Refresh dependency verification metadata"


class Repo:
    def __init__(self, path: Path):
        self.path = path
        self.git("init", "-q", "-b", "main")
        self.write("gradle/libs.versions.toml", "[versions]\nksp = \"1\"\nroom = \"1\"\n")
        self.write("gradle/verification-metadata.xml", "<m>\n</m>\n")
        self.write(".github/workflows/ci.yml", "uses: a@1\n")
        self.write("README", "one\n")
        self.commit(HUMAN, "base")

    def git(self, *args, env=None, check=True):
        e = dict(os.environ, GIT_CONFIG_GLOBAL="/dev/null", GIT_CONFIG_NOSYSTEM="1")
        e.update(env or {})
        return subprocess.run(["git", *args], cwd=self.path, env=e, check=check,
                              capture_output=True, text=True)

    def write(self, rel, text):
        p = self.path / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)

    def commit(self, who, subject):
        self.git("add", "-A")
        env = {"GIT_AUTHOR_NAME": who[0], "GIT_AUTHOR_EMAIL": who[1],
               "GIT_COMMITTER_NAME": who[0], "GIT_COMMITTER_EMAIL": who[1]}
        self.git("commit", "-q", "-m", subject, env=env)
        return self.rev("HEAD")

    def rev(self, ref):
        return self.git("rev-parse", ref).stdout.strip()

    def run_script(self, *args):
        env = dict(os.environ, GIT_CONFIG_GLOBAL="/dev/null", GIT_CONFIG_NOSYSTEM="1",
                   GIT_COMMITTER_NAME=ACTIONS[0], GIT_COMMITTER_EMAIL=ACTIONS[1])
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *args], cwd=self.path,
                              env=env, capture_output=True, text=True)

    def dependabot_branch(self, metadata_commit=True):
        """Branch off main: one Dependabot bump, then optionally our metadata commit."""
        self.git("checkout", "-q", "-b", "dependabot/gradle/ksp-2")
        self.write("gradle/libs.versions.toml", "[versions]\nksp = \"2\"\nroom = \"1\"\n")
        bump = self.commit(DEPENDABOT, "Bump ksp from 1 to 2")
        if metadata_commit:
            self.write("gradle/verification-metadata.xml", "<m>\n<ksp2/>\n</m>\n")
            self.commit(ACTIONS, METADATA_SUBJECT)
        head = self.rev("HEAD")
        self.git("checkout", "-q", "main")
        return bump, head

    def advance_main(self, rel="README", text="two\n"):
        self.write(rel, text)
        return self.commit(HUMAN, "main moves")


class RebaseTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = Repo(Path(self.tmp.name))

    def tearDown(self):
        self.tmp.cleanup()

    def test_rebases_dependabot_commit_and_drops_metadata_commit(self):
        bump, head = self.repo.dependabot_branch()
        main = self.repo.advance_main()
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 0, r.stderr)
        new_head = self.repo.rev("HEAD")
        # One commit on top of main: the bump. The old metadata commit is gone.
        self.assertEqual(self.repo.rev("HEAD~1"), main)
        log = self.repo.git("log", "-1", "--format=%an <%ae>|%s", new_head).stdout.strip()
        self.assertEqual(log, f"{DEPENDABOT[0]} <{DEPENDABOT[1]}>|Bump ksp from 1 to 2")
        # The change is the same change.
        pid = lambda c: self.repo.git("show", c).stdout
        old = subprocess.run(["git", "patch-id", "--stable"], input=pid(bump),
                             capture_output=True, text=True).stdout.split()[0]
        new = subprocess.run(["git", "patch-id", "--stable"], input=pid(new_head),
                             capture_output=True, text=True).stdout.split()[0]
        self.assertEqual(old, new)
        # The metadata file is main's, ready to be regenerated.
        self.assertEqual((self.repo.path / "gradle/verification-metadata.xml").read_text(), "<m>\n</m>\n")
        tree = self.repo.rev("HEAD^{tree}")
        self.assertIn(f"tree={tree}", r.stdout.strip().splitlines()[-1])
        self.assertIn(f"head={new_head}", r.stdout.strip().splitlines()[-1])

    def test_without_metadata_commit(self):
        _, head = self.repo.dependabot_branch(metadata_commit=False)
        main = self.repo.advance_main()
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual(self.repo.rev("HEAD~1"), main)

    def test_same_tree_twice(self):
        # The commit job repeats the rebase and compares trees with the generate job.
        _, head = self.repo.dependabot_branch()
        main = self.repo.advance_main()
        a = self.repo.run_script("rebase", main, head)
        b = self.repo.run_script("rebase", main, head)
        self.assertEqual(a.returncode, 0, a.stderr)
        self.assertEqual(b.returncode, 0, b.stderr)
        tree = lambda r: r.stdout.strip().splitlines()[-1].split()[0]
        self.assertEqual(tree(a), tree(b))

    def test_up_to_date_branch_is_skipped(self):
        _, head = self.repo.dependabot_branch()
        main = self.repo.rev("main")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)

    def test_foreign_commit_is_refused(self):
        _, head = self.repo.dependabot_branch()
        self.repo.git("checkout", "-q", head)
        self.repo.write("README", "human edit\n")
        head = self.repo.commit(HUMAN, "human change")
        self.repo.git("checkout", "-q", "main")
        main = self.repo.advance_main("gradle/libs.versions.toml", "[versions]\nksp = \"1\"\nroom = \"2\"\n")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 2, r.stdout + r.stderr)

    def test_metadata_subject_touching_other_files_is_refused(self):
        _, head = self.repo.dependabot_branch(metadata_commit=False)
        self.repo.git("checkout", "-q", head)
        self.repo.write("README", "sneaky\n")
        head = self.repo.commit(ACTIONS, METADATA_SUBJECT)
        self.repo.git("checkout", "-q", "main")
        main = self.repo.advance_main("gradle/libs.versions.toml", "[versions]\nksp = \"1\"\nroom = \"2\"\n")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 2, r.stdout + r.stderr)

    def test_merge_commit_is_refused(self):
        _, head = self.repo.dependabot_branch(metadata_commit=False)
        main = self.repo.advance_main()
        self.repo.git("checkout", "-q", head)
        env = {"GIT_AUTHOR_NAME": DEPENDABOT[0], "GIT_AUTHOR_EMAIL": DEPENDABOT[1],
               "GIT_COMMITTER_NAME": DEPENDABOT[0], "GIT_COMMITTER_EMAIL": DEPENDABOT[1]}
        self.repo.git("merge", "-q", "--no-edit", main, env=env)
        head = self.repo.rev("HEAD")
        self.repo.git("checkout", "-q", "main")
        main = self.repo.advance_main("README", "three\n")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 2, r.stdout + r.stderr)

    def test_conflict_exits_4_and_leaves_clean_tree(self):
        _, head = self.repo.dependabot_branch()
        main = self.repo.advance_main("gradle/libs.versions.toml", "[versions]\nksp = \"3\"\nroom = \"1\"\n")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 4, r.stdout + r.stderr)
        self.assertEqual(self.repo.git("status", "--porcelain").stdout.strip(), "")
        self.assertFalse((self.repo.path / ".git/CHERRY_PICK_HEAD").exists())

    def test_change_already_on_main_is_skipped(self):
        # The lead merged the same bump by hand; Dependabot closes the PR later.
        _, head = self.repo.dependabot_branch()
        self.repo.write("gradle/libs.versions.toml", "[versions]\nksp = \"2\"\nroom = \"1\"\n")
        main = self.repo.commit(HUMAN, "same bump by hand")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertEqual(self.repo.git("status", "--porcelain").stdout.strip(), "")
        self.assertFalse((self.repo.path / ".git/CHERRY_PICK_HEAD").exists())

    def test_untracked_files_do_not_hide_an_empty_pick(self):
        _, head = self.repo.dependabot_branch()
        self.repo.write("gradle/libs.versions.toml", "[versions]\nksp = \"2\"\nroom = \"1\"\n")
        main = self.repo.commit(HUMAN, "same bump by hand")
        self.repo.write("stray.txt", "not tracked\n")
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)

    def test_branch_merged_into_main_is_skipped(self):
        _, head = self.repo.dependabot_branch()
        self.repo.git("merge", "-q", "--ff-only", head)
        main = self.repo.advance_main()
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)

    def test_workflow_change_exits_5(self):
        # GITHUB_TOKEN cannot push workflow files; a person rebases these PRs.
        self.repo.git("checkout", "-q", "-b", "dependabot/github_actions/a-2")
        self.repo.write(".github/workflows/ci.yml", "uses: a@2\n")
        head = self.repo.commit(DEPENDABOT, "Bump a from 1 to 2")
        self.repo.git("checkout", "-q", "main")
        main = self.repo.advance_main()
        r = self.repo.run_script("rebase", main, head)
        self.assertEqual(r.returncode, 5, r.stdout + r.stderr)


class CheckPatchTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = Repo(Path(self.tmp.name))

    def tearDown(self):
        self.tmp.cleanup()

    def patch_of(self, rel, text):
        self.repo.write(rel, text)
        diff = self.repo.git("diff", "--binary").stdout
        self.repo.git("checkout", "--", ".")
        p = self.repo.path / "m.patch"
        p.write_text(diff)
        return str(p)

    def test_metadata_patch_is_allowed(self):
        p = self.patch_of("gradle/verification-metadata.xml", "<m>\n<x/>\n</m>\n")
        self.assertEqual(self.repo.run_script("check-patch", p).returncode, 0)

    def test_wrapper_properties_patch_is_allowed(self):
        self.repo.write("gradle/wrapper/gradle-wrapper.properties", "a=1\n")
        self.repo.commit(HUMAN, "wrapper")
        p = self.patch_of("gradle/wrapper/gradle-wrapper.properties", "a=2\n")
        self.assertEqual(self.repo.run_script("check-patch", p).returncode, 0)

    def test_other_file_is_refused(self):
        p = self.patch_of("README", "changed\n")
        self.assertEqual(self.repo.run_script("check-patch", p).returncode, 2)

    def test_empty_patch_is_allowed(self):
        p = self.repo.path / "empty.patch"
        p.write_text("")
        self.assertEqual(self.repo.run_script("check-patch", str(p)).returncode, 0)


if __name__ == "__main__":
    unittest.main()
