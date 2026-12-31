#!/usr/bin/env bash
# The jobs of the twenty-second registered run, one a line, the long ones first: part state turns arms world seed.   jobs.sh beforehand|run
set -euo pipefail
worlds="changing-doing living-doing steady-doing"
each() { local part=$1 state=$2 turns=$3 arms=$4 on=$5 from=$6 to=$7 seed world; for seed in $(seq "$from" "$to"); do for world in $on; do echo "$part $state $turns $arms $world $seed"; done; done; }
if [ "$1" = beforehand ]; then
  for state in 54-with 54-without 17-with 17-without; do each beforehand $state 3000 SELECTION changing-doing 221 221; done
  each beforehand-all 54-with 3000 all changing-doing 221 221
  each beforehand-random 54-with 3000 SELECTION,NEUTRAL living-doing 221 221
else
  each long 54-with 72000 SELECTION,NEUTRAL "$worlds" 2601 2606
  each short 54-with 24000 all "$worlds" 2601 2612
  each states 54-with 24000 SELECTION,NEUTRAL living-doing 2613 2672
  each states 54-with 24000 SELECTION "changing-doing steady-doing" 2613 2672
  for state in 54-without 17-with 17-without; do each states $state 24000 SELECTION "$worlds" 2601 2672; done
fi
