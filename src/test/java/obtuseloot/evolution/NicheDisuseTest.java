package obtuseloot.evolution;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityExecutionResult;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.telemetry.ArtifactRuntimeCache;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class NicheDisuseTest {
    private static final String ROUTE = "NAVIGATION_ANCHOR@ON_WORLD_SCAN";
    private static final String FRONTIER = "TRAIL_SENSE@ON_WORLD_SCAN";

    private final AtomicLong clock = new AtomicLong(0L);
    private final NicheBifurcationRegistry registry = new NicheBifurcationRegistry(1, 1, 0, clock::get);
    private final NichePopulationTracker tracker = new NichePopulationTracker(
            new EcosystemRoleClassifier(), new EcosystemSaturationModel(), registry);
    private final ArtifactUsageTracker usage = new ArtifactUsageTracker(new ArtifactRuntimeCache<>(16, 300_000L), tracker);

    private static Map<String, MechanicUtilitySignal> signals(double route, double frontier, double budget) {
        return Map.of(ROUTE, signal(ROUTE, route, budget), FRONTIER, signal(FRONTIER, frontier, budget));
    }

    private static MechanicUtilitySignal signal(String key, double utility, double budget) {
        return new MechanicUtilitySignal(key, utility, 1.0D, 1.0D, 0.0D, 0.0D, 0.0D, (long) budget, 1L, budget);
    }

    private static Artifact item(long seed) {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_sword");
        artifact.setArtifactSeed(seed);
        return artifact;
    }

    private void use(Artifact item, int times) {
        var t = new AbilityRegistry().templateById("precision.material_insight");
        var definition = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        for (int i = 0; i < times; i++) {
            var context = new AbilityEventContext(t.trigger(), item, new ArtifactReputation(), 1, "inspect",
                    AbilityRuntimeContext.intentional(AbilitySource.BLOCK_INSPECT), null, true);
            usage.trackAbilityExecution(item, context, AbilityExecutionResult.observed(definition, context,
                    AbilityOutcomeType.INFORMATION, 1, null, "measured").withObservationKey("key-" + i), definition);
        }
    }

    private int members() {
        return tracker.rollups().values().stream().mapToInt(NicheUtilityRollup::activeArtifacts).max().orElse(0);
    }

    @Test
    void childNichesDieOutOnceTheirItemsArePutAway() {
        tracker.recordTelemetry(1L, signals(4.0D, 1.0D, 10.0D));
        tracker.recordTelemetry(2L, signals(1.0D, 4.0D, 10.0D));
        tracker.evaluateBifurcations(1L);
        assertEquals(2, registry.dynamicNicheCount());

        tracker.markOutOfPlay(1L);
        tracker.markOutOfPlay(2L);
        for (int window = 2; window < 6; window++) {
            tracker.evaluateBifurcations(window);
        }
        assertEquals(0, registry.dynamicNicheCount());
        assertTrue(tracker.rollups().isEmpty(), "items out of play exert no pressure");
        assertTrue(((Map<?, ?>) tracker.analyticsSnapshot().get("specializationTrends")).isEmpty());
    }

    /** The counts are kept between changes, so every kind of change has to show up at once. */
    @Test
    void populationCountsFollowEveryChange() {
        assertEquals(0, members());
        tracker.recordTelemetry(1L, signals(4.0D, 1.0D, 10.0D));
        assertEquals(1, members());
        tracker.restore(2L, "lineage", signals(1.0D, 4.0D, 10.0D));
        assertEquals(2, members());
        tracker.transferIdentity(2L, 3L, "lineage", signals(1.0D, 4.0D, 10.0D));
        assertEquals(2, members());
        tracker.markDiscarded(3L);
        assertEquals(1, members());
        double before = tracker.rollups().get(MechanicNicheTag.NAVIGATION).validatedUtility();
        tracker.recordTelemetry(1L, signals(6.0D, 1.0D, 12.0D));
        assertTrue(tracker.rollups().get(MechanicNicheTag.NAVIGATION).validatedUtility() > before);
    }

    @Test
    void useEarlierInTheSameIntervalStillCounts() {
        tracker.recordTelemetry(1L, signals(4.0D, 1.0D, 10.0D));
        tracker.recordTelemetry(2L, signals(1.0D, 4.0D, 10.0D));
        tracker.markOutOfPlay(1L);
        tracker.evaluateBifurcations(1L);
        assertTrue(registry.isDynamicNiche(tracker.effectiveNicheName(1L)));
        tracker.evaluateBifurcations(2L);
        assertEquals(1, members());
    }

    @Test
    void restoredHistoryIsABaselineNotWorkDoneNow() {
        tracker.restore(1L, "lin", signals(400.0D, 1.0D, 100.0D));
        tracker.restore(2L, "lin", signals(400.0D, 1.0D, 100.0D));
        assertEquals(2, members(), "restored items count in the population straight away");
        tracker.evaluateBifurcations(1L);
        assertEquals("NAVIGATION", tracker.effectiveNicheName(1L), "years of history earn no child niche by themselves");

        // This interval's work favours the frontier even though the lifetime totals favour the route.
        tracker.recordTelemetry(1L, "lin", signals(401.0D, 6.0D, 110.0D));
        tracker.evaluateBifurcations(2L);
        String child = tracker.effectiveNicheName(1L);
        assertEquals(registry.assignChildNiche("NAVIGATION", new EcosystemRoleClassifier()
                .subnicheForSignal(FRONTIER, MechanicNicheTag.NAVIGATION)), child);
    }

    @Test
    void aLateObservationOfAPutAwayItemDoesNotReplayItsHistoryOrKeepItInPlay() {
        Artifact item = item(7L);
        usage.trackEquipped(item);
        use(item, 4);
        usage.trackUnequipped(item);
        tracker.evaluateBifurcations(1L);
        tracker.evaluateBifurcations(2L);
        assertEquals(0, members());

        long before = usage.profileFor(item).utilitySignalsByMechanic().values().iterator().next().attempts();
        use(item, 1);
        assertEquals(1, members());
        assertEquals(before + 1, usage.profileFor(item).utilitySignalsByMechanic().values().iterator().next().attempts());
        tracker.evaluateBifurcations(3L);
        tracker.evaluateBifurcations(4L);
        assertEquals(0, members(), "an effect that reports after the item was put away does not pin it");
    }

    @Test
    void aNewSeedKeepsTheItemsPlaceAndItsCurrentInterval() {
        tracker.recordTelemetry(1L, signals(4.0D, 1.0D, 10.0D));
        tracker.recordTelemetry(2L, signals(1.0D, 4.0D, 10.0D));
        tracker.transferIdentity(1L, 9L, "lin", signals(4.0D, 1.0D, 10.0D));
        tracker.evaluateBifurcations(1L);
        assertEquals(2, members());
        assertTrue(registry.isDynamicNiche(tracker.effectiveNicheName(9L)));
        assertEquals(MechanicNicheTag.GENERALIST, tracker.nicheProfile(1L).dominantNiche(), "the old identity is gone");
    }

    /** An awakening or convergence gives the item a new seed. Its past stays with it, and does not count as new work. */
    @Test
    void aChangedIdentityKeepsItsHistoryWithoutCountingItTwice() throws Exception {
        var before = item(41L);
        use(before, 4);
        var worked = UtilityHistoryRollup.parse(UtilityHistoryRollup.fromProfile(usage.profileFor(before)).encode()).signalByMechanicTrigger();
        assertFalse(worked.isEmpty());
        tracker.evaluateBifurcations(1L); // closes the interval that work belongs to

        var after = item(42L);
        usage.transitionIdentity(before, after);
        assertEquals(worked, UtilityHistoryRollup.parse(after.getLastUtilityHistory()).signalByMechanicTrigger(),
                "New abilities are chosen from what the item has done");
        assertEquals(0.0D, newWork(42L), 1.0e-9D);
        use(after, 1);
        double one = newWork(42L);
        assertTrue(one > 0.0D);
        double lifetime = UtilityHistoryRollup.fromProfile(usage.profileFor(after)).signalByMechanicTrigger().values().stream()
                .mapToDouble(MechanicUtilitySignal::validatedUtility).sum();
        assertTrue(one < lifetime / 2, one + " of " + lifetime + " is new");
    }

    private double newWork(long seed) throws Exception {
        var field = NichePopulationTracker.class.getDeclaredField("intervalEvidenceByArtifact"); field.setAccessible(true);
        double utility = 0.0D;
        for (Object evidence : ((Map<?, Map<?, ?>>) field.get(tracker)).getOrDefault(seed, Map.of()).values()) {
            var accessor = evidence.getClass().getDeclaredMethod("utility"); accessor.setAccessible(true);
            utility += (double) accessor.invoke(evidence);
        }
        return utility;
    }
}
