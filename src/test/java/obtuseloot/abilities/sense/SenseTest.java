package obtuseloot.abilities.sense;

import obtuseloot.abilities.AbilityTrigger;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SenseTest {
    private static final List<Thing> LIVED = List.of(Thing.parse("holder[biome=plains,food=12,time=day]"), Thing.parse("wheat[age=7]"),
            Thing.parse("cow[baby=false]"), Thing.parse("lever[powered=true]"), Thing.parse("stone[]"));

    @Test void tellsWhereTheNearestRipeWheatIsOnlyWhileItsConditionHolds() {
        var sense = Sense.parse("on_world_scan when holder.food below 15 tell holder/near:wheat[age=7]:8.where + holder/near:wheat[age=7]:8.age");
        var world = new Field(Map.of("food", "12"));
        world.put(2, 0, "wheat[age=3]"); world.put(0, -5, "wheat[age=7]"); world.put(7, 7, "wheat[age=7]");
        var report = sense.sense(world);
        assertEquals("wheat 5 blocks north, age 7", report.text());
        assertEquals(List.of("0,-5"), report.about().stream().map(Thing::id).toList());
        assertNull(sense.sense(new Field(Map.of("food", "20"))), "not hungry");
        assertNull(sense.sense(new Field(Map.of("food", "12"))), "no wheat to tell of");
    }

    @Test void playersReadPlainWords() {
        var sense = Sense.parse("on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where");
        assertEquals("Wheat Sense", sense.name());
        assertEquals("As you travel: the nearest wheat with age 7 within 8 blocks of you (where it is). Only if you: time day.", sense.describe());
        var marks = Sense.parse("on_world_scan tell holder/near:mark_of_wheat[]:8.where + holder/near:wheat[]:4.remember");
        assertEquals("Wheat Mark Sense", marks.name());
        assertEquals("As you travel: the nearest mark of wheat within 48 blocks of you (where it is); the nearest wheat within 4 blocks of you (marks it for other artifacts).", marks.describe());
        assertEquals("As you travel: you (remembers the place).", Sense.parse("on_world_scan tell holder.remember").describe());
        var field = new Field(Map.of());
        field.put(3, 0, "wheat[age=3]"); field.put(0, 40, "mark_of_wheat[]");
        assertEquals("mark of wheat 40 blocks south | wheat marked", marks.sense(field).text());
        assertEquals("Lever Sense", Sense.parse("on_block_inspect tell target/near:lever[powered=true]:4.where").name());
    }

    /** "Wheat, age 7" helps nobody who can't see it. */
    @Test void whateverASenseFindsIsToldWithTheWayToIt() {
        var field = new Field(Map.of("food", "12"));
        field.put(0, -5, "wheat[age=7]");
        var sense = Sense.parse("on_world_scan tell holder/near:wheat[]:8.age + holder.food");
        assertEquals("wheat 5 blocks north, age 7 | food 12", sense.sense(field).text());
        assertEquals("As you travel: the nearest wheat within 8 blocks of you (where it is, age); you (food).", sense.describe());
        assertEquals("wheat 5 blocks north", Sense.parse("on_world_scan tell holder/near:wheat[]:8.kind + holder/near:wheat[]:8.where").sense(field).text());
    }

    /** Otherwise every new part would slow down those that already work. */
    @Test void onlyWhatIsToldCostsRecovery() {
        var field = new Field(Map.of());
        field.put(0, -5, "wheat[age=7]");
        var both = Sense.parse("on_world_scan tell holder/near:wheat[]:8.where + holder/near:stone[]:8.where");
        var one = Sense.parse("on_world_scan tell holder/near:wheat[]:8.where");
        assertEquals(one.sense(field).parts(), both.sense(field).parts());
        assertEquals(one.size(), one.sense(field).parts());
        field.put(3, 0, "stone[]");
        assertEquals(both.size(), both.sense(field).parts());
    }

    /** Nobody can act on how they themselves are doing, or needs to be told what is right beside them. */
    @Test void aNewSenseLooksForSomethingOutsideItsHolder() {
        var mutation = new SenseMutation(new Random(3), 0.1, LIVED, SenseMutation.INPUTS);
        for (int i = 0; i < 2000; i++) {
            var reading = mutation.begin().tell().getFirst();
            if (reading.of().origin() == Sense.Origin.HOLDER && !reading.property().equals(Sense.REMEMBER))
                assertInstanceOf(Sense.Nearest.class, reading.of().steps().getFirst(), reading.toString());
        }
    }

    @Test void anOrderBetweenWordsNeverHolds() {
        var world = new Field(Map.of("weather", "rain"));
        assertNull(Sense.parse("on_world_scan when holder.weather above clear tell holder.weather").sense(world));
        assertNull(Sense.parse("on_world_scan when holder.weather below clear tell holder.weather").sense(world));
    }

    @Test void damagedTextIsRefused() {
        for (String text : List.of("", "on_world_scan", "on_world_scan tell ", "on_hit when tell holder.time", "no_such tell holder.time",
                "on_world_scan tell holder/near:wheat[age=7]:11.where", "on_world_scan tell holder/near:wheat[]:0.where",
                "on_world_scan tell sky.light", "on_world_scan when holder.time during day tell holder.time", "on_world_scan tell holder/sideways.kind"))
            assertThrows(RuntimeException.class, () -> Sense.parse(text), text);
    }

    /** Thousands of generations without selection: every program stays readable, and none grows without end. */
    @Test void everyDescendantCanBeSavedAndReadBackAndStaysSmallWithoutSelection() {
        long parts = 0, senses = 0;
        var inputs = EnumSet.noneOf(AbilityTrigger.class);
        for (long line = 0; line < 60; line++) {
            var random = new Random(line);
            var mutation = new SenseMutation(random, 0.16, LIVED, SenseMutation.INPUTS);
            var sense = mutation.begin();
            for (int birth = 0; birth < 500; birth++) {
                sense = mutation.mutate(sense);
                assertEquals(sense, Sense.parse(sense.encode()));
                assertFalse(sense.name().isBlank()); assertTrue(sense.describe().endsWith("."));
                assertFalse(sense.input() == AbilityTrigger.ON_WORLD_SCAN && sense.encode().contains("target"), sense.encode());
                parts += sense.size(); senses++;
                inputs.add(sense.input());
            }
        }
        assertTrue(parts / (double) senses < 25, "mean parts " + parts / (double) senses);
        assertEquals(EnumSet.copyOf(SenseMutation.INPUTS), inputs);
    }

    @Test void wordsComeOnlyFromWhatWasLivedThrough() {
        var random = new Random(5);
        var none = new SenseMutation(random, 0.5, List.of(), SenseMutation.INPUTS);
        var sense = none.begin();
        for (int birth = 0; birth < 300; birth++) { sense = none.mutate(sense); assertFalse(sense.encode().contains("near:"), sense.encode()); }
        var some = new SenseMutation(random, 0.5, LIVED, SenseMutation.INPUTS);
        var kinds = new TreeSet<String>();
        for (int birth = 0; birth < 2000; birth++) {
            sense = some.mutate(sense);
            for (var match : java.util.regex.Pattern.compile("near:([a-z_]+)").matcher(sense.encode()).results().toList()) kinds.add(match.group(1));
        }
        assertEquals(Set.of("wheat", "cow", "lever", "stone", "mark_of_wheat", "mark_of_cow", "mark_of_lever", "mark_of_stone"), kinds,
                "the things themselves, or marks on such things");
    }

    // ------------------------------------------------------------------ what a sense does with a borrowed ability

    private static final List<Sense.Skill> SKILLS = List.of(new Sense.Skill("kindle", Sense.Reach.FOUND), new Sense.Skill("night_eyes", Sense.Reach.HOLDER),
            new Sense.Skill("soothing_hand", Sense.Reach.CLICKED));

    @Test void aSenseDoesWhatABaseAbilityDoesToWhatItFindsAndSaysSo() {
        var sense = Sense.parse("on_block_inspect tell holder/near:campfire[lit=false]:6.do-kindle");
        assertEquals(sense, Sense.parse(sense.encode()));
        assertEquals("Campfire Kindle Reflex", sense.name());
        assertEquals("Hold it and right-click a block: the nearest campfire with not lit within 6 blocks of you (where it is, uses Kindle on it if it can).", sense.describe());
        assertEquals("Hold it and right-click a block: the nearest campfire with not lit within 6 blocks of you (where it is, uses Hearth Call on it if it can).", sense.describe(act -> "Hearth Call"));
        var field = new Field(Map.of());
        field.put(0, 4, "campfire[lit=false]");
        field.does("kindle", "campfire", 60);
        var report = sense.sense(field);
        assertEquals("campfire 4 blocks south, lit the campfire", report.text());
        assertEquals(List.of("0,4"), report.about().stream().map(Thing::id).toList(), "so that using the campfire afterwards counts for the item");
        assertEquals(sense.size(), report.parts());
        assertEquals(60, report.extraTicks(), "and what the base ability costs, in ticks whatever a part is set to cost");
        assertEquals(List.of(), field.done, "looking is not doing");
        report.acts().forEach(act -> act.commit().run());
        assertEquals(List.of("kindle 0,4"), field.done);
    }

    @Test void whereThereIsNothingToDoItSaysNothingAndCostsNothing() {
        var field = new Field(Map.of("light", "2"));
        field.put(0, 4, "campfire[lit=false]"); field.put(3, 0, "wheat[age=7]");
        var sense = Sense.parse("on_block_inspect tell holder/near:wheat[]:6.where + holder/near:campfire[]:6.do-kindle + holder.do-night_eyes");
        var report = sense.sense(field);
        assertEquals("wheat 3 blocks east", report.text());
        assertEquals(Sense.parse("on_world_scan tell holder/near:wheat[]:6.where").size(), report.parts());
        assertEquals(0, report.extraTicks());
        assertNull(Sense.parse("on_world_scan tell holder.do-night_eyes").sense(field));
        field.does("night_eyes", Thing.HOLDER, 200);
        assertEquals("wheat 3 blocks east | your eyes open", sense.sense(field).text());
        // One firing does one thing: each act was weighed against the world as it is, and two could spend the same health twice.
        field.does("kindle", "campfire", 60);
        var one = sense.sense(field);
        assertEquals("wheat 3 blocks east | campfire 4 blocks south, lit the campfire", one.text());
        assertEquals(List.of("kindle"), one.acts().stream().map(Sense.Act::name).toList());
        assertEquals(60, one.extraTicks());
        assertEquals("Night Eyes Reflex", Sense.parse("on_world_scan when holder.light below 5 tell holder.do-night_eyes").name());
        assertEquals("As you travel: you (uses Night Eyes if it can). Only if you: light below 5.", Sense.parse("on_world_scan when holder.light below 5 tell holder.do-night_eyes").describe());
    }

    /** What is done to the holder is done to the holder, what is done to a thing needs a thing, and nothing comes from nowhere. */
    @Test void aLineOnlyLearnsToDoWhatItsParentsAbilitiesDo() {
        var random = new Random(11);
        var without = new SenseMutation(random, 0.3, LIVED, SenseMutation.INPUTS);
        var sense = without.begin();
        for (int birth = 0; birth < 500; birth++) { sense = without.mutate(sense); assertFalse(sense.encode().contains(Sense.DO), sense.encode()); }
        var with = new SenseMutation(random, 0.3, LIVED, SenseMutation.INPUTS, SKILLS);
        var seen = new TreeSet<String>();
        for (int birth = 0; birth < 3000; birth++) {
            sense = with.mutate(sense);
            assertEquals(sense, Sense.parse(sense.encode()));
            assertFalse(sense.name().isBlank()); assertTrue(sense.describe().endsWith("."));
            for (var condition : sense.when()) assertNull(condition.of().act(), "a condition asks, it never does: " + sense.encode());
            for (var reading : sense.tell()) if (reading.act() != null) {
                seen.add(reading.act());
                // By itself an item does something only to its holder. A creature must be the one clicked; a block may be one found.
                boolean bare = reading.of().steps().isEmpty(), holder = bare && reading.of().origin() == Sense.Origin.HOLDER;
                switch (reading.act()) {
                    case "night_eyes" -> assertTrue(holder, sense.encode());
                    case "soothing_hand" -> assertTrue(bare && reading.of().origin() == Sense.Origin.TARGET && sense.input() == AbilityTrigger.ON_ENTITY_INSPECT, sense.encode());
                    // What is done to a block is never asked of the clicked creature, of a mark or of the remembered place.
                    default -> assertTrue(!holder && Sense.click(sense.input()) && !(bare && sense.input() == AbilityTrigger.ON_ENTITY_INSPECT)
                            && reading.of().origin() != Sense.Origin.MARK && reading.of().steps().stream().noneMatch(step ->
                                    step instanceof Sense.Nearest near && near.kind().name().startsWith(Thing.MARK_OF)), sense.encode());
                }
            }
        }
        assertEquals(Set.of("kindle", "night_eyes", "soothing_hand"), seen);
        // An act whose ability the catalog has lost is dropped at the next birth, and until then nothing promises it.
        var orphan = Sense.parse("on_block_inspect tell target.do-kindle");
        assertEquals("Hold it and right-click a block: that block (an ability this server no longer has).", orphan.describe(act -> null));
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, SenseMutation.INPUTS).mutate(orphan).encode().contains(Sense.DO));
        assertTrue(new SenseMutation(new Random(3), 0, LIVED, SenseMutation.INPUTS, SKILLS).mutate(orphan).encode().contains(Sense.DO));
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, SenseMutation.INPUTS, SKILLS).mutate(Sense.parse("on_entity_inspect tell target.do-kindle")).encode().contains(Sense.DO));
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, SenseMutation.INPUTS, SKILLS).mutate(Sense.parse("on_block_inspect tell target.do-soothing_hand")).encode().contains(Sense.DO));
    }

    /** A flat field at height 64, seen from its middle. */
    private static final class Field implements Surroundings {
        final List<String> done = new ArrayList<>();
        private final Map<String, Integer> skills = new HashMap<>();
        /** From now on that ability has something to do to things of that kind, at that cost. */
        void does(String ability, String kind, int ticks) { skills.put(ability + " " + kind, ticks); }
        @Override public Sense.Act act(String name, Thing at) {
            Integer ticks = skills.get(name + " " + at.kind());
            return ticks == null ? null : new Sense.Act(name, at, at.kind().equals(Thing.HOLDER) ? "your eyes open" : "lit the " + at.kind(), ticks, () -> done.add(name + " " + at.id()));
        }
        private final Map<String, Thing> things = new LinkedHashMap<>();
        private final Thing holder;
        Field(Map<String, String> holder) { this.holder = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(holder), 0, 64, 0); }
        void put(double x, double z, String words) {
            var thing = Thing.parse(words);
            String id = (int) x + "," + (int) z;
            things.put(id, new Thing(id, thing.kind(), thing.state(), x, 64, z));
        }
        @Override public Thing holder() { return holder; }
        @Override public Thing target() { return null; }
        @Override public Thing mark() { return null; }
        @Override public Thing at(double x, double y, double z) { return things.get((int) x + "," + (int) z); }
        @Override public Thing nearest(Thing from, Sense.Nearest near) {
            var kind = near.kind(); int range = near.reach();
            return things.values().stream().filter(kind::fits).filter(thing -> Math.abs(thing.x() - from.x()) <= range && Math.abs(thing.z() - from.z()) <= range)
                    .min(Comparator.comparingDouble(thing -> Math.hypot(thing.x() - from.x(), thing.z() - from.z()))).orElse(null);
        }
    }
}
