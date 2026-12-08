# SPDX-License-Identifier: AGPL-3.0-or-later
"""Rebase a Dependabot branch onto main. Used by .github/workflows/dependabot-rebase.yml.

Runs git only. Never runs repository code.

Exit codes for "rebase": 0 rebased, 2 refused, 3 up to date, 4 conflict, 5 workflow files.
Exit codes for "check-patch": 0 allowed, 2 refused.
"""

import subprocess
import sys

DEPENDABOT_EMAIL = "49699333+dependabot[bot]@users.noreply.github.com"
ACTIONS_EMAIL = "41898282+github-actions[bot]@users.noreply.github.com"
METADATA_SUBJECT = "Refresh dependency verification metadata"
METADATA_FILES = frozenset({
    "gradle/verification-metadata.xml",
    "gradle/wrapper/gradle-wrapper.properties",
})
WORKFLOW_DIR = ".github/workflows/"


def git(*args, stdin=None):
    return subprocess.run(["git", *args], input=stdin, capture_output=True, text=True)


def fail(code, message):
    print(f"error: {message}", file=sys.stderr)
    sys.exit(code)


def must(result, what):
    if result.returncode != 0:
        fail(1, f"git {what} failed: {result.stderr.strip()}")
    return result.stdout


def commit_email_subject(sha):
    out = must(git("show", "-s", "--format=%ae%n%s", sha), "show")
    email, subject = out.split("\n", 1)
    return email, subject.rstrip("\n")


def changed_files(sha):
    out = must(git("diff-tree", "-r", "--root", "--no-commit-id", "--name-only", "-z", sha),
               "diff-tree")
    return {name for name in out.split("\0") if name}


def patch_id(sha):
    # Only the diff counts for the patch-id, so the commit message is left out.
    diff = must(git("show", "--format=", "--no-color", "--no-ext-diff", "--binary", sha), "show")
    ids = must(git("patch-id", "--stable", stdin=diff), "patch-id").split()
    return ids[0] if ids else ""


def rebase(main, branch):
    if git("merge-base", "--is-ancestor", main, branch).returncode == 0:
        print(f"up to date: {main} is in the history of {branch}")
        sys.exit(3)
    if git("merge-base", "--is-ancestor", branch, main).returncode == 0:
        print(f"merged: {branch} is in the history of {main}")
        sys.exit(3)
    merges = must(git("rev-list", "--merges", f"{main}..{branch}"), "rev-list").split()
    if merges:
        fail(2, f"merge commit {merges[0]} in the branch; refusing")
    commits = must(git("rev-list", "--reverse", "--topo-order", f"{main}..{branch}"),
                   "rev-list").split()
    kept = []
    for sha in commits:
        email, subject = commit_email_subject(sha)
        if email == DEPENDABOT_EMAIL:
            kept.append(sha)
        elif (email == ACTIONS_EMAIL and subject == METADATA_SUBJECT
              and changed_files(sha) <= METADATA_FILES):
            # Old metadata. Made again.
            continue
        else:
            fail(2, f"unexpected commit {sha} ({subject!r} by {email}); refusing")
    if not kept:
        fail(2, "no Dependabot commit to keep")
    for sha in kept:
        if any(f.startswith(WORKFLOW_DIR) for f in changed_files(sha)):
            fail(5, f"commit {sha} changes workflow files; a person must rebase it")
    must(git("checkout", "-q", "--detach", main), "checkout")
    picked = []
    for sha in kept:
        if git("cherry-pick", sha).returncode == 0:
            picked.append((sha, must(git("rev-parse", "HEAD"), "rev-parse").strip()))
        elif not must(git("status", "--porcelain", "-uno"), "status").strip():
            # An empty pick: main has this change.
            git("cherry-pick", "--skip")
        else:
            git("cherry-pick", "--abort")
            git("reset", "-q", "--hard")
            fail(4, f"cannot apply {sha} onto {main}")
    if not picked:
        print(f"up to date: main {main} has all changes of {branch}")
        sys.exit(3)
    for old, new in picked:
        if patch_id(old) != patch_id(new):
            fail(2, f"the change of {old} differs after the rebase; refusing")
    head = must(git("rev-parse", "HEAD"), "rev-parse").strip()
    tree = must(git("rev-parse", "HEAD^{tree}"), "rev-parse").strip()
    print(f"tree={tree} head={head}")
    sys.exit(0)


def check_patch(path):
    with open(path, "rb") as f:
        if not f.read().strip():
            sys.exit(0)
    out = must(git("apply", "--numstat", path), "apply --numstat")
    for line in out.splitlines():
        name = line.split("\t")[-1]
        if name not in METADATA_FILES:
            fail(2, f"patch touches {name}; refusing")
    sys.exit(0)


def main(argv):
    if len(argv) == 3 and argv[0] == "rebase":
        rebase(argv[1], argv[2])
    elif len(argv) == 2 and argv[0] == "check-patch":
        check_patch(argv[1])
    else:
        fail(2, "usage: dependabot_rebase.py rebase <main-sha> <branch-sha> | check-patch <file>")


if __name__ == "__main__":
    main(sys.argv[1:])
