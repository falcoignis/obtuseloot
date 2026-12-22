# Telemetry ingestion contract (hardening pass)

This project treats telemetry as a typed ingestion pipeline, not best-effort logging.

## Ingestion boundaries

- `TelemetryEventFactory#create(...)` is the runtime emitter boundary for new events.
- `TelemetryAggregationService#record(...)` is the aggregation/archive boundary.
- `EcosystemHistoryArchive#append/read*` is the persisted event boundary.
- `RollupStateHydrator` and `TelemetryRollupSnapshotStore#readLatest()` are persisted rollup-state boundaries.

## Event invariants

- `EcosystemTelemetryEvent` requires:
  - `timestampMs > 0`
  - non-null `type`
  - `artifactSeed` is any signed `long`; `0` is reserved for non-artifact events.
    Artifact seeds come from `Random#nextLong()` and are negative about half the time,
    so they must round-trip unchanged (no `abs` or masking, which would merge distinct identities).
  - non-null `attributes`
- `TelemetryFieldContract.normalize(...)` defines the canonical per-event-type schema and required fields.
- `TelemetryFieldContract.validateEvent(...)` enforces that:
  - required fields are present for the event type
  - `schema_version` is present and non-blank

## Persistence invariants

- Archive appends validate each event and fail with batch index context for bad in-memory event input.
- Archive decoding validates each persisted line and includes line-number context for malformed persisted events.
- Snapshot read validates numeric property parsing and unknown event-type keys with explicit "bad persisted rollup state" errors.

- A restart restores the event totals and the list of live child niches from the rollup snapshot. The niche and lineage populations start empty: an artifact counts again when it next reports use, so one that never comes back is not counted. A snapshot from another format version is ignored and the totals are rebuilt from the archive.

## Writing and retention

- The live plugin queues file writes to one background thread (`TelemetryWriteQueue`), in order. A failed or rejected write is logged and counted; it is never thrown into ability, lineage or generation code. Offline tools write directly and see failures.
- On shutdown the plugin writes the remaining events, a final rollup and its snapshot, waiting at most 5 seconds.
- The live archive rotates at 16 MiB and keeps four older files (`ecosystem-events.log.1` is the newest), about 80 MiB at most. Offline runs never rotate. `readAll()` reads the older files too; copy them with the archive when moving a dataset.
- A rollup and its snapshot are written only when something changed since the last one. An idle server writes nothing.
- Half an event left at the end of the archive by a crash or a failed write is dropped before the next append.

## Failure-mode intent

- Bad emitter input should fail before aggregation.
- Bad persisted telemetry lines should fail with archive line numbers.
- Bad persisted rollup snapshot data should fail with property-level messages.
