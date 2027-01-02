package obtuseloot.telemetry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TelemetryCrashRecoveryTest {
    @TempDir
    Path tempDir;

    private static EcosystemTelemetryEvent event(long seed) {
        return new EcosystemTelemetryEvent(System.currentTimeMillis(), EcosystemTelemetryEventType.ABILITY_EXECUTION, seed,
                "lin-" + seed, "SCOUT", TelemetryFieldContract.normalize(EcosystemTelemetryEventType.ABILITY_EXECUTION,
                Map.of("niche", "SCOUT", "lineage_id", "lin-" + seed, "ability_id", "a", "trigger", "ON_WORLD_SCAN",
                        "mechanic", "SENSE_PING", "execution_status", "SUCCESS")));
    }

    private List<Path> corruptCopies(String name) throws Exception {
        try (Stream<Path> files = Files.list(tempDir)) {
            return files.filter(p -> p.getFileName().toString().startsWith(name + ".corrupt-")).toList();
        }
    }

    /** For instance a folder that may not be written to. Counts are no reason for the plugin not to start. */
    @Test
    void aBrokenSnapshotThatCannotBeMovedAsideStartsCold() {
        var store = new TelemetryRollupSnapshotStore(tempDir.resolve("rollup.properties")) {
            @Override public synchronized java.util.Optional<TelemetryRollupSnapshot> readLatest() { throw new IllegalStateException("unreadable"); }
            @Override public synchronized java.util.Optional<Path> quarantine() { throw new IllegalStateException("may not be moved"); }
        };
        var buffer = new TelemetryAggregationBuffer();
        var result = new RollupStateHydrator(store, new EcosystemHistoryArchive(tempDir.resolve("archive.log")), 8,
                java.util.logging.Logger.getLogger("test")).rehydrate(buffer, new ScheduledEcosystemRollups(buffer, 1000L));
        assertEquals("cold_start", result.mode());
    }

    @Test
    void malformedSnapshotIsMovedAsideAndStartupReplaysTheArchive() throws Exception {
        Path snapshotPath = tempDir.resolve("rollup.properties");
        Files.writeString(snapshotPath, "version=2\nsnapshot.generatedAtMs=not-a-number\n");
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(tempDir.resolve("archive.log"));
        archive.append(List.of(event(1L), event(2L)));
        TelemetryAggregationBuffer buffer = new TelemetryAggregationBuffer();

        var result = new RollupStateHydrator(new TelemetryRollupSnapshotStore(snapshotPath), archive, 10)
                .rehydrate(buffer, new ScheduledEcosystemRollups(buffer, 1L));

        assertEquals("rehydrated_replay", result.mode());
        assertEquals(2, result.replayedEvents());
        assertEquals(2L, buffer.typeCountsSnapshot().get(EcosystemTelemetryEventType.ABILITY_EXECUTION));
        assertEquals(0L, buffer.activeArtifactCountSnapshot(), "replayed artifacts are not in play until they report again");
        assertEquals(Map.of(), buffer.nichePopulationSnapshot());
        assertFalse(Files.exists(snapshotPath));
        assertEquals(1, corruptCopies("rollup.properties").size(), "the bad snapshot is kept for inspection");
    }

    @Test
    void tornArchiveLineIsMovedAsideAndStartupIsCold() throws Exception {
        Path archivePath = tempDir.resolve("archive.log");
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(archivePath);
        archive.append(List.of(event(1L)));
        Files.writeString(archivePath, "1734|ABILITY_EXEC", java.nio.file.StandardOpenOption.APPEND); // crash mid-line
        TelemetryAggregationBuffer buffer = new TelemetryAggregationBuffer();

        var result = new RollupStateHydrator(new TelemetryRollupSnapshotStore(tempDir.resolve("rollup.properties")), archive, 10)
                .rehydrate(buffer, new ScheduledEcosystemRollups(buffer, 1L));

        assertEquals("cold_start", result.mode());
        assertFalse(Files.exists(archivePath));
        assertEquals(1, corruptCopies("archive.log").size());
        archive.append(List.of(event(3L)));
        assertEquals(1, archive.readAll().size(), "appends continue into a fresh archive");
    }

    @Test
    void snapshotWritesLeaveOnlyTheCompleteFile() throws Exception {
        Path snapshotPath = tempDir.resolve("rollup.properties");
        TelemetryRollupSnapshotStore store = new TelemetryRollupSnapshotStore(snapshotPath);
        var snapshot = TelemetryRollupSnapshot.coldStart(1L);
        store.write(snapshot);
        store.write(snapshot);

        assertTrue(store.readLatest().isPresent());
        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(List.of(snapshotPath), files.toList(), "no .pending files are left behind");
        }
    }
}
