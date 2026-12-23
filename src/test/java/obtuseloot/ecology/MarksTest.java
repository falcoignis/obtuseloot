package obtuseloot.ecology;

import obtuseloot.abilities.*;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MarksTest {
    private static final UUID WORLD = new UUID(0, 6), MAKER = new UUID(0, 1), FINDER = new UUID(0, 2);
    private static final WorldPosition HERE = new WorldPosition(WORLD, 0, 0);
    private static final Thing ORE = block("diamond_ore", 30);
    private final LocalEcosystemHealthTest.Store store = new LocalEcosystemHealthTest.Store();
    private final LocalEcosystem ecosystem = new LocalEcosystem(store, new ArtifactManager(store), new LocalInheritancePool());
    private final Artifact leaver = item(MAKER), reader = item(FINDER);

    @Test void aMarkIsSeenFromFartherThanWhatItIsOnAndSaysOnlyWhatThatIs() {
        leave(ORE);
        var seen = nearest("mark_of_diamond_ore", 5);
        assertEquals(new Thing("marked:" + ORE.id(), "mark_of_diamond_ore", new TreeMap<>(), 30, 64, 0), seen);
        assertNull(nearest("mark_of_diamond_ore", 4), "24 blocks");
        assertNull(nearest("mark_of_coal_ore", 10));
        assertNull(ecosystem.marks().nearest(new UUID(0, 7), at(0), wanted("mark_of_diamond_ore", 10), any -> true), "another world");
        leave(block("diamond_ore", 12));
        assertEquals(12, nearest("mark_of_diamond_ore", 10).x());
    }

    @Test void aMarkOnABlockThatIsGoneIsRemovedWhenSomebodyLooksForIt() {
        leave(ORE);
        assertNull(ecosystem.marks().nearest(WORLD, at(0), wanted("mark_of_diamond_ore", 10), any -> false));
        assertNull(ecosystem.marks().on(ORE.id()));
    }

    @Test void creaturesAndAirBearNoMarksAndABlockBearsOne() {
        leave(new Thing(new UUID(0, 9).toString(), "cow", new TreeMap<>(), 3, 64, 0)); leave(block("cave_air", 4));
        assertNull(nearest("mark_of_cow", 10)); assertNull(nearest("mark_of_cave_air", 10));
        leave(ORE);
        var second = item(FINDER);
        ecosystem.marks().leave(WORLD, ORE, definition(), context(second), 80, 5);
        assertSame(second, ecosystem.marks().on(ORE.id()).context().artifact(), "the latest");
    }

    @Test void marksFadeWithTheEvidence() {
        leave(ORE);
        long window = obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks();
        for (long i = 0; i < window - 100; i++) ecosystem.advanceTick();
        assertNotNull(ecosystem.marks().on(ORE.id()));
        for (int i = 0; i < 100; i++) ecosystem.advanceTick();
        assertNull(ecosystem.marks().on(ORE.id()));
        assertNull(nearest("mark_of_diamond_ore", 10));
    }

    /** Both did something for the holder, so both can father new items. */
    @Test void whoeverFindsAThingByAMarkCreditsTheReaderAndTheOneWhoLeftIt() {
        leave(ORE);
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        var outcomes = ecosystem.acted(FINDER, ORE, false, HERE);
        assertEquals(List.of(reader, leaver), outcomes.stream().map(outcome -> outcome.context().artifact()).toList());
        assertEquals(Set.of(reader.getArtifactStorageKey(), leaver.getArtifactStorageKey()), new HashSet<>(ecosystem.pool().candidates(HERE, 20, 24_000).stream()
                .map(LocalInheritancePool.ParentCandidate::storageKey).toList()));
    }

    @Test void nobodyIsThankedWithoutBeingAsked() {
        leave(ORE);
        ecosystem.advanceTick();
        assertEquals(List.of(), ecosystem.acted(FINDER, ORE, false, HERE), "found without the mark");
        ecosystem.observe(read(leaver), (String) null);
        ecosystem.advanceTick();
        assertEquals(1, ecosystem.acted(MAKER, ORE, false, HERE).size(), "an item that reads its own mark counts once");
        ecosystem.observe(read(reader), ORE.id());
        ecosystem.advanceTick();
        assertEquals(List.of(), ecosystem.acted(FINDER, ORE, true, HERE), "clicking again what was clicked to ask");
    }

    private void leave(Thing thing) { ecosystem.marks().leave(WORLD, thing, definition(), context(leaver), 80, ecosystem.pool().gameTick()); }
    private Thing nearest(String kind, int range) { return ecosystem.marks().nearest(WORLD, at(0), wanted(kind, range), any -> true); }
    private static Sense.Nearest wanted(String kind, int range) { return new Sense.Nearest(new Sense.Kind(kind, new TreeMap<>()), range); }
    private static Thing at(double x) { return new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), x, 64, 0); }
    private static Thing block(String kind, int x) { return new Thing("block:" + WORLD + ":" + x + ":64:0", kind, new TreeMap<>(Map.of("lit", "true")), x, 64, 0); }
    private static AbilityDefinition definition() {
        var t = new AbilityRegistry().templateById(obtuseloot.abilities.effects.SenseEffect.ID);
        return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "", List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
    }
    private static AbilityEventContext context(Artifact item) {
        return new AbilityEventContext(definition().trigger(), item, item.getItemReputation(), 1, "test", AbilityRuntimeContext.passive(AbilitySource.OTHER), null, true).withPosition(HERE);
    }
    private static AbilityOutcomeObservation read(Artifact item) {
        var result = AbilityExecutionResult.observed(definition(), context(item), AbilityOutcomeType.INFORMATION, 1, null, "told")
                .withPerformance(new AbilityPerformanceMeasurement(1, 40)).withSubjects(List.of(Thing.MARKED + ORE.id()));
        return new AbilityOutcomeObservation(context(item), result, definition(), 0);
    }
    private static Artifact item(UUID holder) {
        var item = new Artifact(holder, EquipmentArchetype.IRON_PICKAXE);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(7);
        return item;
    }
}
