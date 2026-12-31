#!/usr/bin/env bash
# The jobs of the look, one a line: state, share of the views crouched out of, whether that does not count, world, seed.
set -euo pipefail
for seed in $(seq 9001 9024); do for world in changing-doing living-doing steady-doing; do
  echo "nobody 0 false $world $seed"
  for share in 0.1 0.3 1; do echo "counts-$share $share false $world $seed"; echo "ignored-$share $share true $world $seed"; done
done; done
