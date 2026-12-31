#!/usr/bin/env bash
# The jobs of the look at each rule alone, one a line: part state turns arms world seed.   jobs.sh run
set -euo pipefail
for state in 54-first-alone 54-second-alone; do for seed in $(seq 2601 2672); do for world in steady-doing changing-doing living-doing; do echo "states $state 24000 SELECTION $world $seed"; done; done; done
