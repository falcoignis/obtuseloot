#!/usr/bin/env bash
# Measures open-ended evolution; see docs/open-ended-evolution.md. The verdict is computed.
# Usage: run-open-endedness-test.sh [changing,living,steady,sparse,village,village10]   (TURNS, SEEDS and FIRST_SEED can be set)
#        ROWS=directory run-open-endedness-test.sh   judges the numbers of earlier runs without running anything
# Runs one process per core with up to 2.5 GB each. The workflow "Open Endedness Experiment" does the same on several machines.
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -B -ntp -q test -Dtest=OpenEndedEvolutionTest#measureOpenEndedEvolution -DforkCount=1 -DargLine="-Dobtuseloot.experiments=true \
  -Dobtuseloot.world=${1:-changing,living,steady} -Dobtuseloot.turns=${TURNS:-96000} -Dobtuseloot.seeds=${SEEDS:-4} \
  -Dobtuseloot.firstSeed=${FIRST_SEED:-1001} -Dobtuseloot.rows=${ROWS:-}"
