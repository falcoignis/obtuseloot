#!/usr/bin/env bash
# The jobs of the twenty-third registered run, one a line, the long ones first: part state turns arms world seed.   jobs.sh beforehand|run
set -euo pipefail
worlds="changing-doing living-doing steady-doing"
each() { local part=$1 state=$2 turns=$3 arms=$4 on=$5 from=$6 to=$7 seed world; for seed in $(seq "$from" "$to"); do for world in $on; do echo "$part $state $turns $arms $world $seed"; done; done; }
if [ "$1" = beforehand ]; then
  for state in with without; do
    each beforehand $state 3000 SELECTION changing-doing 221 221
    each beforehand-all $state 3000 all changing-doing 221 221
    each beforehand-random $state 3000 SELECTION,NEUTRAL living-doing 221 221
  done
else
  for state in with without; do each long $state 72000 SELECTION,NEUTRAL "$worlds" 2701 2706; done
  for state in with without; do each short $state 24000 all "$worlds" 2701 2712; done
  for state in with without; do
    each states $state 24000 SELECTION,NEUTRAL living-doing 2713 2772
    each states $state 24000 SELECTION "changing-doing steady-doing" 2713 2772
  done
fi
