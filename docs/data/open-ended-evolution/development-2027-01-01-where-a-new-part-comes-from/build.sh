#!/usr/bin/env bash
# Two sets of classes, with all 54 acts and with 17, and what they need to run.   build.sh <commit> <directory for the classes>   (from the repository)
set -euo pipefail
mkdir -p "$2"; out=$(cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd); tree=$(mktemp -d)/tree
git worktree add -q --detach "$tree" "$1"; git -C "$tree" apply "$here/where-a-new-part-comes-from.patch"
for acts in 54 17; do
  [ $acts = 54 ] || git -C "$tree" apply "$here/without-the-thirty-seven.patch"
  (cd "$tree" && mvn -B -ntp -q clean test-compile && mvn -B -ntp -q dependency:copy-dependencies -DincludeScope=test -DoutputDirectory="$out/$acts/lib")
  cp -r "$tree/target/classes" "$tree/target/test-classes" "$out/$acts/"; echo "$acts acts: $(git -C "$tree" rev-parse HEAD) $(git -C "$tree" diff --shortstat)"
done
git worktree remove --force "$tree"
