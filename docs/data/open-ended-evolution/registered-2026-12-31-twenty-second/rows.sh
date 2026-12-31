#!/usr/bin/env bash
# The rows out of the output, into the files the verdict (rows/, long/) and reading.py (four-states/) want.   rows.sh <output> <directory for the rows>
set -euo pipefail
in=$1; out=$2; here=$(cd "$(dirname "$0")" && pwd); head=$(head -1 "$here/../registered-2026-12-30-twentieth/changing-doing-24000-turns-seeds-from-2401.csv")
mkdir -p "$out/rows" "$out/long" "$out/four-states"
rows() { grep -h '^row ' "$1" | cut -c5-; }
for world in changing-doing living-doing steady-doing; do
  for from in 2601 2607; do file=$out/rows/$world-24000-turns-seeds-from-$from.csv; echo "$head" > "$file"; for seed in $(seq $from $((from + 5))); do rows "$in/short/54-with/$world-$seed.out" >> "$file"; done; done
  file=$out/long/$world-72000-turns-seeds-from-2601.csv; echo "$head" > "$file"; for seed in $(seq 2601 2606); do rows "$in/long/54-with/$world-$seed.out" >> "$file"; done
  for state in 54-with 54-without 17-with 17-without; do
    file=$out/four-states/${state%-*}-acts-${state#*-}-the-rules-$world-24000-turns-seeds-from-2601.csv; echo "$head" > "$file"
    for seed in $(seq 2601 2672); do
      if [ $state = 54-with ] && [ "$seed" -le 2612 ]; then rows "$in/short/54-with/$world-$seed.out" | awk -F, -v living="$world" '$3 == "selection" || ($3 == "neutral" && living == "living-doing")' >> "$file"
      else rows "$in/states/$state/$world-$seed.out" >> "$file"; fi
    done
  done
done
wc -l "$out"/*/*.csv
