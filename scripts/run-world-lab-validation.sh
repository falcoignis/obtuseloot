#!/usr/bin/env bash
# Runs the engine's world simulation several times with different seeds and tabulates how much the results vary.
# Settings: WORLD_PLAYERS, WORLD_SEASONS, WORLD_SESSIONS, WORLD_SCORING_MODE, WORLD_SEEDS (space separated).
set -euo pipefail
cd "$(dirname "$0")/.."

players="${WORLD_PLAYERS:-24}"
seasons="${WORLD_SEASONS:-4}"
sessions="${WORLD_SESSIONS:-6}"
scoring="${WORLD_SCORING_MODE:-PROJECTION_WITH_CACHE}"
read -r -a seeds <<< "${WORLD_SEEDS:-90212 90213 90214 90215 90216}"
out="analytics/world-lab"

mvn -B -ntp -q -DskipTests compile
for seed in "${seeds[@]}"; do
  mvn -B -ntp -q -DskipTests \
    -Dexec.mainClass=obtuseloot.simulation.worldlab.WorldSimulationRunner \
    -Dexec.classpathScope=compile \
    -Dworld.outputDirectory="$out/seed-$seed" \
    -Dworld.seed="$seed" \
    -Dworld.players="$players" \
    -Dworld.seasonCount="$seasons" \
    -Dworld.sessionsPerSeason="$sessions" \
    -Dworld.scoringMode="$scoring" \
    org.codehaus.mojo:exec-maven-plugin:3.5.0:java
  echo "Finished seed $seed"
done

python3 - "$out" "$players" "$seasons" "$sessions" "${seeds[@]}" <<'PY'
import json, sys
from pathlib import Path
from statistics import mean, pstdev

out, players, seasons, sessions, *seeds = sys.argv[1:]
rates = ["dominant_family_rate", "branch_convergence_rate", "dead_branch_rate",
         "long_run_awakening_adoption", "long_run_convergence_adoption"]
runs = {seed: json.loads((Path(out) / f"seed-{seed}" / "world-sim-data.json").read_text())["world"] for seed in seeds}
lines = ["# World simulation across seeds", "",
         f"{len(seeds)} runs of {players} players, {seasons} seasons, {sessions} sessions per season. Measurements only; they set no targets.", "",
         "| Seed | " + " | ".join(rates) + " |", "|---|" + "---:|" * len(rates)]
for seed, world in runs.items():
    lines.append(f"| {seed} | " + " | ".join(f"{world[rate]:.4f}" for rate in rates) + " |")
for label, measure in (("Mean", mean), ("Standard deviation", pstdev)):
    lines.append(f"| {label} | " + " | ".join(f"{measure([world[rate] for world in runs.values()]):.4f}" for rate in rates) + " |")
(Path(out) / "multirun-world-sim-report.md").write_text("\n".join(lines) + "\n")
PY
echo "Reports are in $out; compare the seeds in $out/multirun-world-sim-report.md"
