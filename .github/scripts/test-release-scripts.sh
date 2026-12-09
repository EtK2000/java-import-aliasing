#!/usr/bin/env bash
# Tests prepare-release.sh and changelog-section.sh against throwaway git repos (a bare "origin" plus a clone).
# Usage: test-release-scripts.sh [test-name-filter]
set -uo pipefail

scripts=$(cd "$(dirname "$0")" && pwd)
filter=${1:-}
failures=0
passed=0
date=2026-12-09

export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
# Only the fixtures' own commits get an identity; prepare-release.sh runs without one, as on a GitHub runner.
export GIT_AUTHOR_NAME=Test GIT_AUTHOR_EMAIL=test@example.invalid
export GIT_COMMITTER_NAME=Test GIT_COMMITTER_EMAIL=test@example.invalid

# --- fixture helpers (each test runs in a fresh $sandbox) ---

# Creates $sandbox/origin.git and a clone in $sandbox/work whose CHANGELOG.md has the given Unreleased body.
setup_repo() {
    local unreleased=${1:-}
    git init --quiet --bare --initial-branch=master "$sandbox/origin.git"
    git clone --quiet "$sandbox/origin.git" "$sandbox/work" 2> /dev/null
    cd "$sandbox/work"
    git checkout --quiet -b master
    printf '# Changelog\n\nIntro.\n\n## [Unreleased]\n\n%s\n' "$unreleased" > CHANGELOG.md
    git add CHANGELOG.md
    git commit --quiet -m "Initial commit"
    git push --quiet origin master
}

commit() {
    git commit --quiet --allow-empty -m "$1"
    git push --quiet origin master
}

# Runs prepare-release.sh in $sandbox/work; sets $out and $status.
run_prepare() {
    status=0
    out=$(cd "$sandbox/work" &&
        env -u GIT_AUTHOR_NAME -u GIT_AUTHOR_EMAIL -u GIT_COMMITTER_NAME -u GIT_COMMITTER_EMAIL \
            RELEASE_DATE=$date bash "$scripts/prepare-release.sh" 2>&1) || status=$?
}

run_section() {
    status=0
    out=$(bash "$scripts/changelog-section.sh" "$@" 2>&1) || status=$?
}

origin_tags() {
    git --git-dir="$sandbox/origin.git" tag --list | sort | tr '\n' ' '
}

origin_master_subject() {
    git --git-dir="$sandbox/origin.git" log -1 --format=%s master
}

assert_eq() {
    if [[ "$2" != "$3" ]]; then
        echo "    FAIL: $1"
        echo "      expected: $(printf '%q' "$2")"
        echo "      actual:   $(printf '%q' "$3")"
        return 1
    fi
}

assert_contains() {
    if [[ "$3" != *"$2"* ]]; then
        echo "    FAIL: $1"
        echo "      expected to contain: $2"
        echo "      actual: $3"
        return 1
    fi
}

assert_released() {
    assert_eq "exit status" 0 "$status" &&
        assert_contains "released output" "released=$1" "$out" &&
        assert_contains "version output" "version=$2" "$out" &&
        assert_contains "tag output" "tag=v$2" "$out"
}

test_v1_no_tags_releases_1_0_0() {
    setup_repo "- Something."
    run_prepare
    assert_released true 1.0.0 && assert_eq "origin tags" "v1.0.0 " "$(origin_tags)"
}

test_v2_bumps_patch_of_latest_tag() {
    setup_repo "- Something."
    git tag v1.0.0 && commit "Change"
    run_prepare
    assert_released true 1.0.1
}

test_v3_patch_bump_is_numeric_not_lexical() {
    setup_repo "- Something."
    git tag v1.0.9 && commit "Change"
    run_prepare
    assert_released true 1.0.10
}

test_v4_latest_tag_uses_semver_ordering() {
    setup_repo "- Something."
    git tag v1.2.3 && commit "A"
    git tag v1.10.0 && commit "B"
    git tag v1.9.0 && commit "C"
    run_prepare
    assert_released true 1.10.1
}

test_v5_ignores_non_release_tags() {
    setup_repo "- Something."
    git tag v1.0.0 && commit "A"
    git tag v1.0.1-rc1 && git tag foo && git tag v2 && git tag v3.0 && commit "B"
    run_prepare
    assert_released true 1.0.1
}

