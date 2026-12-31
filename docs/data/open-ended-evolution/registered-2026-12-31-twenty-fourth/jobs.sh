#!/usr/bin/env bash
# The jobs of the twenty-fourth registered run, one a line, the long ones first: part state share-crouched-out-of not-counted turns arms world seed.   jobs.sh beforehand|run
set -euo pipefail
worlds="changing-doing living-doing steady-doing"
each() { local part=$1 state=$2 turns=$3 arms=$4 on=$5 from=$6 to=$7 seed world how; case $state in nobody) how="0 false";; counts) how="0.1 false";; ignored) how="0.1 true";; esac
  for seed in $(seq "$from" "$to"); do for world in $on; do echo "$part $state $how $turns $arms $world $seed"; done; done; }
if [ "$1" = beforehand ]; then
  each short nobody 3000 all changing-doing 221 221
  each states nobody 3000 SELECTION,NEUTRAL,REDRAWN living-doing 221 221
  each states counts 3000 SELECTION,NEUTRAL,REDRAWN living-doing 221 221
  each states ignored 3000 SELECTION living-doing 221 221
else
  each long nobody 72000 SELECTION,NEUTRAL "$worlds" 2801 2806
  each short nobody 24000 all "$worlds" 2801 2812
  each states nobody 24000 SELECTION,NEUTRAL,REDRAWN living-doing 2813 2872
  each states counts 24000 SELECTION,NEUTRAL,REDRAWN living-doing 2801 2872
  each states ignored 24000 SELECTION living-doing 2801 2872
  for state in counts ignored; do each states $state 24000 SELECTION "changing-doing steady-doing" 2801 2872; done
fi
