#!/usr/bin/env bash
# Cuts the release for the checked-out commit (the one CI just tested on master):
#   1. picks the version: the highest vX.Y.Z tag with its patch bumped, or 1.0.0 when there is none;
#   2. moves CHANGELOG.md's Unreleased entries under that version, or lists the commit subjects since the
#      previous tag when Unreleased is empty;
#   3. commits "Release vX.Y.Z [skip ci]", tags it, and pushes both to origin/master atomically.
# Idempotent: when the commit already has a release (re-run of a failed workflow), it reuses that version.
# When origin/master has moved past the commit, it skips: the newer push's own release run will include it.
#
# Outputs (stdout, and $GITHUB_OUTPUT when set): released=true|false, version=X.Y.Z, tag=vX.Y.Z.
# RELEASE_DATE overrides the changelog date (tests).
set -euo pipefail

scripts=$(cd "$(dirname "$0")" && pwd)
changelog=CHANGELOG.md
branch=master
tag_pattern='^v[0-9]+\.[0-9]+\.[0-9]+$'

say() { echo "prepare-release: $*"; }
fail() { echo "prepare-release: ERROR: $*" >&2; exit 1; }

output() {
    echo "$1=$2"
    if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
        echo "$1=$2" >> "$GITHUB_OUTPUT"
    fi
}

finish() {
    output released "$1"
    output version "$2"
    output tag "v$2"
    exit 0
}

release_tags() {
    git tag --list 'v*' --sort=-v:refname | grep -E "$tag_pattern" || true
}

# A release tag on HEAD itself, or on a release commit whose parent is HEAD (what a re-run sees, since the
# workflow checks out the tested commit, not the release commit made on top of it).
existing_release_for_head() {
    local head tag commit
    head=$(git rev-parse HEAD)
    for tag in $(release_tags); do
        commit=$(git rev-list -n 1 "$tag")
        if [[ "$commit" == "$head" ]] || [[ "$(git rev-parse --verify --quiet "$commit^" || true)" == "$head" ]]; then
            echo "${tag#v}"
            return
        fi
    done
}

next_version() {
    local previous=$1 major minor patch
    if [[ -z "$previous" ]]; then
        echo 1.0.0
        return
    fi
    IFS=. read -r major minor patch <<< "${previous#v}"
    echo "$major.$minor.$((patch + 1))"
}

commit_subjects_since() {
    local range=HEAD
    if [[ -n "$1" ]]; then
        range="$1..HEAD"
    fi
    git log --no-merges --format='- %s' "$range" | grep -vE '^- Release v[0-9]+\.[0-9]+\.[0-9]+' || true
}

# Leaves an empty Unreleased heading and inserts "## [version] - date" with the given body under it.
write_changelog() {
    local version=$1 date=$2 body_file=$3
    awk -v heading="## [$version] - $date" -v body_file="$body_file" '
        /^## \[Unreleased\]/ {
            print
            print ""
            print heading
            print ""
            while ((getline line < body_file) > 0) print line
            print ""
            skipping = 1
            next
        }
        skipping && /^## / { skipping = 0 }
        !skipping { print }
    ' "$changelog" > "$changelog.tmp"
    mv "$changelog.tmp" "$changelog"
}

[[ -f "$changelog" ]] || fail "$changelog not found in $(pwd)"
grep -q '^## \[Unreleased\]' "$changelog" || fail "$changelog has no '## [Unreleased]' heading"

existing=$(existing_release_for_head)
if [[ -n "$existing" ]]; then
    say "this commit was already released as v$existing; reusing it"
    finish true "$existing"
fi

previous=$(release_tags | head -n 1)
version=$(next_version "$previous")
tag="v$version"
say "releasing $tag (previous release: ${previous:-none})"

if grep -qF "## [$version]" "$changelog"; then
    say "$changelog already has a $version section; leaving it as is"
else
    body_file=$(mktemp)
    trap 'rm -f "$body_file"' EXIT
    bash "$scripts/changelog-section.sh" Unreleased "$changelog" > "$body_file"
    if [[ -s "$body_file" ]]; then
        say "moving the Unreleased entries under $version"
    else
        commit_subjects_since "$previous" > "$body_file"
        if [[ -s "$body_file" ]]; then
            say "Unreleased is empty; listing the commits since ${previous:-the first commit}"
        else
            echo "- No user-facing changes." > "$body_file"
            say "Unreleased is empty and there are no new commits; writing a placeholder entry"
        fi
    fi
    write_changelog "$version" "${RELEASE_DATE:-$(date -u +%F)}" "$body_file"
fi

as_bot() {
    git -c user.name='github-actions[bot]' -c user.email='41898282+github-actions[bot]@users.noreply.github.com' "$@"
}

git add "$changelog"
as_bot commit --quiet --allow-empty -m "Release $tag [skip ci]"
as_bot tag -a "$tag" -m "Release $tag"
say "committed and tagged $tag"

tested=$(git rev-parse HEAD^)
remote_head=$(git ls-remote origin "refs/heads/$branch" | cut -f1)
if [[ "$remote_head" != "$tested" ]]; then
    git tag -d "$tag" > /dev/null
    say "origin/$branch moved past the tested commit; skipping, the newer push's release run will include it"
    finish false "$version"
fi

git push --atomic origin "HEAD:refs/heads/$branch" "refs/tags/$tag" \
    || { git tag -d "$tag" > /dev/null; fail "pushing $tag to origin/$branch was rejected"; }
say "pushed $tag to origin/$branch"
finish true "$version"
