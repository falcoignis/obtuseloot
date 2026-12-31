package obtuseloot.ecology;

import obtuseloot.abilities.*;
import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.abilities.sense.Parts;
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
    private final ArtifactManager artifacts = new ArtifactManager(store);
    private final LocalEcosystem ecosystem = new LocalEcosystem(store, artifacts, new LocalInheritancePool());
    private final Artifact leaver = item(MAKER), reader = item(FINDER);

    @Test void aMarkIsSeenFromFartherThanWhatItIsOnAndSaysOnlyWhatThatIs() {
        leave(ORE);
        var seen = nearest("mark_of_diamond_ore", 5);
        assertEquals(new Thing("marked:" + ORE.id(), "mark_of_diamond_ore", new TreeMap<>(), 30.5, 64, .5), seen);
        assertNull(nearest("mark_of_diamond_ore", 4), "24 blocks");
        assertNull(nearest("mark_of_coal_ore", 10));
        assertNull(ecosystem.marks().nearest(new UUID(0, 7), at(0), wanted("mark_of_diamond_ore", 10), any -> true), "another world");
        leave(block("diamond_ore", 12));
        assertEquals(12.5, nearest("mark_of_diamond_ore", 10).x());
    }

    @Test void aMarkOnABlockThatIsGoneIsRemovedWhenSomebodyLooksForIt() {
        leave(ORE);
        assertNull(ecosystem.marks().nearest(WORLD, at(0), wanted("mark_of_diamond_ore", 10), any -> false));
        assertNull(ecosystem.marks().on(ORE.id()));
    }

    @Test void theBlockThatWasClickedIsNotFoundByItsMarkAndNobodyIsSentWhereNobodyCanLook() {
        leave(ORE); leave(block("diamond_ore", 33));
        assertEquals(33.5, ecosystem.marks().nearest(WORLD, ORE, wanted("mark_of_diamond_ore", 10), any -> true).x(), "not the one it starts from");
        assertNull(ecosystem.marks().nearest(WORLD, at(0), wanted("mark_of_diamond_ore", 10), any -> null), "in a chunk that is not loaded");
        assertNotNull(ecosystem.marks().on(ORE.id()), "but the mark stays");
    }

    @Test void whoeverLedTheHolderIsThankedAlthoughSomebodyMarkedTheBlockAnewOnTheWay() {
        leave(ORE);
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        ecosystem.marks().leave(WORLD, ORE, maker(reader));
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        assertEquals(List.of(reader, leaver), ecosystem.acted(FINDER, ORE, false, HERE).stream().map(outcome -> outcome.context().artifact()).toList());
        assertEquals(Set.of(), ecosystem.pool().kindsOf(MAKER, 24_000), "the maker's owner did nothing with ore");
        assertEquals(Set.of("diamond_ore"), ecosystem.pool().kindsOf(FINDER, 24_000));
    }

    @Test void breakingTheBlockTakesItsMarkAwayAndClickingDoesNot() {
        leave(ORE);
        ecosystem.acted(FINDER, ORE, true, HERE);
        assertNotNull(ecosystem.marks().on(ORE.id()));
        ecosystem.acted(FINDER, ORE, false, HERE);
        assertNull(ecosystem.marks().on(ORE.id()));
    }

    @Test void marksAreSavedAlthoughTheRestOfTheEcologyCannotBe() {
        store.refusesEcology = true;
        leave(ORE);
        assertThrows(IllegalStateException.class, ecosystem::save);
        assertNotNull(Marks.decode(store.marks).on(ORE.id()));
    }

    @Test void creaturesAndAirBearNoMarksAndABlockBearsOne() {
        leave(new Thing(new UUID(0, 9).toString(), "cow", new TreeMap<>(), 3, 64, 0)); leave(block("cave_air", 4));
        assertNull(nearest("mark_of_cow", 10)); assertNull(nearest("mark_of_cave_air", 10));
        leave(ORE);
        var second = item(FINDER);
        ecosystem.marks().leave(WORLD, ORE, maker(second));
        assertEquals(second.getArtifactStorageKey(), ecosystem.marks().on(ORE.id()).maker().item(), "the latest");
    }

    /** The owner: a mark that fades after twenty minutes is no use. */
    @Test void aMarkStaysAsLongAsItsBlockAndEarnsCreditLongAfterwards() {
        leave(ORE);
        long window = obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks();
        for (long i = 0; i < 3 * window; i++) ecosystem.advanceTick();
        assertNotNull(nearest("mark_of_diamond_ore", 10));
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        assertEquals(2, ecosystem.acted(FINDER, ORE, false, HERE).size());
        assertEquals(2, ecosystem.pool().candidates(HERE, 20, window).size());
    }

    @Test void marksSurviveARestartAndAreWrittenOnlyWhenTheyChanged() {
        leave(ORE); leave(block("wheat", -7)); ecosystem.marks().leave(WORLD, block("wheat", 5), maker(reader));
        ecosystem.save();
        assertEquals(1, store.markSaves);
        ecosystem.save();
        assertEquals(1, store.markSaves, "nothing new to write");
        var restarted = new LocalEcosystem(store, new ArtifactManager(store));
        for (var thing : List.of(ORE, block("wheat", -7), block("wheat", 5))) {
            var before = ecosystem.marks().on(thing.id()); var after = restarted.marks().on(thing.id());
            assertEquals(before.maker(), after.maker()); assertEquals(before.seen(), after.seen()); assertEquals(WORLD, after.world());
        }
        restarted.observe(read(reader), (String) null);
        restarted.advanceTick();
        assertEquals(List.of(reader.getArtifactStorageKey(), leaver.getArtifactStorageKey()), restarted.acted(FINDER, ORE, true, HERE).stream()
                .map(outcome -> outcome.context().artifact().getArtifactStorageKey()).toList());
        assertFalse(restarted.marks().changed());
        restarted.marks().remove(ORE.id());
        restarted.save();
        assertNull(new LocalEcosystem(store, new ArtifactManager(store)).marks().on(ORE.id()));
    }

    @Test void damagedMarksAreRefusedInsteadOfStartingEmpty() {
        leave(ORE);
        String good = ecosystem.marks().encode();
        assertEquals(good, Marks.decode(good).encode());
        assertEquals("marks 1 0\n", Marks.decode("marks 1 0\n").encode());
        for (String bad : List.of("", "marks 2 0\n", good.replace("marks 1 1", "marks 1 2"), good.substring(0, good.length() - 3), good.replace(":64:", ":"),
                good.replace("diamond_ore", "cave_air"), good + good.lines().toList().getLast() + "\n", good.replaceFirst("maker artifact:", "maker player:")))
            assertThrows(IllegalStateException.class, () -> Marks.decode(bad), bad);
    }

    @Test void onlyTheNewestMarksAreKept() {
        for (int x = 0; x <= Marks.KEPT_PER_KIND; x++) leave(block("wheat", x));
        assertNull(ecosystem.marks().on(block("wheat", 0).id()));
        assertNotNull(ecosystem.marks().on(block("wheat", 1).id()));
        for (int x = 0; x <= Marks.KEPT; x++) leave(block("kind_" + x / 1000, 10_000 + x));
        assertNull(ecosystem.marks().on(block("wheat", 1024).id()));
        assertTrue(ecosystem.marks().encode().startsWith("marks 1 " + Marks.KEPT + "\n"));
    }

    /** A mark can outlast the item as it was, and nothing is owed to genes or abilities that are gone. */
    @Test void aMakerThatHasChangedOrCannotBeFoundEarnsNothingAndStopsNobody() {
        leave(ORE);
        leaver.setArtifactSeed(8);
        assertEquals(1, findByMark(ORE).size());
        var wheat = block("wheat", 3);
        ecosystem.marks().leave(WORLD, wheat, new Marks.Maker(ArtifactStorageKeys.create(), GenomeRevision.capture(reader), ability().id()));
        assertEquals(1, findByMark(wheat).size());
        assertNotNull(ecosystem.marks().on(wheat.id()));
        assertNotNull(ecosystem.createEquipment(FINDER, EquipmentArchetype.IRON_AXE, HERE).getParentStorageKey());
    }
    private List<AbilityOutcomeObservation> findByMark(Thing thing) {
        ecosystem.observe(read(reader, thing), (String) null);
        ecosystem.advanceTick();
        return ecosystem.acted(FINDER, thing, true, HERE); // a click, which leaves the block and its mark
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

    /** Each of the two by the part that led there: the one that told of the mark and the one that left it (2026-12-31). */
    @Test void theOneWhoLeftTheMarkWasOfUseByThePartThatLeavesIt() {
        var marking = AbilityChoiceFixture.sense(CATALOG, Sense.parse("on_block_inspect tell target.kind + target.remember"));
        leaver.setAbilities(marking);
        String id = marking.entries().getFirst().id();
        ecosystem.marks().leave(WORLD, ORE, new Marks.Maker(leaver.getArtifactStorageKey(), GenomeRevision.capture(leaver), id));
        var told = read(reader);
        ecosystem.observe(new AbilityOutcomeObservation(told.context(), told.result().withParts(new Parts(List.of(), Map.of(Thing.MARKED + ORE.id(), List.of(5), "other", List.of(6)))),
                told.definition(), 0), (String) null);
        ecosystem.advanceTick();
        assertEquals(2, ecosystem.acted(FINDER, ORE, false, HERE).size());
        assertEquals(new Proven(Map.of(id, Set.of(1))), ecosystem.pool().proven(leaver.getArtifactStorageKey(), GenomeRevision.capture(leaver), 24_000));
        assertEquals(new Proven(Map.of(ability().id(), Set.of(5))), ecosystem.pool().proven(reader.getArtifactStorageKey(), GenomeRevision.capture(reader), 24_000));
    }

    /** An item that finds its own mark again earns once, and by both parts when one ability left it and read it. */
    @Test void anAbilityThatReadsItsOwnMarkWasOfUseByLeavingItAsWell() {
        leave(ORE);
        var told = read(leaver);
        ecosystem.observe(new AbilityOutcomeObservation(told.context(), told.result().withParts(new Parts(List.of(), Map.of(Thing.MARKED + ORE.id(), List.of(3)))), told.definition(), 0), (String) null);
        ecosystem.advanceTick();
        assertEquals(1, ecosystem.acted(MAKER, ORE, false, HERE).size());
        assertEquals(new Proven(Map.of(ability().id(), Set.of(0, 3))), ecosystem.pool().proven(leaver.getArtifactStorageKey(), GenomeRevision.capture(leaver), 24_000));
    }

    /** An ability that reads a mark and leaves its own on the same block has done the second by the time the first is noted. */
    @Test void aMarkThatTookThePlaceOfTheOneItsAbilityReadThanksNobodyForIt() {
        leave(ORE);
        ecosystem.advanceTick();
        ecosystem.marks().leave(WORLD, ORE, maker(reader));
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        assertEquals(List.of(reader, leaver), ecosystem.acted(FINDER, ORE, false, HERE).stream().map(outcome -> outcome.context().artifact()).toList(), "the mark it read was the other's");
        // Marked again and a tick later, the mark that is there is the one that is read.
        ecosystem.marks().leave(WORLD, ORE, maker(leaver)); ecosystem.marks().leave(WORLD, ORE, maker(reader));
        ecosystem.advanceTick();
        ecosystem.observe(read(leaver), (String) null);
        ecosystem.advanceTick();
        assertEquals(List.of(leaver, reader), ecosystem.acted(MAKER, ORE, false, HERE).stream().map(outcome -> outcome.context().artifact()).toList());
    }

    /** In one tick a helmet reads a mark and leaves its own, and the boots find that one: each is credited to whoever it read. */
    @Test void whoReadsAMarkThatIsNewInThisTickThanksWhoeverLeftThatOne() {
        leave(ORE);
        ecosystem.advanceTick();
        var third = item(new UUID(0, 9));
        ecosystem.marks().leave(WORLD, ORE, maker(third));
        ecosystem.observe(read(reader), (String) null);
        ecosystem.advanceTick();
        assertEquals(List.of(reader, third), ecosystem.acted(FINDER, ORE, false, HERE).stream().map(outcome -> outcome.context().artifact()).toList());
    }

    /** The abilities of one item are all done before the first of them is noted. */
    @Test void whatTwoAbilitiesOfAnItemLeaveInARowIsToldApart() {
        leave(ORE);
        ecosystem.advanceTick();
        Marks.Maker old = ecosystem.marks().on(ORE.id()).maker(), first = maker(reader), second = new Marks.Maker(first.item(), first.genome(), "perception.sense#00000002");
        ecosystem.marks().leave(WORLD, ORE, first); ecosystem.marks().leave(WORLD, ORE, second);
        assertEquals(old, ecosystem.marks().read(ORE.id(), first.item(), first.ability()), "the first read what was there before");
        assertEquals(first, ecosystem.marks().read(ORE.id(), second.item(), second.ability()), "the second read the first's");
        assertEquals(second, ecosystem.marks().read(ORE.id(), old.item(), old.ability()), "whoever left none in this tick reads the one that is there");
        ecosystem.advanceTick();
        assertEquals(second, ecosystem.marks().read(ORE.id(), second.item(), second.ability()), "a tick later its own");
    }

    @Test void nobodyIsThankedWithoutBeingAsked() {
        leave(ORE);
        ecosystem.advanceTick();
        assertEquals(List.of(), ecosystem.acted(FINDER, ORE, false, HERE), "found without the mark");
        leave(ORE);
        ecosystem.observe(read(leaver), (String) null);
        ecosystem.advanceTick();
        assertEquals(1, ecosystem.acted(MAKER, ORE, false, HERE).size(), "an item that reads its own mark counts once");
        ecosystem.observe(read(reader), ORE.id());
        ecosystem.advanceTick();
        assertEquals(List.of(), ecosystem.acted(FINDER, ORE, true, HERE), "clicking again what was clicked to ask");
    }

    private void leave(Thing thing) { ecosystem.marks().leave(WORLD, thing, maker(leaver)); }
    private Thing nearest(String kind, int range) { return ecosystem.marks().nearest(WORLD, at(0), wanted(kind, range), any -> true); }
    private static Sense.Nearest wanted(String kind, int range) { return new Sense.Nearest(new Sense.Kind(kind, new TreeMap<>()), range); }
    private static Thing at(double x) { return new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), x + .5, 64, .5); }
    private static Thing block(String kind, int x) { return new Thing("block:" + WORLD + ":" + x + ":64:0", kind, new TreeMap<>(Map.of("lit", "true")), x + .5, 64, .5); }
    private Marks.Maker maker(Artifact item) { return new Marks.Maker(item.getArtifactStorageKey(), GenomeRevision.capture(item), ability().id()); }
    private static final AbilityRegistry CATALOG = new AbilityRegistry();
    private static final StoredAbilities ABILITIES = AbilityChoiceFixture.sense(CATALOG, Sense.parse("on_block_inspect tell target.remember"));
    private static AbilityDefinition ability() { return ABILITIES.ability(ABILITIES.entries().getFirst().id(), CATALOG); }
    private static AbilityEventContext context(Artifact item) {
        return new AbilityEventContext(ability().trigger(), item, item.getItemReputation(), 1, "test", AbilityRuntimeContext.passive(AbilitySource.OTHER), null, true).withPosition(HERE);
    }
    private static AbilityOutcomeObservation read(Artifact item) { return read(item, ORE); }
    private static AbilityOutcomeObservation read(Artifact item, Thing thing) {
        var result = AbilityExecutionResult.observed(ability(), context(item), AbilityOutcomeType.INFORMATION, 1, null, "told")
                .withPerformance(new AbilityPerformanceMeasurement(1, 40)).withSubjects(List.of(Thing.MARKED + thing.id()));
        return new AbilityOutcomeObservation(context(item), result, ability(), 0);
    }
    private Artifact item(UUID holder) {
        var item = new Artifact(holder, EquipmentArchetype.IRON_PICKAXE);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(7);
        item.setAbilities(ABILITIES);
        artifacts.registerItem(item);
        return item;
    }
}
