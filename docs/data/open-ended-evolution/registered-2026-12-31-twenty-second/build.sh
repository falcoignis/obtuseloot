#!/usr/bin/env bash
# The four sets of classes, all from one commit, and what they need to run.   build.sh <commit> <directory for the classes>   (from the repository)
set -euo pipefail
commit=$1; mkdir -p "$2"; out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd); tree=$(mktemp -d)/tree
rules=$here/without-the-two-rules.patch; acts=$here/../registered-2026-12-30-twenty-first/without-the-thirty-seven.patch
git worktree add -q --detach "$tree" "$commit"
make() { local state=$1 patch; shift; git -C "$tree" checkout -q -- .; for patch in "$@"; do git -C "$tree" apply "$patch"; done
  (cd "$tree" && rm -rf target && mvn -B -ntp -q test-compile); mkdir -p "$out/$state"; cp -r "$tree/target/classes" "$tree/target/test-classes" "$out/$state/"; echo "$state: $(git -C "$tree" rev-parse HEAD) $(git -C "$tree" diff --shortstat)"; }
make 54-with; make 54-without "$rules"; make 17-with "$acts"; make 17-without "$acts" "$rules"
git -C "$tree" checkout -q -- .; (cd "$tree" && mvn -B -ntp -q dependency:copy-dependencies -DincludeScope=test -DoutputDirectory="$out/lib"); ls "$out/lib" | wc -l
git worktree remove --force "$tree"
