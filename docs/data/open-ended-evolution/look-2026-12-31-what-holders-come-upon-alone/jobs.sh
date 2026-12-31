#!/usr/bin/env bash
# The jobs of the look at what holders come upon alone, one a line: part state turns arms world seed.   jobs.sh look
set -euo pipefail
worlds="changing-doing living-doing steady-doing"
each() { local part=$1 state=$2 turns=$3 arms=$4 on=$5 from=$6 to=$7 seed world; for seed in $(seq "$from" "$to"); do for world in $on; do echo "$part $state $turns $arms $world $seed"; done; done; }
for state in with without; do each counted $state 24000 all "$worlds" 2701 2712; done
each no-views no-views 24000 SELECTION "$worlds" 2701 2736
