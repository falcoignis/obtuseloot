#!/usr/bin/env bash
# Measures open-ended evolution against random inheritance; see docs/open-ended-evolution.md. The verdict is computed.
# Usage: run-open-endedness-test.sh [steady|changing|sparse]   (TURNS, SEEDS and FIRST_SEED can be set)
set -euo pipefail
cd "$(dirname "$0")/.."
for world in ${1:-changing steady sparse}; do
  mvn -B -ntp -q test -Dtest=OpenEndedEvolutionTest -DforkCount=1 -DargLine="-Xmx${HEAP:-3g} -Dobtuseloot.experiments=true -Dobtuseloot.world=$world \
    -Dobtuseloot.turns=${TURNS:-12000} -Dobtuseloot.seeds=${SEEDS:-6} -Dobtuseloot.firstSeed=${FIRST_SEED:-101}"
done
cat target/open-ended-evolution/*.md
