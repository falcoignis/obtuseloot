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

    /** A line above the hotbar that is longer than the screen is wide runs off both edges, and nobody reads six things at a glance. */
    @Test void aboveTheHotbarAFiringTellsOneLineAndWhatStandsFirstInTheSenseComesFirst() {
        var field = new Field(Map.of("food", "12"));
        field.put(0, -5, "wheat[age=7]"); field.put(3, 0, "cow[]"); field.put(0, 6, "poppy[]"); field.put(-2, 0, "light_blue_glazed_terracotta[]");
        field.put(0, 2, "mark_of_light_blue_glazed_terracotta[]");
        String terracotta = "holder/near:light_blue_glazed_terracotta[]:8.where", readings = "holder/near:cow[]:8.where + holder/near:wheat[]:8.where + " + terracotta + " + holder.food";
        var sense = Sense.parse("on_world_scan tell " + readings);
        var report = sense.sense(field);
        assertEquals("cow 3 blocks east | wheat 5 blocks north", report.text(), "the terracotta found no room, and after that nothing more is told, however short");
        assertEquals(List.of("cow", "wheat"), report.about().stream().map(Thing::kind).toList(), "what is not told earns nothing");
        assertEquals(Sense.parse("on_world_scan tell holder/near:cow[]:8.where + holder/near:wheat[]:8.where").size(), report.parts(), "and costs nothing");
        var other = Sense.parse("on_world_scan tell holder/near:poppy[]:8.where + " + terracotta + " + holder/near:cow[]:8.where");
        assertEquals("poppy 6 blocks south | light blue glazed terracotta 2 blocks west", other.sense(field).text(), "the same world, another order");
        var first = Sense.parse("on_world_scan tell holder/near:mark_of_light_blue_glazed_terracotta[]:8.where + holder/near:cow[]:8.where");
        assertEquals("mark of light blue glazed terracotta 2 blocks south", first.sense(field).text(), "the first thing is told however long its name makes the line");
        assertTrue(first.name().length() + 2 + first.sense(field).text().length() > Sense.LINE);
        // Chat wraps, so what a click asked for is told in full.
        assertEquals("cow 3 blocks east | wheat 5 blocks north | light blue glazed terracotta 2 blocks west | food 12", Sense.parse("on_block_inspect tell " + readings).sense(field).text());
    }

    /** To the character: the name, a colon and a space, " | " between things, a space after the thing and ", " between what is said of it. */
    @Test void theLineIsCountedAsItIsWritten() {
        for (int spare = 0; spare <= 1; spare++) {
            // "Cow Sense: cow 3 blocks east | wheat 5 blocks north | biome ..." is 60 characters before the biome's name.
            var field = new Field(Map.of("biome", "b".repeat(Sense.LINE - 60 - spare + 1)));
            field.put(0, -5, "wheat[age=7]"); field.put(3, 0, "cow[]");
            var sense = Sense.parse("on_world_scan tell holder/near:cow[]:8.where + holder/near:wheat[]:8.where + holder.biome");
            String line = sense.name() + ": " + sense.sense(field).text();
            if (spare == 1) assertEquals(Sense.LINE, line.length(), line); else assertEquals("Cow Sense: cow 3 blocks east | wheat 5 blocks north", line, "one character too many");
            // "Wheat Sense: wheat 5 blocks north | biome ..., age 7" is 49 characters without the biome's name.
            var more = new Field(Map.of("biome", "b".repeat(Sense.LINE - 49 - spare + 1)));
            more.put(0, -5, "wheat[age=7]");
            var again = Sense.parse("on_world_scan tell holder/near:wheat[]:8.where + holder.biome + holder/near:wheat[]:8.age");
            line = again.name() + ": " + again.sense(more).text();
            if (spare == 1) { assertEquals(Sense.LINE, line.length(), line); assertTrue(line.contains("north, age 7 | biome"), line); }
            else { assertFalse(line.contains("age"), "one character too many for a second word about a thing already told"); assertEquals(Sense.parse("on_world_scan tell holder/near:wheat[]:8.where + holder.biome").size(), again.sense(more).parts()); }
        }
    }

    /** A player sees one line at a time, so what another worn item told in the same moment leaves that much less room. */
    @Test void whatWornItemsTellAtTheSameMomentSharesTheLine() {
        var field = new Field(Map.of());
        field.put(0, -5, "wheat[age=7]"); field.put(3, 0, "cow[]"); field.put(-2, 0, "poppy[]"); field.put(0, 4, "campfire[lit=false]");
        var sense = Sense.parse("on_world_scan tell holder/near:cow[]:8.where + holder/near:wheat[]:8.where + holder/near:poppy[]:8.remember");
        var alone = sense.sense(field);
        assertEquals("cow 3 blocks east | wheat 5 blocks north | poppy marked", alone.text());
        // "Cow Sense: cow 3 blocks east" is 28 characters, and " · " stands before it.
        field.taken = Sense.LINE - 28 - Sense.BETWEEN.length();
        var beside = sense.sense(field);
        assertEquals("cow 3 blocks east", beside.text(), "exactly as much room as the first thing needs");
        assertEquals(List.of("3,0"), beside.about().stream().map(Thing::id).toList());
        assertEquals("-2,0", beside.remember().id(), "what a sense does, it does without a word");
        assertTrue(beside.parts() < alone.parts(), "and what was not told costs nothing");
        field.taken++;
        var none = sense.sense(field);
        assertEquals("", none.text(), "one character too many: beside another line even the first thing must fit");
        assertTrue(none.about().isEmpty()); assertEquals("-2,0", none.remember().id());
        assertNull(Sense.parse("on_world_scan tell holder/near:cow[]:8.where + holder/near:wheat[]:8.where").sense(field), "with nothing to tell and nothing to do it stays silent, which costs nothing");
        var asked = Sense.parse("on_block_inspect tell holder/near:cow[]:8.where + holder/near:wheat[]:8.where");
        assertEquals("cow 3 blocks east | wheat 5 blocks north", asked.sense(field).text(), "what a click asked for goes to the chat, which has room");
    }

    /** Another plugin was asked whether the campfire may be lit, and said yes: then it is lit, whether or not the line has room to say so. */
    @Test void whatASenseDoesItDoesEvenWhenTheLineIsFull() {
        var field = new Field(Map.of());
        field.put(0, 4, "campfire[lit=false]"); field.put(3, 0, "wheat[age=7]"); field.put(-2, 0, "poppy[]");
        field.does("kindle", "campfire", 60);
        var sense = Sense.parse("on_world_scan tell holder/near:wheat[]:6.where + holder/near:campfire[]:6.do-kindle + holder/near:poppy[]:6.remember");
        var report = sense.sense(field);
        assertEquals("wheat 3 blocks east", report.text(), "\"campfire 4 blocks south, lit the campfire\" found no room beside it under the name " + sense.name());
        assertEquals(List.of("kindle"), report.acts().stream().map(Sense.Act::name).toList());
        assertEquals(60, report.extraTicks());
        assertEquals("poppy", report.remember().kind(), "and the place is remembered");
        assertEquals(sense.size(), report.parts(), "what is done costs what it costs");
        assertEquals(List.of("wheat", "campfire"), report.about().stream().map(Thing::kind).toList());
    }

    @Test void aHolderIsNotToldWhatTheyAre() {
        var field = new Field(Map.of("food", "12"));
        field.put(0, -5, "wheat[age=7]");
        assertNull(Sense.parse("on_world_scan tell holder.kind").sense(field), "nothing to say is nothing said, and costs nothing");
        var sense = Sense.parse("on_world_scan tell holder.kind + holder/near:wheat[]:8.where");
        assertEquals("wheat 5 blocks north", sense.sense(field).text());
        assertEquals(Sense.parse("on_world_scan tell holder/near:wheat[]:8.where").size(), sense.sense(field).parts());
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
        var mutation = new SenseMutation(new Random(3), 0.1, LIVED, FIVE);
        for (int i = 0; i < 2000; i++) {
            var reading = mutation.begin().tell().getFirst();
            if (reading.of().origin() == Sense.Origin.HOLDER && !reading.property().equals(Sense.REMEMBER))
                assertInstanceOf(Sense.Nearest.class, reading.of().steps().getFirst(), reading.toString());
        }
    }

    /** A tooltip has room for a few lines, and a sense that has grown looks for a dozen things. */
    @Test void aLongSenseIsToldInShortOnItsItem() {
        var few = Sense.parse("on_world_scan tell holder/near:wheat[age=7]:8.where + holder/near:wheat[age=7]:8.age + holder/near:cow[]:5.where + holder.time");
        assertEquals(few.describe(), few.brief(act -> act, "MORE"), "three places are told in full");
        var many = Sense.parse("on_block_inspect when holder.time is day & holder.food below 15 tell holder/near:wheat[age=7]:8.where + holder/near:cow[]:5.where"
                + " + holder/near:wheat[]:3.kind + holder/near:mark_of_stone[]:9.where + target.light + holder/near:lever[powered=true]:4.where"
                + " + holder/near:cow[]:9/near:campfire[lit=false]:6.do-kindle + target/up.kind");
        assertEquals("Hold it and right-click a block: looks for wheat, cow, mark of stone and 4 more, and can use Kindle, under 2 conditions. MORE",
                many.brief(act -> "Kindle", "MORE"), "wheat is looked for twice and counts once; lever, campfire and the two places that are not searched are the four");
        assertEquals("Hold it and right-click a block: looks for wheat, cow, mark of stone and 4 more, under 2 conditions. MORE", many.brief(act -> null, "MORE"),
                "an ability the server no longer has is not promised");
        assertTrue(many.describe().length() > 3 * many.brief(act -> "Kindle", "MORE").length());
        var plain = Sense.parse("on_world_scan tell holder/near:wheat[]:8.where + holder/near:cow[]:5.where + holder/near:stone[]:3.where + holder/near:wheat[]:2.where");
        assertEquals("As you travel: looks for wheat, cow, stone. MORE", plain.brief(act -> act, "MORE"));
        var searching = Sense.parse("on_block_inspect tell target.kind + target/up.kind + target/down.light + holder.food");
        assertEquals("Hold it and right-click a block: tells of 4 places. MORE", searching.brief(act -> act, "MORE"), "a sense that searches for nothing has no kinds to name");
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

    /**
     * Thousands of generations without selection: every program stays readable. A sense of two or more readings is as likely
     * to grow as to shrink. One of a single reading can only grow, so with nothing selecting, length drifts upward, slowly,
     * and less the fewer kinds of thing a line has lived through.
     */
    @Test void everyDescendantCanBeSavedAndReadBackAndLengthOnlyDriftsWithoutSelection() {
        long grew = 0, shrank = 0, lengths = 0;
        var inputs = EnumSet.noneOf(AbilityTrigger.class);
        for (long line = 0; line < 60; line++) {
            var random = new Random(line);
            var mutation = new SenseMutation(random, 0, LIVED, FIVE);
            var sense = mutation.begin();
            for (int birth = 0; birth < 500; birth++) {
                int before = sense.tell().size();
                sense = mutation.change(sense, 1);
                assertEquals(sense, Sense.parse(sense.encode()));
                assertFalse(sense.name().isBlank()); assertTrue(sense.describe().endsWith("."));
                // What brings a charge back may be about a thing; what the sense itself looks at while travelling is not.
                assertFalse(sense.input() == AbilityTrigger.ON_WORLD_SCAN && sense.with(Sense.Pace.SHARED).encode().contains("target"), sense.encode());
                // More than one can go at once only when a change leaves two readings the same, which then count as one.
                assertTrue(sense.tell().size() - before <= 1, "one change brings one reading at most");
                // With a single reading there is nothing to lose, so only longer senses are counted.
                if (before > 1 && sense.tell().size() > before) grew++;
                if (before > 1 && sense.tell().size() < before) shrank++;
                inputs.add(sense.input());
            }
            lengths += sense.tell().size();
        }
        assertEquals(1, grew / (double) shrank, .1, grew + " grew, " + shrank + " shrank");
        // A walk that cannot go below one would stand at about fourteen readings after 500 births. Here it stands lower,
        // because these lines have lived through little, and a new reading that repeats an old one is no new reading.
        double mean = lengths / 60.0;
        assertTrue(mean > 4 && mean < 14, mean + " readings after 500 births, on average");
        assertEquals(EnumSet.copyOf(FIVE), inputs);
    }

    /** Small changes inside a reading mostly break it, so they are the rarer kind of change. */
    @Test void aChangeIsMostlyAWholeReadingThatComesGoesOrIsReplaced() {
        var parent = Sense.parse("on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where + holder/near:cow[]:5.where"
                + " + holder/near:lever[powered=true]:9.kind + holder/near:stone[]:4.light + holder/near:mark_of_wheat[]:7.where + holder/near:cow[baby=false]:3.kind");
        var mutation = new SenseMutation(new Random(7), 0, LIVED, FIVE);
        int came = 0, went = 0, replaced = 0, other = 0, births = 20000;
        int[] place = new int[7];
        for (int birth = 0; birth < births; birth++) {
            var child = mutation.change(parent, 1);
            int kept = (int) parent.tell().stream().filter(child.tell()::contains).count(), size = child.tell().size();
            assertTrue(kept >= 5, "one change touches one reading: " + child.encode());
            if (kept == 6 && size == 7) for (int at = 0; at < 7; at++) if (!parent.tell().contains(child.tell().get(at))) place[at]++;
            if (kept == 6 && size == 7) came++;
            else if (kept == 5 && size == 5) went++;
            else if (kept == 5 && size == 6) replaced++;
            else other++;
        }
        // One in four each for coming, going and being replaced. A detail of one reading, one change in twenty-four, also looks like a replacement.
        assertEquals(.25, came / (double) births, .02);
        // Its place decides whether it is told before the others, so it comes at any place, the first as likely as the last.
        for (int at = 0; at < 7; at++) assertEquals(1 / 7.0, place[at] / (double) came, .03, "a new reading at place " + at);
        assertEquals(.25, went / (double) births, .02);
        assertEquals(.29, replaced / (double) births, .02, came + " came, " + went + " went, " + replaced + " replaced, " + other + " other");
        // The rest: what sets it off, a condition, or how it comes back.
        assertEquals(.22, other / (double) births, .02);
        assertEquals(parent, mutation.change(parent, 0), "no change, no difference");
        assertEquals(parent, mutation.mutate(parent), "and with no chance of a change there is none");
        for (int birth = 0; birth < 200; birth++) assertTrue(parent.tell().stream().filter(mutation.change(parent, 2).tell()::contains).count() >= 4);
        // At a birth the number of changes is drawn as if each of the sense's chances changed by itself: often none.
        double mean = .5;
        var born = new SenseMutation(new Random(9), mean / SenseMutation.chances(parent), LIVED, FIVE);
        int same = 0;
        for (int birth = 0; birth < births; birth++) if (born.mutate(parent).equals(parent)) same++;
        assertEquals(Math.exp(-mean), same / (double) births, .04, "the share of children that have the sense just as the parent had it");
    }

    /** What a line has found out about how to look serves for the next thing too: the way, the reach and what is asked stay. */
    @Test void aNewReadingIsAsOftenACopyTurnedToSomethingElse() {
        var parent = Sense.parse("on_world_scan tell holder/near:wheat[age=7]:9.where");
        var mutation = new SenseMutation(new Random(5), 0, LIVED, FIVE);
        int came = 0, cameTurned = 0, replaced = 0, replacedTurned = 0;
        for (int birth = 0; birth < 20000; birth++) {
            var child = mutation.change(parent, 1);
            boolean kept = child.tell().containsAll(parent.tell());
            if (child.when().isEmpty() && child.input() == parent.input() && (kept ? child.tell().size() == 2 : child.tell().size() == 1)) {
                var fresh = child.tell().stream().filter(reading -> !parent.tell().contains(reading)).findFirst().orElseThrow();
                // From the holder, one search of nine blocks, and where it is: only what is looked for differs.
                boolean turned = fresh.of().origin() == Sense.Origin.HOLDER && fresh.of().steps().size() == 1 && fresh.of().steps().getFirst() instanceof Sense.Nearest near
                        && near.range() == 9 && fresh.property().equals(Sense.WHERE);
                if (kept) { came++; if (turned) cameTurned++; } else { replaced++; if (turned) replacedTurned++; }
            }
        }
        assertTrue(came > 4000 && replaced > 4000, came + " came, " + replaced + " took the place of the only reading");
        assertEquals(.5, cameTurned / (double) came, .08, "the share of readings that come as copies turned to something else");
        // One change in twenty alters a detail of the reading, which also leaves one reading that differs.
        assertEquals(.5, replacedTurned / (double) replaced, .12, "and of those that take another's place");
    }

    /**
     * Where things lie far apart, credit says too little about reach for evolution to lengthen it; shortening stays open.
     * A change of reach is rare, some one change in 800, hence the many births. That a copy keeps a reach its line has
     * shortened is checked with the copies above.
     */
    @Test void aNewSearchLooksAsFarAsASenseCanAndOffspringChangeThatTwoBlocksAtATime() {
        var mutation = new SenseMutation(new Random(5), 0.5, LIVED, FIVE);
        var founders = new TreeSet<Integer>();
        for (int founder = 0; founder < 300; founder++) founders.addAll(ranges(mutation.begin()));
        assertEquals(Set.of(Sense.MAX_RANGE), founders);
        var parent = Sense.parse("on_world_scan tell holder/near:wheat[age=7]:" + Sense.MAX_RANGE + ".where");
        var seen = new TreeSet<Integer>();
        for (int birth = 0; birth < 40_000; birth++) seen.addAll(ranges(mutation.change(parent, 1)));
        assertEquals(Set.of(Sense.MAX_RANGE - 2, Sense.MAX_RANGE), seen);
        var short6 = Sense.parse("on_world_scan tell holder/near:wheat[age=7]:6.where");
        seen.clear();
        for (int birth = 0; birth < 40_000; birth++) seen.addAll(ranges(mutation.change(short6, 1)));
        assertEquals(Set.of(4, 6, 8, Sense.MAX_RANGE), seen, "two blocks more or less, and anything new starts far again");
    }
    private static Set<Integer> ranges(Sense sense) {
        var ranges = new TreeSet<Integer>();
        var places = new ArrayList<Sense.Place>();
        sense.tell().forEach(reading -> places.add(reading.of()));
        sense.when().forEach(condition -> places.add(condition.of().of()));
        for (var place : places) for (var step : place.steps()) if (step instanceof Sense.Nearest near) ranges.add(near.range());
        return ranges;
    }

    @Test void wordsComeOnlyFromWhatWasLivedThrough() {
        var random = new Random(5);
        var none = new SenseMutation(random, 0.5, List.of(), FIVE);
        var sense = none.begin();
        for (int birth = 0; birth < 300; birth++) { sense = none.mutate(sense); assertFalse(sense.encode().contains("near:"), sense.encode()); }
        var some = new SenseMutation(random, 0.5, LIVED, FIVE);
        var kinds = new TreeSet<String>();
        for (int birth = 0; birth < 2000; birth++) {
            sense = some.mutate(sense);
            for (var match : java.util.regex.Pattern.compile("near:([a-z_]+)").matcher(sense.encode()).results().toList()) kinds.add(match.group(1));
        }
        assertEquals(Set.of("wheat", "cow", "lever", "stone", "mark_of_wheat", "mark_of_cow", "mark_of_lever", "mark_of_stone"), kinds,
                "the things themselves, or marks on such things");
    }

    // ------------------------------------------------------------------ what a sense does with a borrowed ability

    /** The occasions senses had before abilities could answer blows, shots and the rest; what these tests count on depends on how many there are. */
    private static final List<AbilityTrigger> FIVE = List.of(AbilityTrigger.ON_WORLD_SCAN, AbilityTrigger.ON_PLAYER_WITNESS,
            AbilityTrigger.ON_BLOCK_HARVEST, AbilityTrigger.ON_BLOCK_INSPECT, AbilityTrigger.ON_ENTITY_INSPECT);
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
        assertEquals("As you travel: uses Night Eyes if it can. Only if you: light below 5.", Sense.parse("on_world_scan when holder.light below 5 tell holder.do-night_eyes").describe());
    }

    /** What is done to the holder is done to the holder, what is done to a thing needs a thing, and nothing comes from nowhere. */
    @Test void aLineOnlyLearnsToDoWhatItsParentsAbilitiesDo() {
        var random = new Random(11);
        var without = new SenseMutation(random, 0, LIVED, FIVE);
        var sense = without.begin();
        for (int birth = 0; birth < 500; birth++) { sense = without.change(sense, 1); assertFalse(sense.encode().contains(Sense.DO), sense.encode()); }
        var with = new SenseMutation(random, 0, LIVED, FIVE, SKILLS);
        var seen = new TreeSet<String>();
        for (int birth = 0; birth < 6000; birth++) {
            sense = with.change(sense, 1);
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
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, FIVE).mutate(orphan).encode().contains(Sense.DO));
        assertTrue(new SenseMutation(new Random(3), 0, LIVED, FIVE, SKILLS).mutate(orphan).encode().contains(Sense.DO));
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, FIVE, SKILLS).mutate(Sense.parse("on_entity_inspect tell target.do-kindle")).encode().contains(Sense.DO));
        assertFalse(new SenseMutation(new Random(3), 0, LIVED, FIVE, SKILLS).mutate(Sense.parse("on_block_inspect tell target.do-soothing_hand")).encode().contains(Sense.DO));
    }

    // ------------------------------------------------------------------ acts with arguments, charges, and what is kept up

    /** Plain acts as a server offers them: what each may be done to, and what offspring may vary about it. */
    private static final Sense.Skill PUSH = new Sense.Skill("push", Set.of(Sense.Reach.HOLDER, Sense.Reach.TOWARD),
            List.of(Sense.Dial.of("way", List.of("up", "to", "from", "over")), Sense.Dial.count("far", 1, 6)), false, false, false);
    private static final Sense.Skill HOLD = new Sense.Skill("hold", Set.of(Sense.Reach.HOLDER, Sense.Reach.MET, Sense.Reach.OWN),
            List.of(Sense.Dial.count("lasts", 1, 30)), false, false, false);
    private static final Sense.Skill VIEW = new Sense.Skill("view", Set.of(Sense.Reach.TOWARD), List.of(Sense.Dial.count("lasts", 1, 30)), false, false, false);
    private static final Sense.Skill SIZE = new Sense.Skill("size", Set.of(Sense.Reach.HOLDER, Sense.Reach.MET),
            List.of(Sense.Dial.count("tall", 1, 8), Sense.Dial.count("lasts", 1, 120)), false, false, true);
    private static final Sense.Skill SHOW = new Sense.Skill("show", Set.of(Sense.Reach.HOLDER, Sense.Reach.TOWARD),
            List.of(Sense.Dial.of("what", List.of("flame", "soul_fire_flame", "entity.zombie.ambient")), Sense.Dial.of("shape", List.of("burst", "ring"))), false, true, true);
    private static final List<Sense.Skill> PLAIN = List.of(PUSH, HOLD, VIEW, SIZE, SHOW);
    /** What a catalog would say of them. */
    private static final Sense.Acts WORDS = new Sense.Acts() {
        @Override public String says(Sense.Reading act) {
            return switch (act.act()) {
                case "hold" -> "holds it still for " + act.args().getFirst() + " s";
                case "view" -> "moves your view there for " + act.args().getFirst() + " s";
                case "push" -> "throws you " + act.args().getFirst() + " it";
                case "size" -> "makes you " + Integer.parseInt(act.args().getFirst()) / 2.0 + " blocks tall";
                case "show" -> "shows " + act.args().getFirst().replace('_', ' ');
                default -> null;
            };
        }
        @Override public String noun(Sense.Reading act) {
            return switch (act.act()) {
                case "hold" -> "Halt"; case "view" -> "Gaze"; case "push" -> "Vault"; case "show" -> "Glimmer";
                case "size" -> Integer.parseInt(act.args().getFirst()) < 4 ? "Dwindling" : "Towering";
                default -> null;
            };
        }
        @Override public long ticks(Sense.Reading act) { return act.act().equals("push") ? 80 : 0; }
        @Override public boolean show(Sense.Reading act) { return act.act().equals("show"); }
        @Override public long pays(AbilityTrigger deed) { return 100; }
    };

    @Test void anActTakesArgumentsAndIsReadBackAsWritten() {
        var bow = Sense.parse("on_projectile_apex tell target.do-hold-10 + target.do-view-10");
        assertEquals(bow, Sense.parse(bow.encode()));
        assertEquals("hold", bow.tell().getFirst().act());
        assertEquals(List.of("10"), bow.tell().getFirst().args());
        assertEquals("do-hold-10", HOLD.property(List.of("10")));
        assertEquals(10, HOLD.count("lasts", List.of("10")));
        // What is missing or cannot be read is the dial's first value, so an act written before it had dials still works.
        assertEquals(List.of("1"), HOLD.settled(List.of()));
        assertEquals(List.of("1"), HOLD.settled(List.of("99")));
        assertEquals(List.of("up", "1"), PUSH.settled(List.of("sideways")));
        // The game's own names may hold dots.
        var show = Sense.parse("on_strike tell target.do-show-entity.zombie.ambient-ring");
        assertEquals(show, Sense.parse(show.encode()));
        assertEquals(List.of("entity.zombie.ambient", "ring"), show.tell().getFirst().args());
        var old = Sense.parse("on_block_inspect tell target.do-kindle");
        assertEquals("kindle", old.tell().getFirst().act());
        assertEquals(List.of(), old.tell().getFirst().args());
        assertNull(Sense.parse("on_world_scan tell holder.light").tell().getFirst().act());

        assertEquals("Zenith Halt and Gaze", bow.name(WORDS));
        assertEquals("When your shot is at its highest: your shot (holds it still for 10 s, moves your view there for 10 s).", bow.explain(WORDS));
        assertEquals("Mantle of Dwindling", Sense.parse("on_worn tell holder.do-size-2-1").name(WORDS));
        assertEquals("Mantle of Towering", Sense.parse("on_worn tell holder.do-size-6-1").name(WORDS));
        assertEquals("While it is equipped: makes you 1.0 blocks tall.", Sense.parse("on_worn tell holder.do-size-2-1").explain(WORDS));
        assertEquals("Striking Vault", Sense.parse("on_strike tell target.do-push-over-3").name(WORDS));
        assertEquals("When you strike a creature: the creature you struck (throws you over it).", Sense.parse("on_strike tell target.do-push-over-3").explain(WORDS));
        assertEquals("Crouching Zombie Vault", Sense.parse("on_sneak tell holder/near:zombie[]:10.do-push-over-3").name(WORDS));
        // What changes something names an ability before what is only for show, and a show alone names it too.
        assertEquals("Striking Vault", Sense.parse("on_strike tell target.do-show-flame-ring + target.do-push-over-3").name(WORDS));
        assertEquals("Striking Glimmer", Sense.parse("on_strike tell target.do-show-flame-ring").name(WORDS));
        // Without a catalog it still has a name and can be read.
        assertEquals("Hold Reflex", bow.name());
        assertEquals("When your shot is at its highest: your shot (uses Hold on it if it can, uses View on it if it can).", bow.describe());
    }

    /** Whatever a line turns into stays within what an act may be done to, on that occasion, and can be saved. */
    @Test void aLineVariesEveryPartOfWhatItDoesAndStaysWithinWhatMayBeDone() {
        var inputs = EnumSet.noneOf(AbilityTrigger.class);
        var acts = new TreeSet<String>(); var refills = new TreeSet<String>(); var charges = new TreeSet<Integer>(); var ways = new TreeSet<String>();
        var lasts = new TreeSet<Integer>();
        for (long line = 0; line < 40; line++) {
            var mutation = new SenseMutation(new Random(line), 0, LIVED, SenseMutation.INPUTS, PLAIN);
            var sense = mutation.begin();
            for (int birth = 0; birth < 3000; birth++) {
                sense = mutation.change(sense, 1);
                assertEquals(sense, Sense.parse(sense.encode()), sense.encode());
                assertFalse(sense.name(WORDS).isBlank());
                assertTrue(sense.explain(WORDS).endsWith("."), sense.explain(WORDS));
                inputs.add(sense.input());
                charges.add(sense.pace().charges());
                if (sense.pace().by() instanceof Sense.Wait wait) refills.add(wait.away() ? "clock" : "play");
                if (sense.pace().by() instanceof Sense.Deed deed) {
                    assertTrue(Sense.DEEDS.contains(deed.on()), sense.encode());
                    for (var condition : deed.when()) assertNull(condition.of().act(), sense.encode());
                    refills.add(deed.when().isEmpty() ? "any deed" : "a deed with conditions");
                }
                boolean worn = sense.input() == Sense.WORN;
                // What is kept up has no charges and looks at nothing but its holder.
                if (worn) assertEquals(Sense.Pace.SHARED, sense.pace(), sense.encode());
                if (worn) for (var condition : sense.when()) assertTrue(Sense.self(condition.of().of()), sense.encode());
                for (var reading : sense.tell()) {
                    if (worn) assertTrue(reading.act() != null && Sense.self(reading.of()), sense.encode());
                    if (reading.act() == null) continue;
                    var skill = PLAIN.stream().filter(known -> known.name().equals(reading.act())).findFirst().orElseThrow();
                    acts.add(skill.name());
                    assertTrue(skill.can(reading.of(), sense.input()), sense.encode());
                    assertEquals(skill.settled(reading.args()), reading.args(), "every dial stands where it can: " + sense.encode());
                    if (worn) assertTrue(skill.keeps(), sense.encode());
                    boolean bare = reading.of().steps().isEmpty(), self = Sense.self(reading.of()), target = bare && reading.of().origin() == Sense.Origin.TARGET;
                    switch (skill.name()) {
                        // A look is from somewhere else.
                        case "view" -> assertFalse(self, sense.encode());
                        // Only the holder, a creature they met or a shot of their own can be held.
                        case "hold" -> assertTrue(self || target && (Sense.Reach.MET.on(sense.input()) || Sense.Reach.OWN.on(sense.input())), sense.encode());
                        case "size" -> assertTrue(self || target && Sense.Reach.MET.on(sense.input()), sense.encode());
                        case "push" -> ways.add(skill.value("way", reading.args()));
                        default -> { }
                    }
                    if (skill.name().equals("hold")) lasts.add(skill.count("lasts", reading.args()));
                }
            }
        }
        assertEquals(EnumSet.copyOf(SenseMutation.INPUTS), inputs, "every occasion is reached");
        assertEquals(Set.of("push", "hold", "view", "size", "show"), acts);
        assertEquals(Set.of("up", "to", "from", "over"), ways);
        assertTrue(lasts.size() > 20, "how long something lasts takes many values: " + lasts);
        assertEquals(Set.of(0, 1, 2, 3, 4, 5), charges);
        assertEquals(Set.of("clock", "play", "any deed", "a deed with conditions"), refills);
        // A line whose parents' abilities keep nothing up never comes to be worn that way.
        var plain = new SenseMutation(new Random(5), 0, LIVED, SenseMutation.INPUTS, List.of(PUSH, HOLD, VIEW));
        var sense = plain.begin();
        for (int birth = 0; birth < 3000; birth++) { sense = plain.change(sense, 1); assertNotEquals(Sense.WORN, sense.input(), sense.encode()); }
    }

    @Test void oneFiringDoesSeveralThingsWhenTheyDrawOnNothingOfTheHolders() {
        var bow = Sense.parse("on_projectile_apex tell target.do-hold-10 + target.do-view-10");
        var world = new Field(Map.of());
        world.target = new Thing("arrow1", "arrow", new TreeMap<>(), 3, 70, 0);
        world.does("hold", "arrow", 200); world.does("view", "arrow", 100);
        // Until it is known that they draw on nothing, one firing does one of them.
        assertEquals(1, bow.sense(world).acts().size());
        world.free.addAll(Set.of("hold", "view"));
        var report = bow.sense(world);
        assertEquals(2, report.acts().size());
        assertEquals(300, report.extraTicks());
        assertEquals(3, report.parts(), "itself and two parts");
        assertTrue(report.did());
        assertEquals("arrow hold 10, view 10", report.text());
        report.acts().forEach(act -> act.commit().run());
        assertEquals(List.of("hold[10] arrow1", "view[10] arrow1"), world.done);
        // With nothing to do it to, nothing happens and nothing is owed.
        world.target = null;
        assertNull(bow.sense(world));

        // A show is seen, not told, and is no part of what the ability costs.
        var flash = Sense.parse("on_strike tell target.do-show-flame-ring + target.do-push-over-3");
        world.target = new Thing("z1", "zombie", new TreeMap<>(), 1, 64, 0);
        world.shows.add("show"); world.free.add("push");
        world.does("show", "zombie", 0); world.does("push", "zombie", 80);
        report = flash.sense(world);
        assertEquals(2, report.acts().size());
        assertEquals(2, report.parts());
        assertEquals("zombie push over 3", report.text());
        assertFalse(report.showOnly());
        var only = Sense.parse("on_strike tell target.do-show-flame-ring").sense(world);
        assertTrue(only.showOnly());
        assertFalse(only.did());
        assertEquals(1, only.parts());
        assertEquals("", only.text());
    }

    /**
     * On a server every plain verb is seen and says nothing. The first run there showed that such an act on the holder
     * was passed over as something a holder knows anyway, and that one on anything else left the thing's name behind as
     * the whole report ("Striking Heave: cow").
     */
    @Test void whatSaysNothingOfItselfIsStillDoneAndLeavesNoWord() {
        var world = new Field(Map.of());
        world.does("push", Thing.HOLDER, 100); world.free.add("push"); world.silent.add("push");
        var leap = Sense.parse("on_jump tell holder.do-push-up-3").sense(world);
        assertNotNull(leap, "the holder is thrown although nothing is told");
        assertEquals("", leap.text());
        assertEquals(1, leap.acts().size());
        assertEquals(2, leap.parts(), "itself and the one part");
        assertTrue(leap.did());
        assertTrue(leap.about().isEmpty());
        world.target = new Thing("c1", "cow", new TreeMap<>(), 2, 64, 0);
        world.does("toss", "cow", 80); world.free.add("toss"); world.silent.add("toss");
        var heave = Sense.parse("on_strike tell target.do-toss-up-2").sense(world);
        assertEquals("", heave.text());
        assertEquals(List.of("c1"), heave.about().stream().map(Thing::id).toList());
        // Beside something that is told, the silent act adds nothing to the line.
        world.does("hold", "cow", 60); world.free.add("hold");
        assertEquals("cow hold 3", Sense.parse("on_strike tell target.do-toss-up-2 + target.do-hold-3").sense(world).text());
    }

    /** Asked for by a click is what the click was free for, and what was done to the clicked thing itself (2026-12-31). */
    @Test void aClickTheGameTookAskedOnlyForWhatIsDoneToTheClickedThing() {
        var cow = new Thing("cow", "cow", new TreeMap<>(), 3, 64, 0);
        var self = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), 0, 64, 0);
        var other = new Thing("sheep", "sheep", new TreeMap<>(), 5, 64, 0);
        Sense.Act toCow = new Sense.Act("toss", cow, "", 20, () -> { }), toSelf = new Sense.Act("push", self, "", 20, () -> { }),
                toOther = new Sense.Act("toss", other, "", 20, () -> { }), show = new Sense.Act("show", cow, "", 0, () -> { }, false, true),
                overCow = new Sense.Act("push", cow, "", 20, () -> { }, false, false, true);
        for (var click : List.of(AbilityTrigger.ON_ENTITY_INSPECT, AbilityTrigger.ON_BLOCK_INSPECT)) {
            for (var act : List.of(toCow, toSelf, toOther)) assertTrue(asked(report(act), click, false, () -> fail("not looked up")), "a free click asks for anything the item does");
            assertFalse(asked(report(show), click, false, () -> fail("not looked up")), "a show counts for nothing");
            assertTrue(asked(report(toCow), click, true, () -> cow));
            assertTrue(asked(report(toSelf, toCow), click, true, () -> cow));
            assertFalse(asked(report(toSelf), click, true, () -> cow));
            assertFalse(asked(report(toOther), click, true, () -> cow));
            assertFalse(asked(report(overCow), click, true, () -> cow), "a leap over the cow is done to the holder");
            assertFalse(asked(report(toSelf, show), click, true, () -> cow), "a show at the cow is not done to it");
            assertFalse(asked(report(toSelf), click, true, () -> null));
        }
        for (var unasked : List.of(AbilityTrigger.ON_JUMP, AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_WORLD_SCAN)) assertFalse(asked(report(toCow), unasked, false, () -> cow));
    }
    private static Sense.Report report(Sense.Act... acts) { return new Sense.Report("", List.of(), null, 1, List.of(acts), Map.of()); }
    private static boolean asked(Sense.Report report, AbilityTrigger on, boolean taken, java.util.function.Supplier<Thing> clicked) { return !report.asked(on, taken, clicked).isEmpty(); }

    /** Whatever the holder goes on to deal with, and whatever was asked for, it is known which parts were of use by it (2026-12-31). */
    @Test void aReportKnowsWhichPartsStandBehindIt() {
        var world = new Field(Map.of("time", "day"));
        world.put(3, 0, "cow[]"); world.put(0, 5, "wheat[]");
        world.does("toss", "cow", 20); world.does("push", Thing.HOLDER, 20); world.does("show", "wheat", 0);
        world.silent.addAll(List.of("toss", "push")); world.free.addAll(List.of("toss", "push")); world.shows.add("show");
        var report = Sense.parse("on_jump tell holder/near:bell[]:8.where + holder/near:cow[]:8.where + holder/near:cow[]:8.do-toss-up-3 + holder.do-push-up-3"
                + " + holder/near:wheat[]:8.do-show-a + holder/near:wheat[]:8.where + holder.time").sense(world);
        var by = report.by(List.of());
        assertEquals(List.of(1, 2), by.to("3,0").did(), "what told of the cow and what was done to it");
        assertEquals(List.of(5), by.to("0,5").did(), "a show at the wheat led nobody there");
        assertEquals(Parts.NONE, by.to("somewhere else"));
        assertEquals(List.of(2, 3), by.did(), "what was done, without the show");
        assertEquals(List.of(3), report.by(report.acts().stream().filter(act -> act.name().startsWith("push")).toList()).did(), "or only what was asked for");
        assertEquals(List.of(1, 3), Sense.parse("on_jump tell holder.time + holder/near:cow[]:8.remember + holder/near:cow[]:8.where + target.remember").marking().did());
    }

    /**
     * A review of round 17 found that an ability which names a bench twice paid for two and opened one: each act is
     * weighed before any is done, so the second looked as if it could be. Of what one body has one of at a time, the
     * same thing is done once. Two shows or two pushes are two things and both are done, as they were.
     */
    @Test void whatOneBodyHasOneOfAtATimeIsDoneOnceInOneAbility() {
        var world = new Field(Map.of());
        world.does("bench", Thing.HOLDER, 100); world.free.add("bench"); world.silent.add("bench");
        var twice = Sense.parse("on_block_inspect tell holder.do-bench-stonecutter + holder.do-bench-loom");
        var both = twice.sense(world);
        assertEquals(2, both.acts().size(), "as long as nothing says it is done once, both are done");
        assertEquals(3, both.parts());
        world.single.add("bench");
        var one = twice.sense(world);
        assertEquals(1, one.acts().size());
        assertEquals(2, one.parts(), "and only the one is paid for");
        one.acts().getFirst().commit().run();
        assertEquals(List.of("bench[stonecutter] holder"), world.done, "the first that is named");
        // To two different things it is two things.
        world.target = new Thing("c1", "cow", new TreeMap<>(), 2, 64, 0);
        world.does("stride", "cow", 80); world.does("stride", Thing.HOLDER, 80); world.free.add("stride"); world.silent.add("stride"); world.single.add("stride");
        assertEquals(2, Sense.parse("on_strike tell target.do-stride-1-10 + holder.do-stride-1-10").sense(world).acts().size());
        assertEquals(1, Sense.parse("on_strike tell target.do-stride-1-10 + target.do-stride-2-10").sense(world).acts().size());
    }

    @Test void anAbilityMayHoldChargesAndSaysWhatBringsOneBack() {
        var vault = Sense.parse("on_strike holds 3 by on_slay if target.kind is zombie & holder.time is night tell target.do-push-over-3");
        assertEquals(vault, Sense.parse(vault.encode()));
        assertEquals("on_strike holds 3 by on_slay if target.kind is zombie & holder.time is night tell target.do-push-over-3", vault.encode());
        assertEquals(3, vault.pace().charges());
        var deed = (Sense.Deed) vault.pace().by();
        assertEquals(AbilityTrigger.ON_SLAY, deed.on());
        assertEquals(2, deed.when().size());
        // One use costs itself, its one part and the act: 20 + 20 + 80 ticks. Three charges make each one two fifths dearer.
        assertEquals(120, vault.price(WORDS::ticks, WORDS::show));
        assertEquals(168, vault.pace().dearer(120));
        assertEquals(120, new Sense.Pace(1, new Sense.Wait(true)).dearer(120));
        assertEquals(216, new Sense.Pace(5, new Sense.Wait(true)).dearer(120));
        assertEquals("When you strike a creature: the creature you struck (throws you over it). Holds 3 charges; one returns when you slay a creature"
                + " (the creature you slew: zombie and you: time night), 2 times.", vault.explain(WORDS));
        assertEquals("When you jump: throws you up it. Holds 1 charge; one returns after 6 s, also while you are away.",
                Sense.parse("on_jump holds 1 by clock tell holder.do-push-up-2").explain(WORDS));
        assertEquals(" Holds 2 charges; one returns after 4 s of play.", Sense.parse("on_jump holds 2 by play tell holder.do-push-up-2").charges(WORDS));
        assertEquals("", Sense.parse("on_jump tell holder.do-push-up-2").charges(WORDS));
        assertEquals(Sense.Pace.SHARED, Sense.parse("on_jump tell holder.do-push-up-2").pace());
        // A show is no part of the price.
        assertEquals(120, Sense.parse("on_strike tell target.do-show-flame-ring + target.do-push-over-3").price(WORDS::ticks, WORDS::show));
        assertEquals("45 s", Sense.time(900)); assertEquals("1 s", Sense.time(1)); assertEquals("3 min", Sense.time(3600)); assertEquals("2 h", Sense.time(144000));
        for (String wrong : List.of("on_worn holds 1 by clock tell holder.do-size-2-1", "on_jump holds 0 by clock tell holder.light",
                "on_jump holds 6 by clock tell holder.light", "on_jump holds 2 tell holder.light", "on_jump holds 2 by tell holder.light",
                "on_jump holds 2 by on_nothing tell holder.light", "on_jump holds 2 by clock holds 3 by play tell holder.light"))
            assertThrows(IllegalArgumentException.class, () -> Sense.parse(wrong), wrong);
    }

    @Test void aWornAbilityKeepsThingsUpWhileItsConditionsHold() {
        var small = Sense.parse("on_worn when holder.time is night tell holder.do-size-2-1 + holder.do-show-flame-ring + holder.do-size-2-1");
        var night = new Field(Map.of("time", "night"));
        night.does("size", Thing.HOLDER, 0); night.does("show", Thing.HOLDER, 0);
        var kept = small.keep(night);
        assertEquals(List.of("size[2, 1]", "show[flame, ring]"), kept.stream().map(Sense.Kept::key).toList(), "each thing once");
        var ends = kept.stream().map(keeps -> keeps.begin().get()).toList();
        assertEquals(Set.of("size[2, 1]", "show[flame, ring]"), night.up);
        ends.forEach(Runnable::run);
        assertTrue(night.up.isEmpty());
        var day = new Field(Map.of("time", "day"));
        day.does("size", Thing.HOLDER, 0);
        assertEquals(List.of(), small.keep(day), "by day it keeps nothing up");
        // What the server cannot keep up is passed over, and an ability that answers an occasion keeps nothing up.
        var other = new Field(Map.of("time", "night"));
        assertEquals(List.of(), small.keep(other));
        assertEquals(List.of(), Sense.parse("on_jump tell holder.do-size-2-1").keep(night));
        // It looks at nothing but the holder: whatever else it names is passed over, and a condition about anything else never holds.
        assertEquals(1, Sense.parse("on_worn tell holder.do-size-2-1 + holder/near:wheat[]:10.do-size-2-1").keep(night).size());
        assertEquals(List.of(), Sense.parse("on_worn when holder/near:wheat[]:10.kind is wheat tell holder.do-size-2-1").keep(night));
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
        /** Acts that draw on nothing of the holder's, acts that are only for show, and acts that are seen and say nothing. */
        final Set<String> free = new TreeSet<>(), shows = new TreeSet<>(), silent = new TreeSet<>();
        @Override public Sense.Act act(String name, List<String> args, Thing at) {
            if (args.isEmpty() && !free.contains(name) && !shows.contains(name)) return act(name, at);
            Integer ticks = skills.get(name + " " + (at.id().equals(Thing.HOLDER) ? Thing.HOLDER : at.kind()));
            return ticks == null ? null : new Sense.Act(name, at, shows.contains(name) || silent.contains(name) ? "" : name + (args.isEmpty() ? "" : " " + String.join(" ", args)), ticks,
                    () -> done.add(name + args + " " + at.id()), !free.contains(name) && !shows.contains(name), shows.contains(name));
        }
        /** Acts of which one body has one at a time. */
        final Set<String> single = new TreeSet<>();
        @Override public String single(String act) { return single.contains(act) ? act : null; }
        /** What is being kept up right now. */
        final Set<String> up = new TreeSet<>();
        @Override public Sense.Kept keep(String name, List<String> args) {
            if (!skills.containsKey(name + " " + Thing.HOLDER)) return null;
            String key = name + args;
            return new Sense.Kept(name, key, 1, () -> { up.add(key); return () -> up.remove(key); });
        }
        Thing target;
        private final Map<String, Thing> things = new LinkedHashMap<>();
        private final Thing holder;
        Field(Map<String, String> holder) { this.holder = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(holder), 0, 64, 0); }
        void put(double x, double z, String words) {
            var thing = Thing.parse(words);
            String id = (int) x + "," + (int) z;
            things.put(id, new Thing(id, thing.kind(), thing.state(), x, 64, z));
        }
        /** Another worn item has already put that many characters above the hotbar. */
        int taken;
        @Override public int taken() { return taken; }
        @Override public Thing holder() { return holder; }
        @Override public Thing target() { return target; }
        @Override public Thing mark() { return null; }
        @Override public Thing at(double x, double y, double z) { return things.get((int) x + "," + (int) z); }
        @Override public Thing nearest(Thing from, Sense.Nearest near) {
            var kind = near.kind(); int range = near.reach();
            return things.values().stream().filter(kind::fits).filter(thing -> Math.abs(thing.x() - from.x()) <= range && Math.abs(thing.z() - from.z()) <= range)
                    .min(Comparator.comparingDouble(thing -> Math.hypot(thing.x() - from.x(), thing.z() - from.z()))).orElse(null);
        }
    }
}
