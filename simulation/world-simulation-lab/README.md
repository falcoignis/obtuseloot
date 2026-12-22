# World simulation lab

Runs the plugin's engine over simulated players and seasons, without a server. Nothing here feeds back into the plugin:
the results are measurements, not tuning input.

| Command | What it does |
|---|---|
| `./scripts/run-world-simulation.sh` | One run with the defaults in `WorldSimulationConfig.defaults()`, all reports and the static dashboard |
| `./scripts/run-world-lab-validation.sh` | The same simulation with several seeds and a table of how much they differ. Set `WORLD_PLAYERS`, `WORLD_SEASONS`, `WORLD_SESSIONS`, `WORLD_SCORING_MODE` or `WORLD_SEEDS` to change it |
| `./scripts/run-open-endedness-test.sh` | Inherited abilities against random inheritance, with a computed verdict: [guide](../../docs/open-ended-evolution.md) |
| `./scripts/run-ecosystem-analysis.sh <spec.properties>` | Analyses telemetry from a run or a server |

A run with the default size (24 players, 4 seasons of 6 sessions) takes a few minutes. The cost grows with players, items
per player, sessions and seasons multiplied together. The same seed gives the same run.

`WorldSimulationRunner` reads every setting as a `-Dworld.*` system property, for example `-Dworld.seed=7`. `scenarios/`
holds behaviour mixes for `-Dworld.scenarioConfigPath`.

Reports are written to `analytics/` in the working directory, or to the folder given by `-Dobtuseloot.analytics.dir`.
The folder is not tracked; reports committed before December 2026 are in the Git history.
