package obtuseloot.telemetry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TelemetryRestartAndWriteTest {
    @TempDir
    Path tempDir;

    private static EcosystemTelemetryEvent event(long at, long seed, String niche, String lineage) {
        return new EcosystemTelemetryEvent(at, EcosystemTelemetryEventType.ABILITY_EXECUTION, seed, lineage, niche,
                TelemetryFieldContract.normalize(EcosystemTelemetryEventType.ABILITY_EXECUTION,
                        Map.of("niche", niche, "lineage_id", lineage, "ability_id", "a", "trigger", "ON_WORLD_SCAN",
                                "mechanic", "SENSE_PING", "execution_status", "SUCCESS")));
    }

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private TelemetryAggregationService service(int batchSize, TelemetryWriteQueue writes) {
        TelemetryAggregationBuffer buffer = new TelemetryAggregationBuffer();
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(tempDir.resolve("telemetry/events.log"));
        TelemetryRollupSnapshotStore store = new TelemetryRollupSnapshotStore(tempDir.resolve("telemetry/rollup.properties"));
        TelemetryAggregationService service = new TelemetryAggregationService(buffer, archive,
                new ScheduledEcosystemRollups(buffer, 1L), batchSize, store, new RollupStateHydrator(store, archive, 100), writes);
        service.initializeFromHistory();
        return service;
    }

    @Test
    void afterARestartOnlyArtifactsThatReportAgainAreCounted() throws Exception {
        TelemetryAggregationService first = service(8, TelemetryWriteQueue.direct());
        first.record(event(1L, 11L, "SCOUT", "lin:a.b"));
        first.record(event(2L, -12L, "SCOUT", "lin-b"));
        first.record(event(3L, 13L, "GATHERER", "lin-b"));
        first.shutdown(100L);
        assertFalse(Files.readString(tempDir.resolve("telemetry/rollup.properties")).contains("-12"), "the file does not grow with every artifact");

        TelemetryAggregationService second = service(8, TelemetryWriteQueue.direct());
        assertEquals("rehydrated_snapshot", second.initialization().mode());
        assertEquals(3L, second.rollups().ecosystemSnapshot().activeArtifactCount(), "the last rollup stays readable until the next one");
        second.record(event(4L, 11L, "SCOUT", "lin:a.b"));
        second.record(event(5L, -12L, "RITUAL", "lin-b"));
        second.scheduledRollupTick(200L);

        EcosystemSnapshot snapshot = second.rollups().ecosystemSnapshot();
        assertEquals(2L, snapshot.activeArtifactCount(), "nobody has used artifact 13 since the restart");
        assertEquals(Map.of("SCOUT", 1L, "RITUAL", 1L), snapshot.nichePopulationRollup().populationByNiche());
        assertEquals(Map.of("lin:a.b", 1L, "lin-b", 1L), snapshot.lineagePopulationRollup().populationByLineage());
        assertEquals(0.0D, snapshot.turnoverRate(), "a restart is not a mass extinction");
        assertEquals(5L, snapshot.eventCounts().get(EcosystemTelemetryEventType.ABILITY_EXECUTION), "event totals stay cumulative");
    }

    @Test
    void anIdleServerWritesNoRollups() throws Exception {
        Path snapshot = tempDir.resolve("telemetry/rollup.properties");
        TelemetryAggregationService service = service(8, TelemetryWriteQueue.direct());
        service.record(event(1L, 11L, "SCOUT", "lin-a"));
        service.scheduledRollupTick(100L);
        Files.delete(snapshot);
        for (long now = 200L; now < 1_000L; now += 100L) {
            service.scheduledRollupTick(now);
        }
        assertFalse(Files.exists(snapshot));
        assertEquals(List.of(EcosystemTelemetryEventType.ABILITY_EXECUTION, EcosystemTelemetryEventType.ROLLUP_GENERATED),
                service.archive().readAll().stream().map(EcosystemTelemetryEvent::type).toList());

        service.forgetArtifact(12L);
        service.scheduledRollupTick(1_000L);
        assertFalse(Files.exists(snapshot), "an artifact that was never counted changes nothing");
        service.forgetArtifact(11L);
        service.scheduledRollupTick(1_100L);
        assertTrue(Files.exists(snapshot));
        assertEquals(0L, service.rollups().ecosystemSnapshot().activeArtifactCount());
        assertEquals(Map.of(), service.rollups().nichePopulationRollup().populationByNiche(), "an empty niche is not listed");
        assertEquals(Map.of(), service.rollups().lineagePopulationRollup().populationByLineage());
    }

    @Test
    void forgottenArtifactsLeaveThePopulationsUntilTheyReportAgain() {
        TelemetryAggregationService service = service(8, TelemetryWriteQueue.direct());
        service.record(event(1L, 11L, "SCOUT", "lin-a"));
        service.record(event(2L, 12L, "SCOUT", "lin-a"));
        service.forgetArtifact(11L);
        service.forgetArtifact(11L);
        service.scheduledRollupTick(100L);
        assertEquals(1L, service.rollups().ecosystemSnapshot().activeArtifactCount());
        assertEquals(1L, service.rollups().nichePopulationRollup().populationByNiche().get("SCOUT"));

        service.record(event(3L, 11L, "SCOUT", "lin-a"));
        service.scheduledRollupTick(200L);
        assertEquals(2L, service.rollups().nichePopulationRollup().populationByNiche().get("SCOUT"));
        assertEquals(2L, service.rollups().lineagePopulationRollup().populationByLineage().get("lin-a"));
    }

    /** Wired as on a server: choosing an item's abilities reports its lineage, its share of support and its bias. */
    @Test
    void lootNobodyUsesIsNotPartOfThePopulation() {
        TelemetryAggregationService service = service(64, TelemetryWriteQueue.direct());
        EcosystemTelemetryEmitter emitter = new EcosystemTelemetryEmitter(service);
        var usage = new obtuseloot.evolution.ArtifactUsageTracker();
        var experience = new obtuseloot.evolution.ExperienceEvolutionEngine(usage, new obtuseloot.evolution.ArtifactFitnessEvaluator());
        var lineages = new obtuseloot.lineage.LineageRegistry();
        usage.setTelemetryEmitter(emitter);
        experience.setTelemetryEmitter(emitter);
        lineages.setTelemetryEmitter(emitter);
        var abilities = new obtuseloot.abilities.SeededAbilityResolver(new obtuseloot.abilities.AbilityRegistry().implementedOnly(),
                new obtuseloot.memory.ArtifactMemoryEngine(), null, lineages, new obtuseloot.lineage.LineageInfluenceResolver(), experience);
        for (int i = 1; i <= 20; i++) {
            var loot = new obtuseloot.artifacts.Artifact(java.util.UUID.randomUUID(), "iron_sword");
            loot.setArtifactSeed(1_000L + i);
            assertFalse(abilities.resolve(loot, loot.getItemReputation()).abilities().isEmpty());
        }
        service.scheduledRollupTick(100L);
        EcosystemSnapshot unused = service.rollups().ecosystemSnapshot();
        assertTrue(unused.eventCounts().getOrDefault(EcosystemTelemetryEventType.LINEAGE_UPDATE, 0L) >= 20L, "the items did report");
        assertEquals(0L, unused.activeArtifactCount());
        assertEquals(Map.of(), unused.lineagePopulationRollup().populationByLineage());

        service.record(event(5L, 1_001L, "SCOUT", "lin-a"));
        service.scheduledRollupTick(200L);
        assertEquals(1L, service.rollups().ecosystemSnapshot().activeArtifactCount());
        assertEquals(Map.of("lin-a", 1L), service.rollups().lineagePopulationRollup().populationByLineage());
    }

    @Test
    void diskFailuresAreCountedAndNeverReachTheRecordingCode() throws Exception {
        Files.writeString(tempDir.resolve("telemetry"), "a file where the directory should be");
        TelemetryWriteQueue writes = TelemetryWriteQueue.background(quietLogger());
        TelemetryAggregationBuffer buffer = new TelemetryAggregationBuffer();
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(tempDir.resolve("telemetry/events.log"));
        TelemetryRollupSnapshotStore store = new TelemetryRollupSnapshotStore(tempDir.resolve("telemetry/rollup.properties"));
        TelemetryAggregationService service = new TelemetryAggregationService(buffer, archive,
                new ScheduledEcosystemRollups(buffer, 1L), 1, store, new RollupStateHydrator(store, archive, 10), writes);

        service.record(event(1L, 11L, "SCOUT", "lin-a"));
        service.flushAll();
        assertEquals(1L, writes.failedWrites());
        service.shutdown(100L);
        assertEquals(3L, writes.failedWrites(), "the final rollup event and snapshot also fail without throwing");
        assertEquals(1L, service.rollups().ecosystemSnapshot().activeArtifactCount());
    }

    @Test
    void recordingDoesNotWaitForTheDiskAndShutdownWritesEverythingInOrder() {
        TelemetryWriteQueue writes = TelemetryWriteQueue.background(quietLogger());
        TelemetryAggregationService service = service(2, writes);
        CountDownLatch diskIsSlow = new CountDownLatch(1);
        writes.submit("slow write", () -> {
            try { diskIsSlow.await(); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        });
        for (int i = 1; i <= 7; i++) {
            service.record(event(i, i, "SCOUT", "lin-a"));
        }
        assertTrue(service.archive().readAll().isEmpty(), "every record() returned while the disk was still busy");
        diskIsSlow.countDown();
        service.shutdown(100L);

        List<EcosystemTelemetryEvent> written = service.archive().readAll();
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L), written.subList(0, 7).stream().map(EcosystemTelemetryEvent::timestampMs).toList());
        assertEquals(EcosystemTelemetryEventType.ROLLUP_GENERATED, written.get(7).type());
        assertEquals(7L, service(2, TelemetryWriteQueue.direct()).rollups().ecosystemSnapshot().activeArtifactCount(),
                "the final snapshot includes events recorded after the last scheduled tick");
    }

    @Test
    void fullArchivesRotateAndTheOldestFileIsDeleted() throws Exception {
        Path path = tempDir.resolve("events.log");
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(path, 1L, 2);
        for (int i = 1; i <= 5; i++) {
            archive.append(List.of(event(i, i, "SCOUT", "lin-a")));
        }
        assertTrue(Files.exists(tempDir.resolve("events.log.2")));
        assertFalse(Files.exists(tempDir.resolve("events.log.3")));
        assertEquals(List.of(3L, 4L, 5L), archive.readAll().stream().map(EcosystemTelemetryEvent::timestampMs).toList());
        assertEquals(List.of(4L, 5L), archive.readRecent(2).stream().map(EcosystemTelemetryEvent::timestampMs).toList());

        Files.writeString(tempDir.resolve("events.log.1"), "damaged\n");
        assertEquals(List.of(5L), archive.readRecent(2).stream().map(EcosystemTelemetryEvent::timestampMs).toList());
    }

    @Test
    void recentReadsAcrossChunkBoundariesMatchAFullRead() {
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(tempDir.resolve("events.log"));
        List<EcosystemTelemetryEvent> events = new ArrayList<>();
        for (int i = 1; i <= 2_000; i++) {
            events.add(event(i, i, "NICHE_\u00e9\u4e16" + "x".repeat(i % 90), "lin-" + i));
        }
        archive.append(events);
        List<EcosystemTelemetryEvent> all = archive.readAll();
        for (int count : new int[] {1, 7, 333, 1_999, 2_000, 5_000}) {
            assertEquals(all.subList(Math.max(0, 2_000 - count), 2_000), archive.readRecent(count), "last " + count);
        }
    }

    @Test
    void appendingAfterACrashDropsOnlyTheHalfWrittenEvent() throws Exception {
        Path path = tempDir.resolve("events.log");
        new EcosystemHistoryArchive(path).append(List.of(event(1L, 1L, "SCOUT", "lin-a")));
        Files.writeString(path, "1734|ABILITY_EXEC", java.nio.file.StandardOpenOption.APPEND);

        EcosystemHistoryArchive reopened = new EcosystemHistoryArchive(path);
        reopened.append(List.of(event(2L, 2L, "SCOUT", "lin-a")));
        assertEquals(List.of(1L, 2L), reopened.readAll().stream().map(EcosystemTelemetryEvent::timestampMs).toList());
    }

    @Test
    void appendingAfterAFailedWriteDropsOnlyTheHalfWrittenEvent() throws Exception {
        Path path = tempDir.resolve("events.log");
        Path disk = tempDir.resolve("disk");
        EcosystemHistoryArchive archive = new EcosystemHistoryArchive(path);
        archive.append(List.of(event(1L, 1L, "SCOUT", "lin-a")));

        // As when the disk fills up: the write fails and leaves half a line behind.
        Files.writeString(path, "1734|ABILITY_EXEC", java.nio.file.StandardOpenOption.APPEND);
        Files.move(path, disk);
        Files.createDirectory(path);
        assertThrows(IllegalStateException.class, () -> archive.append(List.of(event(2L, 2L, "SCOUT", "lin-a"))));
        Files.delete(path);
        Files.move(disk, path);

        archive.append(List.of(event(3L, 3L, "SCOUT", "lin-a")));
        assertEquals(List.of(1L, 3L), archive.readAll().stream().map(EcosystemTelemetryEvent::timestampMs).toList());
    }
}
