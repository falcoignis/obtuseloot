package obtuseloot.ecology;

import obtuseloot.abilities.*;
import obtuseloot.artifacts.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FollowThroughTest {
    private static final UUID HOLDER = new UUID(0, 5);
    private static final WorldPosition HERE = new WorldPosition(new UUID(0, 6), 0, 0), THERE = new WorldPosition(new UUID(0, 6), 9, 0);
    private final FollowThrough followThrough = new FollowThrough();
    private final Artifact item = item();

    @Test void aReportCountsOnceWhenItsHolderActsOnWhatItNamed() {
        followThrough.told(report(item, "precision.material_insight", "ore", "chest"), null, 100);
        assertEquals(List.of(), followThrough.acted(HOLDER, "ore", false, THERE, 100), "the act that caused it");
        assertEquals(List.of(), followThrough.acted(new UUID(0, 8), "ore", false, THERE, 101), "somebody else");
        assertEquals(List.of(), followThrough.acted(HOLDER, "stone", false, THERE, 101), "something else");
        var earned = followThrough.acted(HOLDER, "ore", false, THERE, 102);
        assertEquals(1, earned.size());
        var outcome = earned.getFirst();
        assertTrue(outcome.liveMeasured());
        assertSame(item, outcome.context().artifact());
        assertEquals(THERE, outcome.context().position());
        assertEquals("acted:ore", outcome.result().observationKey());
        assertEquals(40, outcome.result().performance().recoveryTicks(), "using it had the same price");
        assertEquals(List.of(), followThrough.acted(HOLDER, "ore", false, THERE, 103), "only once");
        assertEquals(1, followThrough.acted(HOLDER, "chest", false, THERE, 104).size(), "the other thing it named");
    }

    /** Otherwise clicking the same block over and over would breed items that only name what was clicked. */
    @Test void clickingTheSameThingAgainProvesNothingButBreakingItDoes() {
        followThrough.told(report(item, "precision.material_insight", "ore", "chest"), "ore", 100);
        assertEquals(List.of(), followThrough.acted(HOLDER, "ore", true, HERE, 105));
        assertEquals(1, followThrough.acted(HOLDER, "chest", true, HERE, 106).size());
        assertEquals(1, followThrough.acted(HOLDER, "ore", false, HERE, 107).size());
    }

    @Test void oneActCreditsEachAbilityOnceAndOldReportsNot() {
        var other = item();
        followThrough.told(report(item, "precision.material_insight", "ore"), null, 0);
        followThrough.told(report(item, "precision.material_insight", "ore"), null, 200);
        followThrough.told(report(item, "survival.weather_omen", "ore"), null, 210);
        followThrough.told(report(other, "precision.material_insight", "ore"), null, 220);
        assertEquals(3, followThrough.acted(HOLDER, "ore", false, HERE, 300).size());
        assertEquals(0, followThrough.acted(HOLDER, "ore", false, HERE, 301).size(), "earlier reports about it are settled too");
        followThrough.told(report(item, "precision.material_insight", "ore"), null, 1000);
        assertEquals(0, followThrough.acted(HOLDER, "ore", false, HERE, 1001 + FollowThrough.WINDOW_TICKS).size(), "too long ago");
    }

    @Test void anItemThatChangedHandsEarnsNothingFromItsFormerHolder() {
        var traded = item();
        followThrough.told(report(traded, "precision.material_insight", "ore"), null, 100);
        traded.setOwnerId(new UUID(0, 8));
        assertEquals(List.of(), followThrough.acted(HOLDER, "ore", false, HERE, 101));
        assertEquals(List.of(), followThrough.acted(new UUID(0, 8), "ore", false, HERE, 102));
    }

    @Test void breedingWaitsForTheActWhilePhysicalEffectsCountAtOnce() {
        var pool = new LocalInheritancePool();
        var store = new LocalEcosystemHealthTest.Store();
        var ecosystem = new LocalEcosystem(store, new ArtifactManager(store), pool);
        ecosystem.observe(report(item, "precision.material_insight", "ore"), (String) null);
        ecosystem.advanceTick();
        assertEquals(List.of(), pool.candidates(HERE, 20, 24_000));
        ecosystem.acted(HOLDER, new obtuseloot.abilities.sense.Thing("ore", "iron_ore", new TreeMap<>(), 0, 0, 0), false, HERE);
        var parents = pool.candidates(HERE, 20, 24_000);
        assertEquals(List.of(item.getArtifactStorageKey()), parents.stream().map(LocalInheritancePool.ParentCandidate::storageKey).toList());
        assertEquals(Map.of("iron_ore", 1L), pool.holderTargetAttempts(HOLDER, 24_000));
        var harvester = item();
        ecosystem.observe(LocalInheritancePoolTest.observation(harvester, HERE, true, 1, 0, "replanted"));
        assertEquals(2, pool.candidates(HERE, 20, 24_000).size());
    }

    private static AbilityOutcomeObservation report(Artifact item, String ability, String... things) {
        var t = new AbilityRegistry().templateById(ability);
        var definition = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        var context = new AbilityEventContext(definition.trigger(), item, item.getItemReputation(), 1, "test",
                AbilityRuntimeContext.passive(AbilitySource.OTHER), null, true).withPosition(HERE);
        var result = AbilityExecutionResult.observed(definition, context, AbilityOutcomeType.INFORMATION, 1, null, "told")
                .withPerformance(new AbilityPerformanceMeasurement(1, 40)).withSubjects(List.of(things));
        return new AbilityOutcomeObservation(context, result, definition, 0);
    }
    private static Artifact item() {
        var item = new Artifact(HOLDER, EquipmentArchetype.IRON_PICKAXE);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(7);
        return item;
    }
}
