#!/usr/bin/env bash
# The classes with the counter and the crouching of the look before, and what they need to run.   build.sh <commit> <directory for the classes>   (from the repository)
set -euo pipefail
mkdir -p "$2"; out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd); tree=$(mktemp -d)/tree
git worktree add -q --detach "$tree" "$1"; git -C "$tree" apply "$here/../development-2026-12-31-crouching-out/crouching-out.patch"
(cd "$tree" && mvn -B -ntp -q test-compile && mvn -B -ntp -q dependency:copy-dependencies -DincludeScope=test -DoutputDirectory="$out/lib")
cp -r "$tree/target/classes" "$tree/target/test-classes" "$out/"; echo "$(git -C "$tree" rev-parse HEAD) $(git -C "$tree" diff --shortstat)"; ls "$out/lib" | wc -l
git worktree remove --force "$tree"
