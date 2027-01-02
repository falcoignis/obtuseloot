package obtuseloot.telemetry;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Restores rollup state at startup from the latest snapshot, else by replaying recent archive events.
 *
 * <p>Telemetry is derived data, so an unreadable snapshot or archive (for example a torn write after a crash) must
 * not stop the plugin from enabling. The bad file is renamed to {@code *.corrupt-<epochMs>} and kept for inspection,
 * and startup falls back to the next source: snapshot, then archive replay, then a cold start.
 */
public class RollupStateHydrator {
    private final TelemetryRollupSnapshotStore snapshotStore;
    private final EcosystemHistoryArchive archive;
    private final int replayWindowEvents;
    private final Logger logger;

    public RollupStateHydrator(TelemetryRollupSnapshotStore snapshotStore,
                               EcosystemHistoryArchive archive,
                               int replayWindowEvents) {
        this(snapshotStore, archive, replayWindowEvents, Logger.getLogger("ObtuseLoot"));
    }

    public RollupStateHydrator(TelemetryRollupSnapshotStore snapshotStore,
                               EcosystemHistoryArchive archive,
                               int replayWindowEvents,
                               Logger logger) {
        this.snapshotStore = snapshotStore;
        this.archive = archive;
        this.replayWindowEvents = Math.max(1, replayWindowEvents);
        this.logger = logger;
    }

    /** Counts that cannot be restored, for whatever reason, are no reason for the plugin not to start. */
    public RehydrationResult rehydrate(TelemetryAggregationBuffer buffer, ScheduledEcosystemRollups rollups) {
        long started = System.currentTimeMillis();
        try {
            return restore(buffer, rollups, started);
        } catch (RuntimeException ex) {
            logger.log(java.util.logging.Level.WARNING, "[Telemetry] Could not restore earlier counts; starting telemetry cold.", ex);
            return new RehydrationResult("cold_start", 0, started, System.currentTimeMillis(), 0L);
        }
    }

    private RehydrationResult restore(TelemetryAggregationBuffer buffer, ScheduledEcosystemRollups rollups, long started) {
        Optional<TelemetryRollupSnapshot> snapshotOpt;
        try {
            snapshotOpt = snapshotStore.readLatest();
        } catch (RuntimeException ex) {
            snapshotOpt = Optional.empty();
            Optional<java.nio.file.Path> moved = snapshotStore.quarantine();
            logger.warning("[Telemetry] Rollup snapshot is unreadable (" + ex.getMessage() + "); moved to "
                    + moved.map(Object::toString).orElse("<missing>") + ". Rebuilding from the archive.");
        }
        if (snapshotOpt.isPresent()) {
            TelemetryRollupSnapshot snapshot = snapshotOpt.get();
            buffer.rehydrateFrom(snapshot);
            rollups.restore(snapshot.ecosystemSnapshot(), snapshot.ecosystemSnapshot().generatedAtMs());
            return new RehydrationResult("rehydrated_snapshot", 0, started, System.currentTimeMillis(), snapshot.ecosystemSnapshot().generatedAtMs());
        }

        List<EcosystemTelemetryEvent> replay;
        try {
            replay = archive.readRecent(replayWindowEvents);
        } catch (RuntimeException ex) {
            Optional<java.nio.file.Path> moved = archive.quarantine();
            logger.warning("[Telemetry] Telemetry archive is unreadable (" + ex.getMessage() + "); moved to "
                    + moved.map(Object::toString).orElse("<missing>") + ". Starting telemetry cold.");
            return new RehydrationResult("cold_start", 0, started, System.currentTimeMillis(), 0L);
        }
        for (EcosystemTelemetryEvent event : replay) {
            buffer.enqueue(event);
            buffer.drain(1);
        }
        if (!replay.isEmpty()) {
            long at = replay.get(replay.size() - 1).timestampMs();
            rollups.run(at);
            // The replay shows what was in play then. As with a snapshot, only its totals carry over.
            buffer.forgetAll();
            rollups.restore(rollups.ecosystemSnapshot(), at);
            return new RehydrationResult("rehydrated_replay", replay.size(), started, System.currentTimeMillis(), at);
        }
        return new RehydrationResult("cold_start", 0, started, System.currentTimeMillis(), 0L);
    }

    public record RehydrationResult(String mode,
                                    int replayedEvents,
                                    long startedAtMs,
                                    long completedAtMs,
                                    long restoredSnapshotAtMs) {
        public long durationMs() {
            return Math.max(0L, completedAtMs - startedAtMs);
        }
    }
}
