package obtuseloot.ecology;

import obtuseloot.abilities.*;
import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LocalInheritancePoolTest {
    private final UUID world = new UUID(0, 10);
    private final WorldPosition origin = new WorldPosition(world, 0, 0);

    @Test void twentyChunksIsAnInclusiveSameWorldHorizontalCircle() {
        assertTrue(origin.within(new WorldPosition(world, 320, 0), 20));
        assertFalse(origin.within(new WorldPosition(world, 320.01, 0), 20));
        assertFalse(origin.within(new WorldPosition(world, 320, 320), 20));
        assertFalse(origin.within(new WorldPosition(new UUID(0, 11), 0, 0), 20));
        assertTrue(new WorldPosition(world, -0.1, -0.1).within(new WorldPosition(world, 0.1, 0.1), 1));
    }

    @Test void noServerWideFallbackWhenOnlyDistantOrOtherWorldParentsExist() {
        var pool = new LocalInheritancePool();
        pool.record(observation(item(1), new WorldPosition(world, 321, 0), true, 1, 1, "far"), 100);
        pool.record(observation(item(2), new WorldPosition(new UUID(0, 20), 0, 0), true, 1, 1, "other-world"), 100);
        assertNull(pool.choose(origin, 20, 100, new Random(1)));
        assertEquals(1, pool.candidates(origin, 21, 100).size());
    }

    @Test void localScoringDoesNotImportFailureOrSuccessFromOutsideTheRadius() {
        var pool = new LocalInheritancePool();
        var parent = item(1);
        pool.record(observation(parent, origin, true, 1, 1, "local"), 100);
        for (int i = 0; i < 20; i++) pool.record(observation(parent, new WorldPosition(world, 2000, 0), true, 0, -1, "far"), 100);
        assertEquals(1, pool.candidates(origin, 20, 100).size());
        assertTrue(pool.candidates(new WorldPosition(world, 2000, 0), 20, 100).isEmpty());
        assertEquals(1, pool.candidates(origin, 20, 100).getFirst().attempts());
    }

    @Test void classificationsAndMissingPositionsNeverBecomeBreeders() {
        var pool = new LocalInheritancePool();
        pool.record(observation(item(1), origin, false, 1, 1, "offline"), 100);
        pool.record(observation(item(2), null, true, 1, 1, "unknown-position"), 100);
        assertTrue(pool.candidates(origin, 20, 100).isEmpty());
    }

    @Test void reproductionFitnessIgnoresArtificialNicheBonusInTheOldUtilityDelta() {
        var first = new LocalInheritancePool();
        var second = new LocalInheritancePool();
        var artifact = item(1);
        first.record(observation(artifact, origin, true, 1, 10000, "actual-target"), 100);
        second.record(observation(artifact, origin, true, 1, -10000, "actual-target"), 100);
        assertEquals(first.candidates(origin, 20, 100), second.candidates(origin, 20, 100));
    }

    @Test void failuresMakeNoParentAndTakeNothingFromWhatWorked() {
        var pool = new LocalInheritancePool();
        var parent = item(1);
        for (int i = 0; i < 16; i++) pool.record(observation(parent, origin, true, 0, -1, "failure"), 100);
        assertNull(pool.choose(origin, 20, 100, new Random(1)));
        pool.record(observation(parent, origin, true, 1, 1, "success"), 100);
        assertEquals(parent.getArtifactStorageKey(), pool.choose(origin, 20, 100, new Random(1)).storageKey());
        assertEquals(1, pool.candidates(origin, 20, 100).getFirst().fitness());
    }

    /** Neither the type of an ability nor how it was started is worth more than another. */
    @Test void onlyTheMeasuredBenefitCounts() {
        var pool = new LocalInheritancePool();
        long id = 0;
        for (var type : List.of(AbilityOutcomeType.INFORMATION, AbilityOutcomeType.WORLD_INTERACTION, AbilityOutcomeType.CROP_REPLANT))
            for (var runtime : List.of(AbilityRuntimeContext.intentional(AbilitySource.OTHER), AbilityRuntimeContext.passive(AbilitySource.OTHER))) {
                var measured = observation(item(++id), origin, true, 1, 0, "same");
                var context = new AbilityEventContext(measured.context().trigger(), measured.context().artifact(), new ArtifactReputation(), 1,
                        "test", runtime, null, true).withPosition(origin);
                pool.record(new AbilityOutcomeObservation(context, AbilityExecutionResult.observed(measured.definition(), context, type, 1, null, "measured"),
                        measured.definition(), 0), 100);
            }
        assertEquals(Collections.nCopies(6, 1.0), pool.candidates(origin, 20, 100).stream().map(LocalInheritancePool.ParentCandidate::fitness).toList());
    }

    /** What a holder does a thousand times is one kind of doing, so it cannot drown what they do once. */
    @Test void everyKindOfThingTheHolderDealsWithCountsTheSame() {
        var pool = new LocalInheritancePool();
        UUID miner = new UUID(0, 1), stranger = new UUID(0, 2);
        for (int i = 0; i < 90; i++) pool.record(observation(item(1), origin, true, 1, 0, "stone" + i), "stone", 100);
        for (int i = 0; i < 30; i++) pool.record(observation(item(2), origin, true, 1, 0, "stone" + i), "stone", 100);
        pool.record(observation(item(3), origin, true, 1, 0, "lever"), "lever", 100);
        pool.record(observation(item(4), origin, true, 1, 0, "bell"), "bell", 100);
        for (int i = 0; i < 1000; i++) pool.did(miner, "stone");
        pool.did(miner, "lever"); pool.did(miner, "dirt");
        assertEquals(Map.of(1L, .375, 2L, .125, 3L, .5), chances(pool, miner), "stone and lever half each, nothing served dirt");
        assertEquals(Map.of(1L, .75 / 3, 2L, .25 / 3, 3L, 1 / 3.0, 4L, 1 / 3.0), chances(pool, stranger), "nothing known, so every kind served here");
        assertEquals(chances(pool, stranger), chances(pool, null));
        for (int i = 0; i < 100; i++) assertNotEquals(4, pool.choose(origin, miner, 20, 100, new Random(i), any -> true).seed());
    }
    private Map<Long, Double> chances(LocalInheritancePool pool, UUID holder) {
        var chances = new HashMap<Long, Double>();
        for (var parent : pool.candidates(origin, holder, 20, 100)) chances.put(parent.seed(), parent.fitness());
        return chances;
    }

    /** Nobody clicks a jump or a remembered place, so acting on things must not shut those abilities out. */
    @Test void movingAndReturningAreKindsEverybodyDealsWith() {
        var pool = new LocalInheritancePool();
        UUID farmer = new UUID(0, 1), newcomer = new UUID(0, 2);
        pool.record(observation(item(1), origin, true, 1, 0, "jump"), ActionTarget.NONE, 100);
        pool.record(observation(item(2), origin, true, 1, 0, "back"), ActionTarget.PLACE, 100);
        pool.record(observation(item(3), origin, true, 1, 0, "wheat"), "wheat", 100);
        pool.record(observation(item(4), origin, true, 1, 0, "bell"), "bell", 100);
        pool.did(farmer, "wheat");
        assertEquals(Map.of(1L, 1 / 3.0, 2L, 1 / 3.0, 3L, 1 / 3.0), chances(pool, farmer));
        assertEquals(Map.of(1L, .25, 2L, .25, 3L, .25, 4L, .25), chances(pool, newcomer), "acted on nothing yet");
    }

    @Test void beingOfUseForOneThingAgainAndAgainIsOneUse() {
        var pool = new LocalInheritancePool();
        for (int i = 0; i < 100; i++) pool.record(observation(item(1), origin, true, 1, 0, "acted:one-chest"), "chest", 100);
        for (int i = 0; i < 3; i++) pool.record(observation(item(2), origin, true, 1, 0, "acted:chest" + i), "chest", 100);
        assertEquals(Map.of(1L, .25, 2L, .75), chances(pool, null));
        assertEquals(chances(pool, null).keySet(), Set.of(1L, 2L));
        pool.record(observation(item(1), origin, true, 1, 0, null), "chest", 100);
        pool.record(observation(item(1), origin, true, 1, 0, null), "chest", 100);
        assertEquals(Map.of(1L, .5, 2L, .5), chances(pool, null), "a use that names no thing counts each time");
    }

    @Test void whatAHolderDidIsForgottenAfterTheEvidenceWindow() {
        var pool = new LocalInheritancePool();
        var miner = new UUID(0, 1);
        pool.did(miner, "stone");
        for (int i = 0; i < 60; i++) pool.advanceTick(100);
        pool.did(miner, "lever");
        assertEquals(Set.of("lever", "stone"), pool.kindsOf(miner, 100));
        for (int i = 0; i < 40; i++) pool.advanceTick(100);
        assertEquals(Set.of("lever"), pool.kindsOf(miner, 100));
        for (int i = 0; i < 100; i++) pool.advanceTick(100);
        assertEquals(Set.of(), pool.kindsOf(miner, 1_000_000), "and takes no memory");
    }

    /** What a birth knows of its parent (2026-12-31): the abilities that were of use within the window and by which parts, also after a restart. */
    /** What may come up in a new ability's draw: of use, here, lately, by an item as it is now (2026-12-31). */
    @Test void whatIsInUseHereIsWhatWasOfUseHereLatelyByItemsAsTheyAre() {
        var pool = new LocalInheritancePool();
        pool.record(observation(item(1), origin, true, 1, 0, "early"), 100);
        for (int i = 0; i < 60; i++) pool.advanceTick(100);
        pool.record(observation(item(2), origin, true, 0, -1, "failed"), 100);
        pool.record(observation(item(3), new WorldPosition(world, 321, 0), true, 1, 0, "far"), 100);
        pool.record(observation(item(4), origin, true, 1, 0, "other genes"), 100);
        pool.record(observation(item(5), origin, true, 1, 0, "here"), 100);
        String ability = observation(item(5), origin, true, 1, 0, "").definition().id();
        java.util.function.Supplier<Map<String, Set<String>>> used = () -> {
            var found = new TreeMap<String, Set<String>>();
            pool.inUse(origin, 20, 100, candidate -> !candidate.storageKey().equals(item(4).getArtifactStorageKey())).forEach((item, by) -> found.put(item.storageKey(), by));
            return found;
        };
        assertEquals(Map.of(item(1).getArtifactStorageKey(), Set.of(ability), item(5).getArtifactStorageKey(), Set.of(ability)), used.get());
        for (int i = 0; i < 45; i++) pool.advanceTick(100);
        assertEquals(Map.of(item(5).getArtifactStorageKey(), Set.of(ability)), used.get(), "the first is out of the window");
        // Only the kind of place nearest to the birthplace counts, as it does for who may be the parent.
        var places = new LocalInheritancePool();
        for (int light : new int[]{15, 4, 1, 4}) places.record(observation(item(20 + light), new WorldPosition(world, 0, 0, new HabitatContext(light)), true, 1, 0, "in " + light), 100);
        var found = new TreeSet<String>();
        places.inUse(new WorldPosition(world, 0, 0, new HabitatContext(5)), 20, 100, candidate -> true).keySet().forEach(item -> found.add(item.storageKey()));
        assertEquals(Set.of(item(24).getArtifactStorageKey()), found);
        assertEquals(found, places.candidates(new WorldPosition(world, 0, 0, new HabitatContext(5)), 20, 100).stream().map(LocalInheritancePool.ParentCandidate::storageKey).collect(java.util.stream.Collectors.toSet()));
    }

    @Test void whatAnItemWasOfUseByIsKnownByAbilityAndPart() throws Exception {
        var pool = new LocalInheritancePool();
        var parent = item(1); var other = item(2);
        var genome = obtuseloot.abilities.genome.GenomeRevision.capture(parent);
        java.util.function.BiFunction<LocalInheritancePool, Artifact, Proven> known = (from, item) -> from.proven(item.getArtifactStorageKey(), obtuseloot.abilities.genome.GenomeRevision.capture(item), 100);
        assertEquals(Proven.NOTHING, known.apply(pool, parent));
        pool.record(by(observation(parent, origin, true, 0, -1, "failed"), 4), 100);
        assertEquals(Proven.NOTHING, known.apply(pool, parent), "what did not work was of no use");
        pool.record(by(observation(parent, origin, true, 1, 0, "early"), 3), 100);
        for (int i = 0; i < 60; i++) pool.advanceTick(100);
        var elsewhere = new WorldPosition(world, 5000, 0);
        pool.record(by(observation(parent, elsewhere, true, 1, 0, "stone"), 0), 100);
        pool.record(by(observation(parent, origin, true, 1, 0, "cow"), 2, 0), 100);
        pool.record(observation(other, origin, true, 1, 0, "cow"), 100);
        String ability = observation(parent, origin, true, 1, 0, "").definition().id();
        assertEquals(new Proven(Map.of(ability, Set.of(0, 2, 3))), known.apply(pool, parent));
        assertEquals(new Proven(Map.of(ability, Set.of())), known.apply(pool, other), "of use, by no part that is known");
        var reopened = LocalInheritancePool.decode(pool.encode());
        assertEquals(known.apply(pool, parent), known.apply(reopened, parent));
        assertEquals(known.apply(pool, other), known.apply(reopened, other));
        assertEquals(pool.encode(), reopened.encode());
        assertEquals(Proven.NOTHING, pool.proven(parent.getArtifactStorageKey(), new obtuseloot.abilities.genome.GenomeRevision(genome.seed(), genome.revision() + 1), 100), "with other genes it is not that item any more");
        for (int i = 0; i < 40; i++) pool.advanceTick(100);
        assertEquals(new Proven(Map.of(ability, Set.of(0, 2))), known.apply(pool, parent), "the first is out of the window");
        // A state saved before parts were kept is read as it was.
        var older = LocalInheritancePool.decode(pool.encode().replaceAll("(?m)^ +parts:\\n( +- .*\\n)+", ""));
        assertEquals(new Proven(Map.of(ability, Set.of())), known.apply(older, parent));
    }
    private static AbilityOutcomeObservation by(AbilityOutcomeObservation use, Integer... parts) {
        return new AbilityOutcomeObservation(use.context(), use.result().withParts(obtuseloot.abilities.sense.Parts.of(List.of(parts))), use.definition(), use.utilityDelta());
    }

    @Test void restartPreservesEvidenceAndClock() {
        var pool = new LocalInheritancePool();
        var parent = item(1);
        pool.record(observation(parent, origin, true, 1, 1, "same-target"), 10);
        for (int i = 0; i < 5; i++) pool.advanceTick(10);
        var restored = LocalInheritancePool.decode(pool.encode());
        assertEquals(5, restored.gameTick());
        assertEquals(pool.candidates(origin, 20, 10), restored.candidates(origin, 20, 10));
        for (int i = 0; i < 16; i++) {
            var outcome = observation(parent, origin, true, 1, 1, "same-target");
            pool.record(outcome, 10); restored.record(outcome, 10);
        }
        assertEquals(pool.candidates(origin, 20, 10), restored.candidates(origin, 20, 10));
        for (int i = 0; i < 10; i++) restored.advanceTick(10);
        assertTrue(restored.candidates(origin, 20, 10).isEmpty());
    }

    @Test void corruptStateCannotSilentlyResetEvolution() {
        assertThrows(IllegalStateException.class, () -> LocalInheritancePool.decode("version: 9\ngame-tick: 0\n"));
        assertThrows(IllegalStateException.class, () -> LocalInheritancePool.decode("version: 1\ngame-tick: -1\n"));
        assertThrows(IllegalStateException.class, () -> LocalInheritancePool.decode("not: [yaml"));
    }
    @Test void recoveryCostsUsesNotTheValueOfOneAndSurvivesRestartWithoutImportingOldUtilityBonuses() {
        var pool = new LocalInheritancePool();
        var low = observation(item(1), origin, true, .6, 9999, "low");
        var high = observation(item(2), origin, true, .6, -9999, "high");
        pool.record(new AbilityOutcomeObservation(low.context(), low.result().withPerformance(new AbilityPerformanceMeasurement(.6, 30)), low.definition(), low.utilityDelta()), 100);
        pool.record(new AbilityOutcomeObservation(high.context(), high.result().withPerformance(new AbilityPerformanceMeasurement(.6, 90)), high.definition(), high.utilityDelta()), 100);
        var single = pool.candidates(origin, 20, 100);
        assertEquals(2, single.size()); assertEquals(single.get(0).fitness(), single.get(1).fitness(), "One use is valued by its benefit");
        // A shorter recovery fits another use into the same window; that is where recovery is counted.
        var again = observation(item(1), origin, true, .6, 9999, "low-again");
        pool.record(new AbilityOutcomeObservation(again.context(), again.result().withPerformance(new AbilityPerformanceMeasurement(.6, 30)), again.definition(), again.utilityDelta()), 100);
        var candidates = pool.candidates(origin, 20, 100);
        assertEquals(2, candidates.size()); assertTrue(candidates.get(0).fitness() > candidates.get(1).fitness());
        assertEquals(candidates, LocalInheritancePool.decode(pool.encode()).candidates(origin, 20, 100));
        assertThrows(IllegalStateException.class, () -> LocalInheritancePool.decode(pool.encode().replace("recovery-ticks: 30", "recovery-ticks: -1")));
        assertThrows(IllegalStateException.class, () -> LocalInheritancePool.decode(pool.encode().replace("benefit: 0.6", "benefit: .NaN")));
    }

    static Artifact item(long id) {
        var artifact = new Artifact(new UUID(0, 90), "wooden_sword");
        artifact.setArtifactStorageKey("artifact:" + new UUID(0, id));
        artifact.setArtifactSeed(id);
        artifact.setLatentLineage("lineage-" + id);
        return artifact;
    }

    static AbilityOutcomeObservation observation(Artifact artifact, WorldPosition position, boolean live,
                                                  double amount, double oldDelta, String key) {
        var t = new AbilityRegistry().templateById("precision.material_insight");
        var definition = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        var context = new AbilityEventContext(t.trigger(), artifact, new ArtifactReputation(), 1, "inspect",
                AbilityRuntimeContext.intentional(AbilitySource.BLOCK_INSPECT), null, live).withPosition(position);
        var result = AbilityExecutionResult.observed(definition, context, AbilityOutcomeType.CROP_REPLANT, amount, null, "measured")
                .withObservationKey(key);
        return new AbilityOutcomeObservation(context, result, definition, oldDelta);
    }
}
