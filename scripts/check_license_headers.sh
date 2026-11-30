#!/bin/sh
# SPDX-License-Identifier: AGPL-3.0-or-later
# Every tracked source and build file carries an SPDX line in its first 5 lines.
set -eu
cd "$(dirname "$0")/.."
fail=0
for f in $(git ls-files -- '*.kt' '*.kts' '*.xml' '*.toml' '*.properties' '*.sh' '*.py' '*.yml' \
    ':!:gradle/wrapper/*' ':!:fastlane/*'); do
    if ! head -n 5 "$f" | grep -q 'SPDX-License-Identifier:'; then
        echo "missing SPDX header: $f"
        fail=1
    fi
done
[ "$fail" -eq 0 ] && echo "licence headers: ok"
exit "$fail"
