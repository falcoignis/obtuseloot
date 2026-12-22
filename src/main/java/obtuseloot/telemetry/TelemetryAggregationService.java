package obtuseloot.telemetry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class TelemetryAggregationService {
    private static final long FLUSH_TIMEOUT_MS = 5_000L;

    private final TelemetryAggregationBuffer buffer;
    private final EcosystemHistoryArchive archive;
    private final ScheduledEcosystemRollups rollups;
    private final int archiveBatchSize;
    private final TelemetryRollupSnapshotStore snapshotStore;
    private final RollupStateHydrator hydrator;
    private final TelemetryWriteQueue writes;
    private volatile RollupStateHydrator.RehydrationResult initialization =
            new RollupStateHydrator.RehydrationResult("cold_start", 0, 0L, 0L, 0L);

    public TelemetryAggregationService(TelemetryAggregationBuffer buffer,
                                       EcosystemHistoryArchive archive,
                                       ScheduledEcosystemRollups rollups,
                                       int archiveBatchSize,
                                       TelemetryRollupSnapshotStore snapshotStore,
                                       RollupStateHydrator hydrator) {
        this(buffer, archive, rollups, archiveBatchSize, snapshotStore, hydrator, TelemetryWriteQueue.direct());
    }

    public TelemetryAggregationService(TelemetryAggregationBuffer buffer,
                                       EcosystemHistoryArchive archive,
                                       ScheduledEcosystemRollups rollups,
                                       int archiveBatchSize,
                                       TelemetryRollupSnapshotStore snapshotStore,
                                       RollupStateHydrator hydrator,
                                       TelemetryWriteQueue writes) {
        this.buffer = Objects.requireNonNull(buffer, "buffer");
        this.archive = Objects.requireNonNull(archive, "archive");
        this.rollups = Objects.requireNonNull(rollups, "rollups");
        if (archiveBatchSize <= 0) {
            throw new IllegalArgumentException("archiveBatchSize must be > 0 but was " + archiveBatchSize);
        }
        this.archiveBatchSize = archiveBatchSize;
        this.snapshotStore = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.hydrator = Objects.requireNonNull(hydrator, "hydrator");
        this.writes = Objects.requireNonNull(writes, "writes");
    }

    public void initializeFromHistory() {
        initialization = hydrator.rehydrate(buffer, rollups);
    }

    public void record(EcosystemTelemetryEvent event) {
        TelemetryFieldContract.validateEvent(event);
        buffer.enqueue(event);
        if (buffer.pendingCount() >= archiveBatchSize) {
            flush();
        }
    }

    /** Stops counting an artifact in the populations; its recorded events and totals stay. */
    public void forgetArtifact(long artifactSeed) {
        buffer.forget(artifactSeed);
    }

    /** The child niches that exist now; every other one is retired. */
    public void setDynamicNiches(java.util.Set<String> live) {
        buffer.setDynamicNiches(live);
    }

    /** Hands the next batch to the write queue. Synchronized so batches reach the archive in recording order. */
    public synchronized void flush() {
        List<EcosystemTelemetryEvent> batch = buffer.drain(archiveBatchSize);
        if (!batch.isEmpty()) {
            writes.submit("event archive", () -> archive.append(batch));
        }
    }

    /** Flushes every pending event and waits, within a limit, for the writes to finish. */
    public void flushAll() {
        while (buffer.pendingCount() > 0) {
            flush();
        }
        writes.await(FLUSH_TIMEOUT_MS);
    }

    public void scheduledRollupTick(long nowMs) {
        flush();
        ScheduledEcosystemRollups.RollupGeneration generation = rollups.maybeRun(nowMs);
        if (generation.generated()) {
            persistRollup(generation);
        }
    }

    /** Writes everything recorded since the last scheduled tick, with a final rollup, then stops the write queue. */
    public void shutdown(long nowMs) {
        while (buffer.pendingCount() > 0) {
            flush();
        }
        persistRollup(rollups.run(nowMs));
        writes.close(FLUSH_TIMEOUT_MS);
    }

    private void persistRollup(ScheduledEcosystemRollups.RollupGeneration generation) {
        recordRollupGenerated(generation);
        TelemetryRollupSnapshot snapshot = new TelemetryRollupSnapshot(
                TelemetryRollupSnapshot.CURRENT_VERSION,
                generation.atMs(),
                initialization.mode(),
                rollups.ecosystemSnapshot());
        writes.submit("rollup snapshot", () -> snapshotStore.write(snapshot));
    }

    private void recordRollupGenerated(ScheduledEcosystemRollups.RollupGeneration generation) {
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("trigger", "scheduled-rollup");
        attrs.put("context_tags", "rollup-generated");
        attrs.put("rollup_type", "ecosystem_snapshot");
        attrs.put("rollup_record_count", String.valueOf(generation.recordCount()));
        attrs.put("rollup_window_ms", String.valueOf(generation.durationMs()));
        attrs.put("snapshot_version", String.valueOf(TelemetryRollupSnapshot.CURRENT_VERSION));
        EcosystemTelemetryEvent event = new TelemetryEventFactory().create(
                EcosystemTelemetryEventType.ROLLUP_GENERATED,
                0L,
                "",
                "",
                attrs);
        writes.submit("event archive", () -> archive.append(List.of(event)));
    }

    public ScheduledEcosystemRollups rollups() {
        return rollups;
    }

    public EcosystemHistoryArchive archive() {
        return archive;
    }

    public RollupStateHydrator.RehydrationResult initialization() {
        return initialization;
    }
}
