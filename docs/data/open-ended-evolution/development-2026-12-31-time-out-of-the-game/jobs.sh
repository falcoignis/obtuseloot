#!/usr/bin/env bash
# The jobs of the look, one a line: part state turns arms world seed.   jobs.sh look
set -euo pipefail
for seed in $(seq 9001 9024); do for world in changing-doing living-doing steady-doing; do for state in before after; do echo "look $state 24000 SELECTION $world $seed"; done; done; done
