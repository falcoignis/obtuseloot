#!/usr/bin/env bash
# The rows out of the output, into the files the verdict (rows/, long/) and reading.py (states/) want.   rows.sh <output> <directory for the rows>
set -euo pipefail
in=$1; out=$2; here=$(cd "$(dirname "$0")" && pwd); head=$(head -1 "$here/../registered-2026-12-30-twentieth/changing-doing-24000-turns-seeds-from-2401.csv")
rows() { { grep -h '^row ' "$1" || true; } | cut -c5-; } # none out of a job that ended in an error
for state in with without; do
  mkdir -p "$out/rows/$state" "$out/long/$state" "$out/states"
  for world in changing-doing living-doing steady-doing; do
    for from in 2701 2707; do file=$out/rows/$state/$world-24000-turns-seeds-from-$from.csv; echo "$head" > "$file"; for seed in $(seq $from $((from + 5))); do rows "$in/short/$state/$world-$seed.out" >> "$file"; done; done
    file=$out/long/$state/$world-72000-turns-seeds-from-2701.csv; echo "$head" > "$file"; for seed in $(seq 2701 2706); do rows "$in/long/$state/$world-$seed.out" >> "$file"; done
    file=$out/states/$state-the-rule-$world-24000-turns-seeds-from-2701.csv; echo "$head" > "$file"
    for seed in $(seq 2701 2772); do
      if [ "$seed" -le 2712 ]; then rows "$in/short/$state/$world-$seed.out" | awk -F, -v world="$world" '$3 == "selection" || ($3 == "neutral" && world == "living-doing")' >> "$file"
      else rows "$in/states/$state/$world-$seed.out" >> "$file"; fi
    done
  done
done
find "$out" -name '*.csv' -path '*-seeds-from-27*' | sort | xargs wc -l
