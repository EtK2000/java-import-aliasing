#!/usr/bin/env bash
# Prints the body of CHANGELOG.md's "## [<version>]" section (the GitHub Release notes).
# Usage: changelog-section.sh <version> [changelog-file]
set -euo pipefail

version=${1:?usage: changelog-section.sh <version> [changelog-file]}
changelog=${2:-CHANGELOG.md}

[[ -f "$changelog" ]] || { echo "changelog-section: ERROR: $changelog not found" >&2; exit 1; }
grep -qF "## [$version]" "$changelog" \
    || { echo "changelog-section: ERROR: $changelog has no section for $version" >&2; exit 1; }

awk -v heading="## [$version]" '
    index($0, heading) == 1 { inside = 1; next }
    inside && /^## / { exit }
    inside { print }
' "$changelog" | sed -e '/./,$!d' | sed -e :a -e '/^\n*$/{$d;N;ba' -e '}'
