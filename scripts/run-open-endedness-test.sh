#!/usr/bin/env bash
# Measures open-ended evolution against random inheritance; see docs/open-ended-evolution.md. The verdict is computed.
# Usage: run-open-endedness-test.sh [steady,changing,sparse,village,village10]   (TURNS, SEEDS and FIRST_SEED can be set)
# Runs one process per core with up to 2.5 GB each.
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -B -ntp -q test -Dtest=OpenEndedEvolutionTest#measureOpenEndedEvolution -DforkCount=1 -DargLine="-Dobtuseloot.experiments=true \
  -Dobtuseloot.world=${1:-sparse,steady,changing} -Dobtuseloot.turns=${TURNS:-48000} -Dobtuseloot.seeds=${SEEDS:-6} -Dobtuseloot.firstSeed=${FIRST_SEED:-301}"