test_v6_rerun_reuses_release_made_on_top_of_tested_commit() {
    setup_repo "- Something."
    local tested
    tested=$(git rev-parse HEAD)
    run_prepare
    assert_released true 1.0.0 || return 1
    git checkout --quiet "$tested" 2> /dev/null && git fetch --quiet --tags origin
    run_prepare
    assert_released true 1.0.0 &&
        assert_contains "reuse message" "already released as v1.0.0" "$out" &&
        assert_eq "origin tags" "v1.0.0 " "$(origin_tags)" &&
        assert_eq "origin master" "Release v1.0.0 [skip ci]" "$(origin_master_subject)"
}

test_v6_head_already_tagged_is_reused() {
    setup_repo "- Something."
    git tag v1.0.4
    local head
    head=$(git rev-parse HEAD)
    run_prepare
    assert_released true 1.0.4 && assert_eq "HEAD unchanged" "$head" "$(git rev-parse HEAD)"
}

test_c1_moves_unreleased_entries_under_new_version() {
    setup_repo "$(printf -- '- Added X.\n- Fixed Y.')"
    printf '\n## [0.9.0] - 2026-01-01\n\n- Old.\n' >> CHANGELOG.md
    git commit --quiet -am "Add old section" && git push --quiet origin master
    run_prepare
    local expected
    expected=$(printf '# Changelog\n\nIntro.\n\n## [Unreleased]\n\n## [1.0.0] - %s\n\n- Added X.\n- Fixed Y.\n\n## [0.9.0] - 2026-01-01\n\n- Old.' "$date")
    assert_released true 1.0.0 &&
        assert_eq "CHANGELOG.md" "$expected" "$(cat CHANGELOG.md)" &&
        assert_eq "committed" "" "$(git status --porcelain)"
}

test_c2_empty_unreleased_lists_commits_since_previous_tag() {
    setup_repo ""
    commit "Before the tag"
    commit "Release v1.0.0 [skip ci]"
    git tag v1.0.0
    commit "Bump foo from 1 to 2"
    commit "Fix bar"
    run_prepare
    local expected
    expected=$(printf '## [1.0.1] - %s\n\n- Fix bar\n- Bump foo from 1 to 2' "$date")
    assert_released true 1.0.1 && assert_contains "CHANGELOG.md" "$expected" "$(cat CHANGELOG.md)" &&
        assert_eq "only commits since the tag" "" "$(grep -E 'Before the tag|Release v' CHANGELOG.md)"
}

test_c3_empty_unreleased_without_tags_lists_all_commits() {
    setup_repo ""
    commit "Second"
    run_prepare
    local expected
    expected=$(printf '## [1.0.0] - %s\n\n- Second\n- Initial commit' "$date")
    assert_released true 1.0.0 && assert_contains "CHANGELOG.md" "$expected" "$(cat CHANGELOG.md)"
}

test_c4_existing_version_section_is_left_unchanged() {
    setup_repo "- Something."
    printf '\n## [1.0.0] - 2026-01-01\n\n- Already written.\n' >> CHANGELOG.md
    git commit --quiet -am "Pre-written section" && git push --quiet origin master
    local before
    before=$(cat CHANGELOG.md)
    run_prepare
    assert_released true 1.0.0 &&
        assert_eq "CHANGELOG.md" "$before" "$(cat CHANGELOG.md)" &&
        assert_eq "one 1.0.0 section" 1 "$(grep -c '^## \[1.0.0\]' CHANGELOG.md)"
}

test_c5_missing_changelog_fails() {
    setup_repo "- Something."
    git rm --quiet CHANGELOG.md && commit "Remove changelog"
    run_prepare
    assert_eq "exit status" 1 "$status" &&
        assert_contains "message" "CHANGELOG.md not found" "$out" &&
        assert_eq "origin tags" "" "$(origin_tags)"
}

test_c5_missing_unreleased_heading_fails() {
    setup_repo "- Something."
    printf '# Changelog\n' > CHANGELOG.md
    git commit --quiet -am "Drop heading" && git push --quiet origin master
    run_prepare
    assert_eq "exit status" 1 "$status" && assert_contains "message" "no '## [Unreleased]' heading" "$out"
}

test_c6_no_entries_and_no_new_commits_writes_placeholder() {
    setup_repo ""
    git tag v1.0.0
    commit "Release v0.0.1 [skip ci]"
    run_prepare
    assert_released true 1.0.1 &&
        assert_contains "CHANGELOG.md" "$(printf '## [1.0.1] - %s\n\n- No user-facing changes.' "$date")" \
            "$(cat CHANGELOG.md)"
}

