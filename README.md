# ObtuseLoot

**ObtuseLoot** is a pre-release Paper/Purpur plugin for **persistent, identity-driven equipment progression**.
Instead of handing out disposable rarity upgrades, it tracks how artifacts are used over time and lets their behavior evolve through the live convergence pipeline.

For server owners, the value is simple: player gear can become long-lived and consequential, while you still keep operational control through telemetry, safety guardrails, and configurable persistence.

> Current branch status: **0.9.50-beta** (pre-release).

---

## At a glance: how it behaves in practice

1. A player acquires an artifact.
2. The plugin tracks usage and reputation signals tied to that artifact identity.
3. Progression systems adjust outcomes over time, including awakening and convergence transitions.
4. Ecosystem pressure and safety checks monitor distribution drift.
5. Telemetry rollups and dashboards give admins a runtime view of what is happening.

The result is progression that is **stateful and observable**, rather than a static rarity table.

---

## Runtime Flow Overview

```mermaid
flowchart TD
    A[Player ↔ Artifact Interaction]
    B[Usage / Reputation / Memory Tracking]
    C[Telemetry Emission & Aggregation]
    D[Evolution Decisions<br/>Drift / Awakening / Convergence]
    E[Lore / Identity Update]
    F[Persistence + Analytics + Dashboard Outputs]

    A --> B --> C --> D --> E --> F
    F -.feeds next sessions.-> A
```

ObtuseLoot runs as a behavior-driven loop: how players actually use artifacts updates memory and reputation, telemetry captures those signals, and the system applies drift, awakening, and convergence decisions before updating artifact lore/identity. Those results are then persisted and surfaced through analytics and dashboards, feeding the next round of gameplay instead of relying on a static loot table.

---

## What makes ObtuseLoot distinct

- **Artifact identity and memory**: items are treated as long-lived entities, not one-off rolls.
- **Reputation-driven evolution**: player behavior influences archetype outcomes.
- **Awakening + convergence pipeline**: major identity shifts follow the current runtime systems.
- **Ecosystem balancing + safety guards**: pressure signals and dumps help prevent unhealthy loot distribution.
- **Telemetry-first operations**: logs, rollups, and dashboards are built into normal runtime behavior.

This repository also includes offline simulation tooling, which runs the same engine without a server; see `simulation/world-simulation-lab/`. Its reports go to `analytics/`, which is not tracked.

---

## Runtime architecture (current codebase)

At startup (`obtuseloot.ObtuseLoot`), the plugin initializes in this order:

1. Runtime config and tuning
2. Telemetry pipeline (archive, rollup snapshot store, rehydration)
3. Persistence backend (`yaml`, `sqlite`, or `mysql`)
4. Engine components (artifact, reputation, ecosystem, lineage, abilities, lore)
5. Static dashboard
6. Command layer (`/obtuseloot`, `/ol`)
7. Periodic tasks for environment pressure and telemetry flushing

Core composition is split under `src/main/java/obtuseloot/bootstrap/`:

- `TelemetryBootstrap`
- `PersistenceBootstrap`
- `EngineBootstrap`
- `DashboardBootstrap`
- `CommandBootstrap`
- `PluginPathLayout` (centralized runtime output paths)

---

## Runtime + persistence behavior

Persistence is configured in `config.yml`:

- `storage.backend: yaml` — file-backed player state (default)
- `storage.backend: sqlite` — embedded DB file
- `storage.backend: mysql` — external DB for larger/shared environments

If the configured backend fails to initialize, the plugin disables itself rather than falling back to another store.

---

## Analytics, dashboards, and path ownership

Runtime analytics/report output is centralized through `paths.analyticsRoot` in `config.yml`.

- Default root: `plugins/ObtuseLoot/analytics`
- Telemetry, dashboards, and safety/report artifacts resolve under that root unless explicitly externalized.

Examples:

- `plugins/ObtuseLoot/analytics/telemetry/ecosystem-events.log`
- `plugins/ObtuseLoot/analytics/telemetry/rollup-snapshot.properties`
- `plugins/ObtuseLoot/analytics/dashboard/ecosystem-dashboard.html`
- `plugins/ObtuseLoot/analytics/safety/ecosystem-safety-dump.json`

---

## Commands and documentation

The command surface includes admin, debug, ecosystem, and artifact controls.

See:

- [`commands and permissions.md`](./commands%20and%20permissions.md)

---

## Build and install

### Requirements

- Java **25**
- Maven **3.9+**
- Paper/Purpur **26.2**

See the [26.2 target migration and validation](docs/minecraft-26.2-target.md).

### Build

```bash
mvn -B -ntp clean package
```

This runs the quick tests, about a minute. The long simulations run with `-Pfull`, as in CI:

```bash
mvn -B -ntp clean package -Pfull
```

Output jar:

```text
target/ObtuseLoot-0.9.50-beta.jar
```

### Server install

1. Build the jar.
2. Copy it to your server `plugins/` directory.
3. Start or restart the server.
4. Review generated `plugins/ObtuseLoot/config.yml` and tune storage/runtime settings.

---

## Operational notes

- This is a **beta** plugin; expect tuning and report schema drift between versions.
- The dashboard is a static HTML file under the analytics root; the plugin serves nothing over HTTP. `/ol debug dashboard` writes it from the items players have equipped.
- Validate config changes with ecosystem diagnostics (`/obtuseloot ecosystem ...`) before production rollout.

---

## License

See [`LICENSE`](./LICENSE).
