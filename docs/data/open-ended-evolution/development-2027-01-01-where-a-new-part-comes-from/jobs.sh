#!/usr/bin/env bash
# The jobs of the look, one a line: where a new part comes from, number of acts, world, seed.
set -euo pipefail
for seed in $(seq 9001 9072); do for world in changing-doing living-doing steady-doing; do for draw in now as-is turned half; do for acts in 54 17; do
  echo "$draw $acts $world $seed"
done; done; done; done