test_p0_pushes_release_commit_and_tag_on_top_of_tested_commit() {
    setup_repo "- Something."
    local tested
    tested=$(git rev-parse HEAD)
    run_prepare
    local tag_commit
    tag_commit=$(git --git-dir="$sandbox/origin.git" rev-list -n 1 v1.0.0)
    assert_released true 1.0.0 &&
        assert_eq "origin master subject" "Release v1.0.0 [skip ci]" "$(origin_master_subject)" &&
        assert_eq "tag on origin master" "$(git --git-dir="$sandbox/origin.git" rev-parse master)" "$tag_commit" &&
        assert_eq "parent is tested commit" "$tested" "$(git --git-dir="$sandbox/origin.git" rev-parse master^)" &&
        assert_eq "annotated tag" tag "$(git --git-dir="$sandbox/origin.git" cat-file -t v1.0.0)" &&
        assert_eq "committer" "github-actions[bot]" "$(git --git-dir="$sandbox/origin.git" log -1 --format=%cn master)" &&
        assert_contains "tagger" "tagger github-actions[bot]" "$(git --git-dir="$sandbox/origin.git" cat-file -p v1.0.0)"
}

test_p1_skips_when_origin_master_moved() {
    setup_repo "- Something."
    git clone --quiet "$sandbox/origin.git" "$sandbox/other" 2> /dev/null
    (cd "$sandbox/other" && git commit --quiet --allow-empty -m "Newer push" && git push --quiet origin master)
    run_prepare
    assert_released false 1.0.0 &&
        assert_contains "message" "moved past the tested commit" "$out" &&
        assert_eq "origin tags" "" "$(origin_tags)" &&
        assert_eq "origin master" "Newer push" "$(origin_master_subject)" &&
        assert_eq "local tag removed" "" "$(git tag --list v1.0.0)"
}

test_p2_rejected_push_fails_without_leaving_a_tag() {
    setup_repo "- Something."
    printf '#!/bin/sh\necho "protected branch" >&2\nexit 1\n' > "$sandbox/origin.git/hooks/pre-receive"
    chmod +x "$sandbox/origin.git/hooks/pre-receive"
    run_prepare
    assert_eq "exit status" 1 "$status" &&
        assert_contains "message" "was rejected" "$out" &&
        assert_eq "origin tags" "" "$(origin_tags)" &&
        assert_eq "local tag removed" "" "$(git tag --list v1.0.0)"
}

test_o1_writes_github_output() {
    setup_repo "- Something."
    export GITHUB_OUTPUT="$sandbox/github-output"
    run_prepare
    unset GITHUB_OUTPUT
    assert_eq "GITHUB_OUTPUT" "$(printf 'released=true\nversion=1.0.0\ntag=v1.0.0')" "$(cat "$sandbox/github-output")"
}

write_sections_fixture() {
    printf '# Changelog\n\n## [Unreleased]\n\n## [1.0.10] - 2026-03-01\n\n- Ten.\n\n## [1.0.1] - 2026-02-01\n\n- One A.\n\n- One B.\n\n## [1.0.0] - 2026-01-01\n\n- Zero.\n' \
        > "$sandbox/CHANGELOG.md"
}

test_s1_prints_only_the_requested_section() {
    write_sections_fixture
    run_section 1.0.1 "$sandbox/CHANGELOG.md"
    assert_eq "exit status" 0 "$status" && assert_eq "section" "$(printf -- '- One A.\n\n- One B.')" "$out"
}

test_s1_last_section_runs_to_end_of_file() {
    write_sections_fixture
    run_section 1.0.0 "$sandbox/CHANGELOG.md"
    assert_eq "section" "- Zero." "$out"
}

test_s2_missing_version_fails() {
    write_sections_fixture
    run_section 2.0.0 "$sandbox/CHANGELOG.md"
    assert_eq "exit status" 1 "$status" && assert_contains "message" "no section for 2.0.0" "$out"
}

test_s3_missing_file_fails() {
    run_section 1.0.0 "$sandbox/nope.md"
    assert_eq "exit status" 1 "$status" && assert_contains "message" "not found" "$out"
}

for test in $(declare -F | awk '{ print $3 }' | grep '^test_'); do
    [[ -n "$filter" && "$test" != *"$filter"* ]] && continue
    sandbox=$(mktemp -d)
    # A statement of its own: bash ignores set -e inside an if condition or a ||/&& list, which would let a failed
    # setup step pass.
    (set -e; cd "$sandbox"; "$test")
    rc=$?
    if [[ $rc -eq 0 ]]; then
        echo "PASS $test"
        passed=$((passed + 1))
    else
        echo "FAIL $test"
        failures=$((failures + 1))
    fi
    rm -rf "$sandbox"
done

echo "test-release-scripts: $passed passed, $failures failed"
[[ $failures -eq 0 ]]
