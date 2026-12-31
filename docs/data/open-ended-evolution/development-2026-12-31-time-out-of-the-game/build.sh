#!/usr/bin/env bash
# The two sets of classes, each with the counter, and what they need to run.   build.sh <commit with the change> <directory for the classes>   (from the repository)
set -euo pipefail
after=$1; before=963b322bf806aea4ee97cdaebf6ce963c5956a74; mkdir -p "$2"; out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd); tree=$(mktemp -d)/tree
git worktree add -q --detach "$tree" "$after"
make() { local state=$1 commit=$2; git -C "$tree" checkout -q -- .; git -C "$tree" checkout -q --detach "$commit"; git -C "$tree" apply "$here/../development-2026-12-30-where-time-goes/counting.patch"
  (cd "$tree" && rm -rf target && mvn -B -ntp -q test-compile); mkdir -p "$out/$state"; cp -r "$tree/target/classes" "$tree/target/test-classes" "$out/$state/"; echo "$state: $(git -C "$tree" rev-parse HEAD) $(git -C "$tree" diff --shortstat)"; }
make before "$before"; make after "$after"
(cd "$tree" && mvn -B -ntp -q dependency:copy-dependencies -DincludeScope=test -DoutputDirectory="$out/lib"); ls "$out/lib" | wc -l
git -C "$tree" checkout -q -- .; git worktree remove --force "$tree"
