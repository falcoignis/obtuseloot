package obtuseloot.ecology;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Whether evolution keeps producing something new that is of use, compared with the same births without selection.
 * The expectations were registered in docs/open-ended-evolution.md before the first run.
 */
class OpenEndedEvolutionTest {
    /** A quick guard for every build, on one seed. It keeps the mechanism working; it is no evidence of open-endedness. */
    @Test void breedingFromWhatHoldersActedOnBeatsBreedingAtRandom() {
        var terms = ModeledWorld.Terms.changing(1);
        ModeledWorld selection = run(terms, ModeledWorld.Heredity.SELECTION, ModeledWorld.Given.NOTHING, 3000), again = run(terms, ModeledWorld.Heredity.SELECTION, ModeledWorld.Given.NOTHING, 3000);
        assertEquals(selection.credits, again.credits, "the same seed replays the same history");
        int own = selection.credits.size(), random = run(terms, ModeledWorld.Heredity.NEUTRAL, selection.given(), 3000).credits.size();
        assertTrue(own > 2 * random, own + " against " + random);
    }
    private static ModeledWorld run(ModeledWorld.Terms terms, ModeledWorld.Heredity arm, ModeledWorld.Given given, int turns) {
        try (var world = new ModeledWorld(terms, arm, given)) { world.run(turns); return world; }
    }

    /** One third of one run. */
    private record Row(String world, int turns, ModeledWorld.Heredity arm, long seed, int third, OpenEndedness.Third value) {
        static final String HEAD = "world,turns,arm,seed,third,wants_met,trips_led,acted_per_item_life,abilities_in_100,kinds_in_100,kinds_served,new_ways,new_ways_at_equal_trips,working_parts,families_born,families_lost,newcomers,ways_of_doing_in_100,abilities_that_do,new_ways_of_doing,health_lost,deaths,items_with_proven_deed,new_shapes";
        @Override public String toString() {
            return String.join(",", world, "" + turns, arm.name().toLowerCase(Locale.ROOT), "" + seed, "" + third,
                    java.util.Arrays.stream(value.cells()).mapToObj(Double::toString).collect(java.util.stream.Collectors.joining(",")));
        }
        static Row of(String line) {
            String[] cell = line.split(",");
            return new Row(cell[0], Integer.parseInt(cell[1]), ModeledWorld.Heredity.valueOf(cell[2].toUpperCase(Locale.ROOT)), Long.parseLong(cell[3]), Integer.parseInt(cell[4]),
                    OpenEndedness.Third.of(java.util.Arrays.stream(cell).skip(5).mapToDouble(Double::parseDouble).toArray()));
        }
    }
    /** Selection comes first, because random breeding needs its share of founders. */
    private static final List<ModeledWorld.Heredity> ARMS = List.of(ModeledWorld.Heredity.values());
    /**
     * Runs every arm with one seed, in a process of its own: worlds in one process would influence each other. A fourth
     * argument, which the experiment never gives, names the only arms to run when something is looked into; they run in the
     * experiment's order, and what an arm measures depends on the arms before it in the same process.
     */
    public static void main(String[] args) {
        var only = args.length > 3 ? List.of(args[3].toUpperCase(Locale.ROOT).split(",")) : null;
        String name = args[0];
        int turns = Integer.parseInt(args[1]);
        long seed = Long.parseLong(args[2]);
        // "living-doing" is the living world with players who also jump, fight, shoot, eat and make things.
        boolean deeds = name.endsWith("-doing");
        var terms = switch (deeds ? name.substring(0, name.length() - "-doing".length()) : name) {
            case "steady" -> ModeledWorld.Terms.steady(seed);
            case "sparse" -> ModeledWorld.Terms.sparse(seed);
            case "changing" -> ModeledWorld.Terms.changing(seed);
            case "living" -> ModeledWorld.Terms.living(seed);
            case "village" -> ModeledWorld.Terms.village(seed, 2);
            case "village10" -> ModeledWorld.Terms.village(seed, 10);
            default -> throw new IllegalArgumentException(name);
        };
        if (deeds) terms = terms.withDeeds();
        var given = ModeledWorld.Given.NOTHING;
        for (var arm : ARMS) {
            if (only != null && !only.contains(arm.name())) continue;
            var world = run(terms, arm, given, turns);
            if (arm == ModeledWorld.Heredity.SELECTION) given = world.given();
            var thirds = OpenEndedness.measure(world, turns).thirds();
            if (deeds) System.err.println("doing " + name + " " + seed + " " + arm.name().toLowerCase(Locale.ROOT) + ": " + world.doingNow(turns));
            if (deeds) System.err.println("ways " + name + " " + seed + " " + arm.name().toLowerCase(Locale.ROOT) + " in twelfths, ways new to the run / not in the twelfth before / working, then shapes new to the run / working: "
                    + OpenEndedness.freshByPeriod(world, turns, 12).stream().map(one -> one[0] + "/" + one[1] + "/" + one[2] + " " + one[3] + "/" + one[4]).collect(java.util.stream.Collectors.joining(", ")));
            for (int i = 0; i < 3; i++) System.out.println("row " + new Row(name, turns, arm, seed, i + 1, thirds.get(i)));
            // Beside the criteria, to see what the abilities that act are doing: none of this is judged.
            var late = world.births.subList(Math.max(0, world.births.size() - 500), world.births.size());
            System.err.printf(Locale.ROOT, "also %s %d %s: base abilities used on purpose %d times, acts borrowed by senses %d, trips led by an act %d of %d; of all %d births %d carry a sense that acts; of the last %d births %d carry a sense and %d a sense that acts%n",
                    name, seed, arm.name().toLowerCase(Locale.ROOT), world.deeds.size(), world.borrowed.size(),
                    world.credits.stream().filter(credit -> credit.led() && credit.form().way().contains(" does ")).count(), world.credits.stream().filter(ModeledWorld.Credit::led).count(), world.births.size(),
                    world.births.stream().filter(birth -> birth.abilities().stream().anyMatch(id -> world.programs.getOrDefault(id, "").contains(obtuseloot.abilities.sense.Sense.DO))).count(), late.size(),
                    late.stream().filter(birth -> birth.abilities().stream().anyMatch(world.programs::containsKey)).count(),
                    late.stream().filter(birth -> birth.abilities().stream().anyMatch(id -> world.programs.getOrDefault(id, "").contains(obtuseloot.abilities.sense.Sense.DO))).count());
            if (world.asks > 0) {
                int from = turns - turns / 3;
                long led = world.credits.stream().filter(credit -> credit.led() && credit.turn() >= from).count();
                System.err.printf(Locale.ROOT, "also %s %d %s: players asked the item in hand %d times; in the last third %d of %d trips were led by an answer to a click, %d by a mark; of the last %d births %d carry a sense that answers a click%n",
                        name, seed, arm.name().toLowerCase(Locale.ROOT), world.asks,
                        world.credits.stream().filter(credit -> credit.led() && credit.turn() >= from && credit.form().way().startsWith("ON_BLOCK_INSPECT")).count(), led,
                        world.credits.stream().filter(credit -> credit.led() && credit.turn() >= from && credit.form().way().contains("mark")).count(), late.size(),
                        late.stream().filter(birth -> birth.abilities().stream().anyMatch(id -> world.programs.getOrDefault(id, "").startsWith("on_block_inspect"))).count());
            }
        }
    }

    /**
     * Writes every number and the computed verdict to target/open-ended-evolution; it asserts nothing about them. With
     * {@code obtuseloot.rows} it runs nothing and judges the numbers that earlier runs wrote below that directory.
     */
    /**
     * What the test world lets three acts do about a hard landing (2026-12-28), each as the plugin has it: a glide
     * begins only at a jump or afloat, a lighter body comes down unhurt and a heavier one does not, a spring spares a
     * landing whole and is spent by the plugin's arithmetic and the game's, a landing goes in the order a server has
     * it, and whatever answers a hurt is too late for the landing that set it off. Each line fails if what it names is
     * undone.
     */
    @Test void aGlideALighterBodyAndASpringTakeTheHarmOutOfAHardLanding() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION)) {
            var jump = obtuseloot.abilities.AbilityTrigger.ON_JUMP; var sneak = obtuseloot.abilities.AbilityTrigger.ON_SNEAK; var hurt = obtuseloot.abilities.AbilityTrigger.ON_HURT;
            var none = List.<String>of();
            world.run(1); // so that the clock is past the moment at which nothing has begun yet
            // What the player wears answers no hurt, so that only what is named below does.
            for (int slot = 0; slot < 6; slot++) world.wears(slot, "on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("land"), none), "nothing done, a hard landing takes what it takes");

            assertEquals(List.of(0.0), world.landings(jump, List.of("soar-5", "land"), none), "a glide begun at a jump spares the landing");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("soar-5", "land"), none), "on the ground there is nothing to glide from");
            assertEquals(List.of("soar-5"), world.refused);
            assertEquals(List.of(0.0), world.landings(sneak, List.of("give-levitation-10", "wait-1", "soar-5", "land"), none), "whoever floats is in the air");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("give-levitation-10", "soar-5", "land"), none), "but stands on the ground still in the tick they were made to");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("give-levitation-10", "wait-1", "land"), none), "and floating alone spares nothing");
            assertEquals(List.of(6.0), world.landings(jump, List.of("hold-10", "soar-5", "land"), none), "whoever hangs in the air is not theirs to move");
            assertEquals(List.of(6.0), world.landings(jump, List.of("there:view-10", "soar-5", "land"), none), "nor whoever looks from elsewhere");
            assertEquals(List.of("soar-5"), world.refused);
            assertEquals(List.of(0.0), world.landings(jump, List.of("soar-5", "hold-10", "there:view-10", "land"), none));
            assertEquals(List.of("hold-10", "there:view-10"), world.refused, "a glider is not hung in the air or taken to look from elsewhere");
            assertEquals(List.of(0.0, 6.0), world.landings(jump, List.of("soar-5", "land", "land"), none), "the ground ends a glide");

            assertEquals(List.of(0.0), world.landings(sneak, List.of("weight-quarter-10", "land"), none), "lighter, they come down unhurt");
            assertEquals(List.of(0.0), world.landings(sneak, List.of("weight-half-3", "land"), none));
            assertEquals(List.of(6.0), world.landings(sneak, List.of("weight-triple-10", "land"), none), "heavier spares nothing");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("weight-double-10", "weight-quarter-10", "land"), none), "a weight that is changed is not changed again");
            assertEquals(List.of(0.0), world.landings(sneak, List.of("weight-double-3", "wait-60", "weight-quarter-10", "land"), none), "until it has run out, to the tick");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("weight-double-3", "wait-59", "weight-quarter-10", "land"), none));
            assertEquals(List.of(0.0), world.landings(sneak, List.of("weight-quarter-3", "wait-72", "land"), none), "unhurt for the twelve ticks the weight takes to come back");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("weight-quarter-3", "wait-73", "land"), none));
            assertEquals(List.of(0.0), world.landings(sneak, List.of("weight-quarter-3", "wait-60", "weight-double-10", "wait-12", "land"), none), "made heavier while light still, light for the twelve ticks that takes");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("weight-quarter-3", "wait-60", "weight-double-10", "wait-13", "land"), none));

            // A landing of six points is a fall of nine blocks. The comedown from 5.4 takes two points and the one from 3.24 none, so it spends two.
            assertEquals(List.of(0.0, 6.0), world.landings(sneak, List.of("bounce-1", "land", "land"), none), "the last throw comes down unhurt, and then the spring is spent");
            assertEquals(List.of(0.0, 6.0), world.landings(sneak, List.of("bounce-2", "land", "land"), none));
            assertEquals(List.of(0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-3", "land", "land", "land"), none), "two for the first fall, the last for the second");
            assertEquals(List.of(0.0, 0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-5", "land", "land", "land", "land"), none));
            assertEquals(List.of(0.0, 0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-5", "bounce-1", "land", "land", "land", "land"), none), "a spring that is there and no emptier is not wound again");
            assertEquals(List.of("bounce-1"), world.refused);
            assertEquals(List.of(0.0, 0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-1", "bounce-5", "land", "land", "land", "land"), none), "a fuller one replaces it");
            assertEquals(List.of(0.0), world.landings(sneak, List.of("bounce-1", "wait-1200", "land"), none), "a spring waits a minute");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("bounce-1", "wait-1201", "land"), none));
            assertEquals(List.of(0.0, 0.0), world.landings(sneak, List.of("bounce-3", "wait-1150", "land", "wait-150", "land"), none), "and ten seconds more after a landing that left it some");
            assertEquals(List.of(0.0, 0.0, 6.0), world.landings(jump, List.of("bounce-1", "soar-5", "land", "land", "land"), none), "a spring is not spent on a landing that a glide spares");
            // A view of ten seconds takes the holder away for 230 ticks, and the spring's minute does not run meanwhile.
            assertEquals(List.of(0.0), world.landings(sneak, List.of("bounce-1", "there:view-10", "wait-1430", "land"), none), "a spring's minute does not run on one who looks from elsewhere");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("bounce-1", "there:view-10", "wait-1431", "land"), none));
            assertEquals(List.of(0.0), world.landings(sneak, List.of("there:view-10", "wait-100", "bounce-1", "wait-1330", "land"), none), "nor for what is left of a view it was wound in");
            assertEquals(List.of(6.0), world.landings(sneak, List.of("there:view-10", "wait-100", "bounce-1", "wait-1331", "land"), none));

            // Whatever answers a hurt comes after the hurt is settled: it spares a later landing, never the one that set it off.
            assertEquals(List.of(6.0, 0.0, 6.0), world.landings(sneak, List.of("land", "land", "land"), List.of("bounce-1")), "and a landing the spring takes is no hurt to answer");
            assertEquals(List.of(6.0, 0.0, 0.0), world.landings(sneak, List.of("land", "land", "land"), List.of("weight-quarter-10")));
            assertEquals(List.of(6.0, 0.0, 0.0), world.landings(sneak, List.of("land", "land", "land"), List.of("give-slow_falling-10")));
            assertEquals(List.of(0.0, 6.0, 0.0), world.landings(jump, List.of("soar-5", "land", "land", "land"), List.of("bounce-1")), "a landing that a glide spares is no hurt to answer either");

            // A landing that something spares, or that a spring takes, is no occasion at all.
            int occasions = world.occasions.getOrDefault(hurt, 0);
            world.landings(jump, List.of("soar-5", "land"), none); world.landings(sneak, List.of("weight-quarter-10", "land"), none); world.landings(sneak, List.of("bounce-1", "land"), none);
            assertEquals(occasions, world.occasions.getOrDefault(hurt, 0));
            world.landings(sneak, List.of("land"), none);
            assertEquals(occasions + 1, world.occasions.getOrDefault(hurt, 0));

            // A ward (boots with Feather Landing) takes a landing whole and rests. A waiting spring has the landing before it.
            world.wears(5, "survival.feather_landing");
            assertEquals(List.of(0.0, 6.0), world.landings(sneak, List.of("land", "land"), none), "a ward takes a landing whole, and rests");
            occasions = world.occasions.getOrDefault(hurt, 0);
            assertEquals(List.of(0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-1", "land", "land", "land"), none));
            assertEquals(occasions + 2, world.occasions.getOrDefault(hurt, 0), "the spring had the first landing, and no ward was asked about it");
            // The ward rests 200 ticks from when it is spent. The spring had the first landing, so the ward was spent at the second and still rests at the third.
            assertEquals(List.of(0.0, 0.0, 6.0), world.landings(sneak, List.of("bounce-1", "land", "wait-150", "land", "wait-100", "land"), none), "a waiting spring has the landing before a ward does");
            // What a ward takes whole, nothing else hears of: the chestplate's answer winds its spring at the second landing, not the first.
            world.wears(3, "on_hurt tell holder.do-bounce-3");
            assertEquals(List.of(0.0, 6.0, 0.0), world.landings(sneak, List.of("land", "land", "land"), none), "what a ward takes whole, no other item answers");
        }
        assertEquals(2, ModeledWorld.springsFor(6, 5));
        assertEquals(1, ModeledWorld.springsFor(6, 1));
        assertEquals(1, ModeledWorld.springsFor(2, 5), "a fall of five blocks is thrown back to three, which hurts nobody");
        assertEquals(3, ModeledWorld.springsFor(10, 5), "thirteen blocks: thrown back to 7.8 and to 4.68, which both hurt, and then to 2.8");
        assertEquals(0, ModeledWorld.springsFor(0.5, 5), "what takes less than a point is no hard landing");
    }

    /** A world for looking at single acts: one turn old, and what its first player wears answers nothing that is done below. */
    private static ModeledWorld quiet() {
        var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION);
        world.run(1);
        for (int slot = 0; slot < 6; slot++) world.wears(slot, "on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where");
        return world;
    }
    private static final obtuseloot.abilities.AbilityTrigger STRIKE = obtuseloot.abilities.AbilityTrigger.ON_STRIKE, SNEAK = obtuseloot.abilities.AbilityTrigger.ON_SNEAK,
            JUMP = obtuseloot.abilities.AbilityTrigger.ON_JUMP, SHOOT = obtuseloot.abilities.AbilityTrigger.ON_SHOOT, CLICK = obtuseloot.abilities.AbilityTrigger.ON_BLOCK_INSPECT;

    /** 2026-12-29, group B of the correction: what the game does not give in a fight is not given here. */
    @Test void aTiedOrCarriedCreatureAndAHolderHungInTheAirAreStillInTheFight() {
        try (var world = quiet()) {
            assertEquals(List.of("struck, strikes"), world.fight(STRIKE, "zombie", List.of("look")), "nothing done: the creature strikes and is struck");
            assertEquals(List.of("spared, strikes", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:hold-5", "look", "wait-101", "look")), "a held creature strikes nobody and can be struck, for as long as it is held");
            assertEquals(List.of("struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:tether-5-10", "look")), "a rope only draws back what strays");
            assertEquals(List.of(), world.refused, "though it is tied");
            assertEquals(List.of("struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:carry-30", "look")), "what sits on the shoulders still reaches them");
            assertEquals(List.of(), world.refused, "though it is carried");
            assertEquals(List.of("struck, strikes"), world.fight(JUMP, "zombie", List.of("hold-10", "look")), "whoever hangs in the air hangs where they are");
            assertEquals(List.of(), world.refused);

            assertEquals(List.of("spared, cannot", "cannot", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:ride-10", "look", "aim", "wait-200", "look")), "a zombie cannot strike whoever sits on it, nor they it");
            assertEquals(List.of("struck, cannot", "struck, strikes"), world.fight(STRIKE, "spider", List.of("foe:ride-10", "look", "sneak", "look")), "a spider can");
            assertEquals(List.of("struck, strikes"), world.fight(STRIKE, "zombie", List.of("other:ride-10", "look")), "riding another creature is no shelter from this one");

            world.fight(STRIKE, "zombie", List.of("foe:hold-5", "foe:hold-5", "wait-100", "foe:hold-5"));
            assertEquals(List.of("foe:hold-5"), world.refused, "what is held is not held again, until that has run out");
            assertEquals(List.of("spared, strikes", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:hold-30", "look", "until-next", "look")), "a hold on one creature does not keep the next one busy");
            assertEquals(List.of("spared, cannot", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:toss-up-5", "look", "next", "look")), "nor does a throw of one keep the next one away");
        }
    }

    /** A likeness draws what is after the holder from within sixteen blocks of itself, and what it drew stays after it. */
    @Test void aLikenessDrawsWhatIsNearItAndNothingElse() {
        try (var world = quiet()) {
            assertEquals(List.of("spared, strikes", "spared, strikes", "struck, strikes"), world.fight(SNEAK, "zombie", List.of("lure-10", "look", "wait-199", "look", "wait-1", "look")), "one left where they stand keeps the creature busy while it stands");
            assertEquals(List.of("spared, strikes", "struck, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "lure-2", "wait-39", "look", "wait-1", "look")), "a new likeness takes the old one's place, also when it lasts shorter");
            assertEquals(List.of("struck, strikes", "struck, strikes", "spared, strikes"), world.fight(SNEAK, "zombie", List.of("far:40:lure-20", "look", "walk-10", "walk-10", "look", "walk-4", "look")), "one forty blocks off draws nothing until the fight comes within sixteen of it");
            assertEquals(List.of("spared, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "walk-10", "walk-10", "walk-10", "look")), "and what was drawn stays after it however far they go");
            assertEquals(List.of("struck, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "walk-10", "walk-10", "walk-10", "next", "look")), "which the next creature was not");
            assertEquals(List.of("spared, strikes", "struck, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "walk-10", "walk-10", "walk-10", "look", "blow", "look")), "unless they strike it, which turns it on them");
            assertEquals(List.of("spared, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "blow", "look")), "until the likeness draws it again, near by at once");
            assertEquals(List.of("spared, strikes"), world.fight(SNEAK, "slime", List.of("lure-20", "walk-10", "walk-10", "walk-10", "blow", "look")), "but for a slime, which goes for no one because of a blow");
            assertEquals(List.of("spared, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "next", "look")), "unless it comes at them near the likeness");
            assertEquals(List.of("struck, strikes"), world.fight(SNEAK, "zombie", List.of("lure-20", "far:40:lure-20", "look")), "a new one further off has drawn nothing yet");
            assertEquals(List.of(), world.refused);
            world.fight(SNEAK, "zombie", List.of("far:60:lure-10"));
            assertEquals(List.of("far:60:lure-10"), world.refused, "none is set up further than 48 blocks off");
        }
    }

    /** What a player does besides, and what a creature does to them, in turns as a run has them. */
    @Test void aRunFollowsTheSameRulesTurnByTurn() {
        try (var world = quiet()) {
            String deeds = "deeds-1500";
            assertEquals(List.of("jumps, sneaks, eats, makes, strikes, is struck, lands"), world.fight(STRIKE, "zombie", List.of(deeds, "did")), "left alone everything comes about");
            assertEquals(List.of("jumps, sneaks, eats, makes, strikes, lands"), world.fight(STRIKE, "zombie", List.of("foe:hold-30", deeds, "did")), "a held creature strikes nobody");
            assertEquals(List.of("jumps, sneaks, eats, makes, lands"), world.fight(STRIKE, "zombie", List.of("foe:toss-up-5", deeds, "did")), "one that was thrown up neither strikes nor is struck");
            assertEquals(List.of("sneaks, eats, makes, strikes, is struck"), world.fight(JUMP, "zombie", List.of("hold-30", deeds, "did")), "whoever hangs in the air jumps nowhere and lands nowhere, and fights on");
            assertEquals(List.of("sneaks, eats, makes"), world.fight(SNEAK, "zombie", List.of("give-levitation-30", "wait-100", deeds, "did")), "whoever has floated up is out of the fight too");
            assertEquals(List.of("sneaks, eats, makes, shoots"), world.fight(SNEAK, "zombie", List.of("bow", "give-levitation-30", "wait-100", deeds, "did")), "but with a bow");
            assertEquals(List.of(""), world.fight(SNEAK, "zombie", List.of("there:view-30", deeds, "did")), "a spectator does nothing, and nothing happens to them");
            assertEquals(List.of(""), world.fight(SNEAK, "zombie", List.of("slain", "there:view-30", deeds, "did", "look")).subList(0, 1), "nor does anything come at them");

            assertEquals(List.of("sneaks, eats, makes, strikes, is struck"), world.fight(SHOOT, "zombie", List.of("shot:hitch-5", deeds, "did")), "whoever sits on something jumps nowhere and lands nowhere either");

            assertEquals("took 5.0", world.fight(SNEAK, "zombie", List.of("slain", "give-levitation-10", "wait-165", "turns-1")).getFirst(), "a float that has run out ends in a landing at the next turn");
            assertNotEquals(List.of("moved 0.0"), world.fight(SNEAK, "zombie", List.of("slain", "goes", "where")), "left alone they go on");
            assertEquals(List.of("moved 0.0"), world.fight(JUMP, "zombie", List.of("slain", "hold-10", "goes", "where")), "whoever hangs goes nowhere");
            assertEquals(List.of("moved 0.0"), world.fight(SNEAK, "zombie", List.of("slain", "there:view-10", "goes", "where")), "nor does a spectator");
            world.fight(SNEAK, "zombie", List.of("slain", "goes", "wait-40", "goes", "wait-40", "goes", "wait-40", "goes", "wait-40", "recall-4"));
            assertEquals(List.of(), world.refused, "where they stood is remembered turn by turn");
            world.fight(CLICK, "zombie", List.of("slain", "perch-60", "goes", "perch-60"));
            assertEquals(List.of(), world.refused, "whoever goes on has got up from their seat");

            assertEquals(List.of("on the ground", "in the air", "on the ground", "in the air", "in the air", "on the ground"),
                    world.fight(JUMP, "zombie", List.of("air", "hold-2", "air", "wait-41", "air", "give-levitation-2", "wait-1", "air", "wait-39", "air", "wait-1", "air")),
                    "in the air is whoever hangs and whoever floats, from the tick after they were made to");
        }
    }

    /** Group B4: a float is in reach until it is over the creature's head, and ends in a landing from as high as it took them. */
    @Test void whoeverFloatsIsInReachAtFirstAndComesDownFromAsHighAsItTookThem() {
        try (var world = quiet()) {
            double v = 0, h = 0; int over = 0;
            for (int tick = 1; tick <= 200; tick++) { v = (v + (0.05 - v) * 0.2) * 0.98; h += v; if (over == 0 && h >= 1.95) over = tick; if (tick > 20) assertEquals(h, ModeledWorld.risen(tick), 0.02, "as high as the game's own arithmetic has it, tick " + tick); }
            assertEquals(47, over, "over a zombie's head after so many ticks");
            assertTrue(ModeledWorld.risen(46) < 1.95 && ModeledWorld.risen(47) >= 1.95);

            assertEquals(List.of("struck, strikes", "struck, strikes", "spared, strikes", "spared, strikes", "spared, cannot", "shoots", "spared, cannot", "struck, strikes"),
                    world.fight(SNEAK, "zombie", List.of("give-levitation-10", "look", "wait-46", "look", "wait-1", "look", "wait-18", "look", "wait-1", "look", "aim", "wait-134", "look", "wait-1", "look")),
                    "struck until they are over its head, striking as far down as a blade reaches, and an arrow always");
            assertEquals(List.of("struck, strikes", "spared, strikes", "spared, strikes", "spared, cannot"), world.fight(SNEAK, "enderman", List.of("give-levitation-10", "wait-67", "look", "wait-1", "look", "wait-18", "look", "wait-1", "look")), "a tall one reaches higher");
            assertEquals(List.of("struck, strikes", "spared, strikes", "spared, strikes", "spared, cannot"), world.fight(SNEAK, "spider", List.of("give-levitation-10", "wait-23", "look", "wait-1", "look", "wait-18", "look", "wait-1", "look")), "a low one less");
            assertEquals(List.of("struck, strikes", "spared, strikes", "spared, strikes", "spared, cannot", "shoots", "spared, cannot", "struck, strikes"),
                    world.fight(STRIKE, "zombie", List.of("foe:give-levitation-10", "wait-43", "look", "wait-1", "look", "wait-49", "look", "wait-1", "look", "aim", "wait-106", "look", "wait-1", "look")), "a creature made to float strikes until it is over their head");

            assertEquals(List.of("took 0.0", "took 5.0", "took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-200", "down", "wait-1", "down", "down")),
                    "ten seconds take them 8.9 blocks up, and the game takes the whole blocks over three, once");
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-4", "wait-81", "down")), "3.5 blocks hurt nobody");
            assertEquals(List.of("died"), world.fight(SNEAK, "zombie", List.of("give-levitation-30", "wait-601", "down")), "thirty seconds are 27 blocks");
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "give-slow_falling-30", "wait-201", "down")), "what spares any landing spares this one");
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-150", "soar-5", "wait-51", "down")),
                    "a glide begun while floating brings them to the ground, and the float starts again from there");
            assertEquals(List.of(), world.refused);
            assertEquals(List.of("spared, cannot", "struck, strikes"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-190", "hold-5", "wait-20", "look", "wait-80", "look")), "whoever hangs there when a float runs out is as high as before for as long as they hang");
            assertEquals(List.of("took 0.0", "took 3.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-150", "hold-5", "wait-60", "down", "wait-41", "down")), "whoever hangs in the air is not lifted, and comes down when they no longer hang");
            assertEquals(List.of("took 1.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-50", "hold-5", "wait-151", "down")), "and is lifted again if the float goes on");
            assertEquals(List.of("took 0.0", "took 3.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-150", "there:view-2", "wait-60", "down", "wait-10", "down")), "and so with whoever looks from elsewhere: they are put back where they were");
            assertEquals(List.of("took 3.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-150", "hold-5", "wait-1", "there:view-2", "wait-71", "down")), "whoever hangs is let down before they look from elsewhere");
            for (var taken : List.of(List.of("wait-150", "far:6:put-10"), List.of("wait-150", "on:ON_STRIKE", "foe:swap"), List.of("walk-4", "walk-4", "walk-4", "wait-30", "recall-4"), List.of("wait-150", "on:ON_STRIKE", "foe:ride-2"))) {
                var steps = new java.util.ArrayList<>(List.of("give-levitation-10")); steps.addAll(taken); steps.addAll(List.of("wait-51", "down"));
                assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", steps), "whoever is taken to the ground floats from there: " + taken);
                assertEquals(List.of(), world.refused);
            }
            // Blocks up after so many ticks of a float: 4.4 after 100, 5.7 after 130, 6.6 after 150, 8.9 after 200.
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-10", "on:ON_STRIKE", "foe:ride-5", "wait-191", "down")), "nobody floats out of a saddle");
            assertEquals(List.of("took 2.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-50", "on:ON_STRIKE", "foe:ride-10", "wait-20", "sneak", "wait-131", "down")), "until they get off");
            assertEquals(List.of("took 2.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-50", "on:ON_STRIKE", "foe:ride-10", "wait-20", "slain", "wait-131", "down")), "or the creature under them is gone");
            assertEquals(List.of("took 3.0"), world.fight(STRIKE, "zombie", List.of("give-levitation-10", "foe:follow-10", "wait-20", "slain", "wait-181", "down")), "whose eyes come home with the creature's end are lifted from then on");
            assertEquals(List.of("took 4.0"), world.fight(SHOOT, "zombie", List.of("give-levitation-9", "shot:hitch-5", "wait-181", "down")), "nobody floats off a shot they ride");
            assertEquals(List.of("took 5.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-15", "wait-50", "hold-2", "wait-50", "there:view-2", "wait-201", "down")), "one time of being kept still does not make the other forgotten");
            assertEquals(List.of("took 2.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-5", "wait-90", "hold-5", "wait-105", "give-levitation-5", "wait-101", "down")), "whoever hung when a float ran out falls only from then on, and the next one lifts them from there");
            assertEquals(List.of("took 6.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-5", "wait-90", "hold-10", "wait-20", "give-levitation-15", "wait-301", "down")), "one begun while they still hang lifts them when they no longer do");
            assertEquals(List.of("took 5.0"), world.fight(JUMP, "zombie", List.of("hold-30", "dies", "give-levitation-10", "wait-201", "down")), "whoever comes back from death hangs no more");
            // Several things may keep them still, one after another or at once, and each ends for itself (found by the third reader).
            assertEquals(List.of("took 0.0"), world.fight(STRIKE, "zombie", List.of("give-levitation-10", "foe:ride-5", "wait-110", "hold-5", "sneak", "wait-101", "down")), "a sneak ends no hang, whatever they rode before");
            assertEquals(List.of("took 7.0"), world.fight(STRIKE, "zombie", List.of("give-levitation-20", "foe:follow-2", "wait-100", "hold-5", "wait-10", "slain", "wait-291", "down")), "nor does the end of a creature their eyes went along with long ago");
            assertEquals(List.of("took 3.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-150", "hold-5", "wait-110", "there:view-2", "wait-71", "down")), "being kept still after the float ran out takes nothing off it");
            assertEquals(List.of("took 4.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-15", "wait-10", "there:view-5", "hold-2", "wait-291", "down")), "of two at once the longer counts, and nothing counts twice");
            assertEquals(List.of("on the ground"), world.fight(JUMP, "zombie", List.of("there:view-2", "hold-10", "wait-71", "air")), "a hang that begins under a view ends with it");
            assertEquals(List.of("took 0.0"), world.fight(CLICK, "zombie", List.of("perch-60", "give-levitation-10", "wait-201", "down")), "nobody floats off a seat");
            assertEquals(List.of("took 5.0"), world.fight(CLICK, "zombie", List.of("perch-60", "give-levitation-15", "wait-100", "hurt", "wait-201", "down")), "until they are hurt out of it");
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-190", "hold-5", "wait-20", "far:6:put-10", "wait-100", "down")), "whoever is taken to the ground while they still hang has no landing left");
            assertEquals(List.of("took 5.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-260", "far:6:put-10", "down")), "whoever had come down before has had theirs");
            for (var ends : List.of(List.of("far:6:put-10"), List.of("on:ON_STRIKE", "foe:swap"), List.of("on:ON_SHOOT", "shot:hitch-5", "wait-21"), List.of("on:ON_STRIKE", "foe:ride-2", "wait-41"))) {
                var steps = new java.util.ArrayList<>(List.of("hold-10", "air")); steps.addAll(ends); steps.add("air");
                assertEquals(List.of("in the air", "on the ground"), world.fight(JUMP, "zombie", steps), "whoever is taken elsewhere hangs no more: " + ends);
                assertEquals(List.of(), world.refused);
            }
            assertEquals(List.of("in the air"), world.fight(JUMP, "zombie", List.of("hold-10", "on:ON_SHOOT", "shot:hitch-5", "wait-21", "on:ON_JUMP", "hold-5", "air")), "whoever was let down for a ride on their shot may be hung up again after it");
            assertEquals(List.of(), world.refused);

            assertEquals(List.of("took 5.0", "took 5.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-300", "give-levitation-10", "wait-1", "down", "wait-200", "down")), "made to float again once they were down: that landing is not forgotten, and the new one is from the ground");
            assertEquals(List.of("took 0.0", "took 6.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-203", "give-levitation-2", "wait-1", "down", "wait-40", "down")), "made to float again while they fell: the game forgets that fall, and they go on from where they were");
            // The same by the game's own arithmetic, a tick at a time, which moves a body first and then changes its
            // pace: ten seconds up, a fall, and up again. And so for one who hung there when the float ran out. The world's
            // estimate is good to a tenth of a block, so what ends within that of a whole one is left out (8 ticks, 7.92).
            for (boolean hung : new boolean[] {false, true}) for (int falls : List.of(1, 3, 6, 10)) {
                double y = 0, pace = 0;
                for (int tick = 0; tick < (hung ? 190 : 200); tick++) { y += pace; pace = (pace + (0.05 - pace) * 0.2) * 0.98; }
                if (hung) pace = 0;
                for (int tick = 0; tick < falls; tick++) { y += pace; pace = (pace - 0.08) * 0.98; }
                for (int tick = 0; tick < 100; tick++) { y += pace; pace = (pace + (0.05 - pace) * 0.2) * 0.98; }
                var again = world.fight(SNEAK, "zombie", hung ? List.of("give-levitation-10", "wait-190", "hold-2", "wait-" + (40 + falls), "give-levitation-5", "wait-101", "down")
                        : List.of("give-levitation-10", "wait-" + (200 + falls), "give-levitation-5", "wait-101", "down"));
                assertEquals(List.of("took " + Math.floor(y - 3)), again, (hung ? "hung, then" : "afloat, then") + " after falling for " + falls + " ticks they are " + y + " blocks up in the end");
            }
        }
    }

    /** Group C2 and what is given to a creature or taken after one. */
    @Test void whatIsGivenOrLentIsGivenAsTheGameGivesIt() {
        try (var world = quiet()) {
            world.fight(STRIKE, "zombie", List.of("foe:give-glowing-10", "foe:give-glowing-10", "foe:give-glowing-20"));
            assertEquals(List.of("foe:give-glowing-10"), world.refused, "an effect on a creature is not given again unless it would last longer");
            assertEquals(List.of("took 6.0"), world.fight(STRIKE, "zombie", List.of("land")));
            assertEquals(List.of("took 5.0"), world.fight(STRIKE, "slime", List.of("foe:mimic-30", "land")), "a slime lends a higher jump, which is one more block of safe fall");
            assertEquals(List.of(), world.refused);
            assertEquals(List.of("took 6.0"), world.fight(STRIKE, "spider", List.of("foe:mimic-30", "land")), "a spider lends eyes for the dark");
            assertEquals(List.of(), world.refused);
            assertEquals(List.of("took 6.0"), world.fight(STRIKE, "zombie", List.of("foe:mimic-30", "land")));
            assertEquals(List.of("foe:mimic-30"), world.refused, "a zombie has nothing to lend, and nothing is done or paid for");
            world.fight(STRIKE, "slime", List.of("foe:mimic-30", "foe:mimic-30", "foe:mimic-40"));
            assertEquals(List.of("foe:mimic-30"), world.refused, "what is lent is an effect like any other: not given again unless it would last longer");
        }
    }

    /** Group C1: whoever looks from elsewhere is a spectator. */
    @Test void whoeverLooksFromElsewhereIsOutOfTheFightForAsLongAsTheyLook() {
        try (var world = quiet()) {
            assertEquals(List.of("spared, cannot", "cannot", "spared, cannot", "struck, strikes"),
                    world.fight(SNEAK, "zombie", List.of("there:view-10", "look", "aim", "wait-229", "look", "wait-1", "look")), "for what it lasts and the thirty ticks of the eyes' way out and back");
            assertEquals(List.of("spared, cannot", "spared, cannot", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:follow-5", "look", "wait-129", "look", "wait-1", "look")), "going along with a creature is looking from elsewhere");
            assertEquals(List.of("spared, cannot", "struck, strikes"), world.fight(STRIKE, "zombie", List.of("foe:follow-20", "next", "wait-29", "look", "wait-1", "look")), "until thirty ticks after it is no more");
            world.fight(STRIKE, "zombie", List.of("foe:follow-5", "foe:follow-5", "there:view-5", "wait-130", "foe:follow-5"));
            assertEquals(List.of("foe:follow-5", "there:view-5"), world.refused, "and is refused to whoever looks from elsewhere already");
            assertEquals(List.of("spared, cannot", "struck, strikes"), world.fight(SHOOT, "zombie", List.of("shot:follow-20", "wait-49", "look", "wait-1", "look")), "with a shot, until thirty ticks after it has come to rest");
            assertEquals(List.of("spared, cannot", "struck, strikes"), world.fight(SHOOT, "zombie", List.of("shot:follow-2", "wait-49", "look", "wait-1", "look")));

            world.wears(4, "on_sneak tell holder.do-hush-3");
            int had = world.done.size();
            world.fight(SNEAK, "zombie", List.of("sneak"));
            assertEquals(had + 1, world.done.size(), "what they wear answers what they do");
            world.fight(SNEAK, "zombie", List.of("there:view-10", "sneak"));
            assertEquals(had + 1, world.done.size(), "but does nothing while they look from elsewhere");

            world.wears(4, "on_hurt tell holder.do-hush-3");
            had = world.done.size();
            world.fight(SNEAK, "zombie", List.of("struck"));
            assertEquals(had + 1, world.done.size(), "one worn thing answers a blow");
            world.wears(2, "on_hurt tell target.do-follow-5");
            assertEquals(List.of("spared, cannot"), world.fight(SNEAK, "zombie", List.of("struck", "look")), "another that answers first makes them a spectator");
            assertEquals(had + 2, world.done.size(), "and then the first does nothing any more");
        }
    }

    /** Group A: what the plugin refuses is not done here, so it is not paid for or counted. */
    @Test void whatThePluginRefusesIsNotDoneInTheTestWorld() {
        try (var world = quiet()) {
            // What lasts is not done again while it lasts: each is refused the second time and done again once it has run out.
            record Lasting(obtuseloot.abilities.AbilityTrigger on, String act, int ticks) { }
            for (var lasting : List.of(new Lasting(SNEAK, "lantern-10-20", 400), new Lasting(SNEAK, "sky-x-20", 400), new Lasting(SNEAK, "hush-10", 200), new Lasting(SNEAK, "tint-x-10", 200),
                    new Lasting(SNEAK, "reach-3-10", 200), new Lasting(SNEAK, "vantage-4-20", 400), new Lasting(SNEAK, "slide-x-5", 100), new Lasting(SNEAK, "stride-1-10", 200),
                    new Lasting(SNEAK, "far:3:window-6-narrow-5", 105), new Lasting(CLICK, "perch-60", 1200), new Lasting(STRIKE, "foe:slide-x-5", 100), new Lasting(STRIKE, "foe:weight-x-5", 100),
                    new Lasting(STRIKE, "foe:gauge-10", 200), new Lasting(STRIKE, "foe:tether-5-10", 200), new Lasting(STRIKE, "foe:ride-10", 200), new Lasting(STRIKE, "foe:carry-30", 600))) {
                world.fight(lasting.on(), "zombie", List.of(lasting.act(), lasting.act()));
                assertEquals(List.of(lasting.act()), world.refused, lasting.act() + " twice");
                world.fight(lasting.on(), "zombie", List.of(lasting.act(), "wait-" + (lasting.ticks() - 1), lasting.act()));
                assertEquals(List.of(lasting.act()), world.refused, lasting.act() + " a tick before it has run out");
                world.fight(lasting.on(), "zombie", List.of(lasting.act(), "wait-" + lasting.ticks(), lasting.act()));
                assertEquals(List.of(), world.refused, lasting.act() + " once it has run out");
            }
            world.fight(STRIKE, "zombie", List.of("foe:gauge-10", "other:gauge-10", "foe:tether-5-10", "other:tether-5-10", "foe:tether-5-10", "foe:slide-x-5", "other:slide-x-5", "foe:weight-x-5", "other:weight-x-5", "foe:hold-5", "other:hold-5"));
            assertEquals(List.of(), world.refused, "what is one to a creature is done to another at once, and one rope lets the first go");
            world.fight(STRIKE, "zombie", List.of("foe:carry-30", "other:carry-30"));
            assertEquals(List.of("other:carry-30"), world.refused, "shoulders carry one");
            world.fight(SNEAK, "zombie", List.of("far:3:window-6-narrow-5", "far:4:window-6-narrow-5"));
            assertEquals(List.of("far:4:window-6-narrow-5"), world.refused, "one window to a holder, whatever it is behind");
            world.fight(STRIKE, "zombie", List.of("foe:window-6-narrow-20", "next", "foe:window-6-narrow-20"));
            assertEquals(List.of("foe:window-6-narrow-20"), world.refused, "also when what it was behind is gone");

            // What ends early.
            world.fight(STRIKE, "zombie", List.of("foe:carry-30", "hurt", "foe:carry-30"));
            assertEquals(List.of(), world.refused, "a hurt sets down what is carried");
            world.fight(CLICK, "zombie", List.of("perch-60", "hurt", "perch-60"));
            assertEquals(List.of(), world.refused, "and gets them off their seat");
            world.fight(STRIKE, "zombie", List.of("foe:carry-30", "sneak", "foe:carry-30", "sneak", "foe:ride-10", "sneak", "foe:ride-10", "sneak", "on:ON_BLOCK_INSPECT", "perch-60", "sneak", "perch-60"));
            assertEquals(List.of(), world.refused, "so does a sneak, and off what they ride");
            assertEquals(List.of("spared, strikes", "struck, strikes"), world.fight(SNEAK, "zombie", List.of("lantern-10-20", "lure-20", "on:ON_STRIKE", "foe:give-levitation-10", "on:ON_SNEAK", "walk-4", "walk-4", "walk-4", "look", "dies", "look", "lantern-10-20", "recall-4")), "a death ends what was done to them and to what they fought");
            assertEquals(List.of("recall-4"), world.refused, "and nothing from before it is remembered");
            assertEquals(List.of("took 0.0"), world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-300", "give-levitation-10", "dies", "wait-1", "down")), "nor is a landing owed after it");

            // Whoever sits on something, and what sits on them.
            world.fight(STRIKE, "zombie", List.of("foe:ride-10", "push-up-3", "far:6:put-10", "there:view-5", "foe:follow-5", "foe:carry-30", "other:swap", "other:ride-10", "on:ON_JUMP", "hold-5", "soar-5", "on:ON_BLOCK_INSPECT", "camp-5", "perch-60", "wait-200", "push-up-3", "camp-5"));
            assertEquals(List.of("push-up-3", "far:6:put-10", "there:view-5", "foe:follow-5", "foe:carry-30", "other:swap", "other:ride-10", "hold-5", "soar-5", "camp-5", "perch-60"), world.refused,
                    "a rider is not thrown, taken elsewhere, hung up, swapped, given a glide, other eyes or another seat, makes no camp, and a mount is not lifted");
            world.fight(STRIKE, "zombie", List.of("foe:carry-30", "foe:toss-up-3", "foe:swap", "foe:hold-5", "foe:tether-5-10", "foe:ride-10", "other:swap", "push-up-3"));
            assertEquals(List.of("foe:toss-up-3", "foe:swap", "foe:hold-5", "foe:tether-5-10", "foe:ride-10"), world.refused, "what is on the shoulders is not thrown, swapped with, held, tied or ridden; its carrier may still be swapped with another and thrown");
            world.fight(CLICK, "zombie", List.of("walk-4", "walk-4", "walk-4", "perch-60", "push-up-3", "recall-4"));
            assertEquals(List.of("push-up-3", "recall-4"), world.refused, "nor is whoever sits");
            world.fight(CLICK, "zombie", List.of("walk-4", "walk-4", "walk-4", "perch-60", "sneak", "push-up-3", "recall-4"));
            assertEquals(List.of(), world.refused, "until they get up");

            // Each for its own reason.
            world.fight(STRIKE, "zombie", List.of("foe:stride-1-10", "stride-1-10"));
            assertEquals(List.of("foe:stride-1-10"), world.refused, "a higher step is never put on what hunts players");
            for (String big : List.of("spider", "enderman", "slime")) { world.fight(STRIKE, big, List.of("foe:carry-30")); assertEquals(List.of("foe:carry-30"), world.refused, "a " + big + " is more than shoulders take"); }
            world.fight(SNEAK, "zombie", List.of("hold-5"));
            assertEquals(List.of("hold-5"), world.refused, "nobody is hung up from the ground");
            world.fight(SNEAK, "zombie", List.of("give-levitation-10", "hold-5"));
            assertEquals(List.of("hold-5"), world.refused, "nor by a float that has yet to begin");
            world.fight(STRIKE, "zombie", List.of("give-levitation-10", "foe:ride-5", "wait-20", "sneak", "hold-5", "wait-1", "hold-5"));
            assertEquals(List.of("hold-5"), world.refused, "or to lift them out of the saddle they have just left");
            world.fight(JUMP, "zombie", List.of("hold-10", "far:6:put-10", "hold-5"));
            assertEquals(List.of("hold-5"), world.refused, "nor again before its time is up, though they were taken elsewhere meanwhile");
            world.fight(SNEAK, "zombie", List.of("give-levitation-10", "wait-1", "hold-5", "hold-5", "wait-100", "on:ON_JUMP", "hold-5"));
            assertEquals(List.of("hold-5"), world.refused, "one that has begun will do, or a jump; and whoever hangs already is not hung up again");
            assertEquals(List.of("moved 3.0"), world.fight(SNEAK, "zombie", List.of("far:9:push-to-3", "where")), "a throw toward a thing goes as far as it is good for");
            assertEquals(List.of("moved 2.0"), world.fight(SNEAK, "zombie", List.of("far:2:push-to-3", "where")), "and no further than the thing");
            assertEquals(List.of("moved 9.0"), world.fight(SNEAK, "zombie", List.of("far:9:push-over-3", "where")), "one over it is measured by the way there");
            world.fight(SNEAK, "zombie", List.of("soar-5"));
            assertEquals(List.of("soar-5"), world.refused, "nobody glides off the ground");
            world.fight(JUMP, "zombie", List.of("push-up-3", "soar-5", "push-up-3"));
            assertEquals(List.of("push-up-3"), world.refused, "a glider is not thrown out of the glide");

            world.fight(SHOOT, "zombie", List.of("shot:hitch-5", "shot:hitch-5", "shot:follow-5"));
            assertEquals(List.of("shot:hitch-5", "shot:follow-5"), world.refused, "whoever is on a shot is not put on it again, nor given other eyes");
            world.fight(obtuseloot.abilities.AbilityTrigger.ON_PROJECTILE_LAND, "zombie", List.of("shot:hitch-5"));
            assertEquals(List.of("shot:hitch-5"), world.refused, "nor on one that is landing");
            assertEquals(List.of("moved 4.0"), world.fight(SHOOT, "zombie", List.of("shot:hitch-5", "wait-20", "miss", "where")), "they are set down where the shot comes to rest");
            assertEquals(List.of("moved 0.0"), world.fight(SHOOT, "zombie", List.of("wait-20", "miss", "where")), "which moves nobody who is not on it");

            world.fight(SNEAK, "zombie", List.of("recall-4"));
            assertEquals(List.of("recall-4"), world.refused, "nothing is remembered yet");
            assertEquals(List.of("moved 12.0", "moved 0.0", "spared, cannot"), world.fight(SNEAK, "zombie", List.of("walk-4", "walk-4", "walk-4", "where", "recall-4", "where", "look", "recall-4")),
                    "the way back takes them to where they stood, out of reach for an exchange");
            world.fight(SNEAK, "zombie", List.of("walk-4", "walk-4", "walk-4", "recall-3", "recall-4"));
            assertEquals(List.of("recall-4"), world.refused, "and empties the memory");
            assertEquals(List.of("moved 4.0"), world.fight(SNEAK, "zombie", List.of("walk-4", "walk-4", "walk-4", "recall-3", "where")), "three seconds back is one turn back");
            world.fight(SNEAK, "zombie", List.of("walk-0", "walk-0", "walk-0", "recall-4"));
            assertEquals(List.of("recall-4"), world.refused, "whoever stood still has no way back to take");
            world.fight(SNEAK, "zombie", List.of("walk-4", "walk-4", "recall-15"));
            assertEquals(List.of("recall-15"), world.refused, "nor is there one from before what is remembered");

            // Round 24.
            world.fight(SNEAK, "zombie", List.of("ghost-20", "walk-0", "walk-3", "ghost-20", "walk-1", "ghost-20", "ghost-20", "wait-80", "ghost-20"));
            assertEquals(List.of("ghost-20", "ghost-20", "ghost-20"), world.refused, "a ghost needs a way that led four blocks, and goes it, in the two turns it took, before it is sent again");
            world.fight(SNEAK, "zombie", List.of("walk-3", "walk--3", "walk-3", "walk--3", "ghost-20"));
            assertEquals(List.of("ghost-20"), world.refused, "to and fro is no way");
            world.fight(SNEAK, "zombie", List.of("walk-4", "walk-0", "walk-0", "ghost-5", "ghost-10"));
            assertEquals(List.of("ghost-5"), world.refused, "and the way has to lie within the seconds asked for");
            assertEquals(List.of("moved 4.0"), world.fight(SNEAK, "zombie", List.of("walk-4", "ghost-20", "where")), "it takes nobody along");
            world.fight(CLICK, "zombie", List.of("model-32-20", "model-16-10", "wait-400", "model-16-10"));
            assertEquals(List.of("model-16-10"), world.refused, "one model of the land at a time");
            world.fight(CLICK, "zombie", List.of("ruins-8-30", "broke", "ruins-8-30", "ruins-8-30", "wait-600", "ruins-8-30", "wait-600", "walk-9", "ruins-8-30"));
            assertEquals(List.of("ruins-8-30", "ruins-8-30", "ruins-8-30"), world.refused, "images need something the holder broke, near by, and stand once at a time");

            world.fight(SNEAK, "zombie", List.of("window-12-wide-5", "far:20:window-3-narrow-5", "far:6:window-3-narrow-5"));
            assertEquals(List.of("window-12-wide-5", "far:20:window-3-narrow-5"), world.refused, "a window needs a wall: none before a level look, and the ground behind a thing only where the line reaches it");
            world.fight(SNEAK, "zombie", List.of("far:20:window-3-wide-5"));
            assertEquals(List.of(), world.refused, "the wide one has the ground under its line at once");
            world.fight(STRIKE, "zombie", List.of("foe:window-3-narrow-5", "foe:window-4-narrow-5"));
            assertEquals(List.of("foe:window-3-narrow-5"), world.refused, "behind a creature the line starts from the middle of its body");
            world.fight(STRIKE, "enderman", List.of("foe:window-12-narrow-5", "foe:window-5-wide-5", "foe:window-6-wide-5"));
            assertEquals(List.of("foe:window-12-narrow-5", "foe:window-5-wide-5"), world.refused, "which for a tall one is nearly level with their eyes");
            for (var up : List.of(SHOOT, obtuseloot.abilities.AbilityTrigger.ON_PROJECTILE_APEX)) { world.fight(up, "zombie", List.of("shot:window-12-wide-5")); assertEquals(List.of("shot:window-12-wide-5"), world.refused, "and behind a shot in the air there is only sky"); }
        }
    }

    /**
     * One ability opens one bench and pays for one, in the test world as in the plugin (2026-12-28). The first mirror
     * of that rule asked by the act's name, which is another here than on a server, and so never held; nothing drove
     * the test world with such an ability, so nothing noticed.
     */
    @Test void oneAbilityDoesOneBenchAndPaysForOneInTheTestWorldToo() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION)) {
            world.run(1);
            long one = world.restsAfterClick("on_block_inspect tell holder.do-bench-loom");
            assertTrue(one > 0, "a bench is done on a click, and paid for");
            assertEquals(one, world.restsAfterClick("on_block_inspect tell holder.do-bench-stonecutter + holder.do-bench-loom"), "a second in the same ability is left undone and unpaid");
            long push = world.restsAfterClick("on_block_inspect tell holder.do-push-up-3");
            assertTrue(world.restsAfterClick("on_block_inspect tell holder.do-push-up-3 + holder.do-push-up-3") > push, "which is not so for an act a body can have two of");
        }
    }

    /** The test world notes the parts behind each use as the plugin does: what led by the parts that told of it, what was done by the parts that did it. */
    @Test void theTestWorldKnowsThePartsBehindEveryUse() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.living(1).withDeeds(), ModeledWorld.Heredity.SELECTION)) {
            world.everyStarterHelps();
            world.run(800);
            assertTrue(world.countsAtOnce("on_entity_inspect tell holder.time + target.do-toss-up-3", true));
            var uses = world.usesByParts();
            for (String way : List.of("led modeled", "done modeled", "done proof")) assertTrue(uses.getOrDefault(way + " by parts", 0) > 0, way + " came up: " + uses);
            // An ability that did only what is not shown to help was once paid for the helpful act it might have done.
            for (String none : List.of("led modeled", "done modeled", "done proof")) assertEquals(0, uses.getOrDefault(none + " by nothing known", 0), none + " " + uses);
        }
    }

    /**
     * The control with random parents must not learn from use by the back door: what is of use is passed on unchanged
     * since 2026-12-31, and a parent is drawn evenly by noting a use of it.
     */
    @Test void aParentDrawnEvenlyIsNotKnownToHaveBeenOfUse() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.living(1).withDeeds(), ModeledWorld.Heredity.SELECTION, new ModeledWorld.Given(new double[] {0}, new double[] {6.5}))) {
            world.run(200);
            assertTrue(world.evenDrawsKnowNothingOfUse(200));
            world.run(600);
            assertEquals(1, world.evenDrawsLeanTowardUse(400), .15, "what others wear is in its draw by lot, of use or not");
        }
    }

    /** By its own count a world with random parents would copy others' abilities far less often (2026-12-31). */
    @Test void randomParentsHaveAsManyAbilitiesOfOthersInTheDrawAsTheSelection() {
        var terms = ModeledWorld.Terms.living(1).withDeeds();
        double[] own = run(terms, ModeledWorld.Heredity.SELECTION, ModeledWorld.Given.NOTHING, 3000).given().nearby();
        double[] random = run(terms, ModeledWorld.Heredity.NEUTRAL, new ModeledWorld.Given(new double[] {.02}, own), 3000).given().nearby();
        assertTrue(own[5] > 3, "some are of use by then: " + own[5]);
        for (int i = 2; i < 6; i++) assertEquals(own[i], random[i], 1 + own[i] / 10, "turns from " + i * 500);
    }

    /**
     * A click that fed an animal or turned a switch asked for that, here as on a server (2026-12-31): what is done only
     * when asked for is not done on it and costs nothing. What may be done on any occasion is done on that one too.
     */
    @Test void aClickTheGameHadAUseForAsksNothingOfTheItemInTheTestWorldToo() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.living(1).withDeeds(), ModeledWorld.Heredity.SELECTION)) {
            world.run(1);
            for (boolean creature : new boolean[] {false, true}) {
                String on = creature ? "on_entity_inspect" : "on_block_inspect";
                assertEquals(0, world.restsAfterUse(on + " tell holder.do-bench-loom", creature), "the click was for the " + (creature ? "animal" : "switch"));
                assertTrue(world.restsAfterUse(on + " tell holder.do-push-up-3", creature) > 0, "and this needs no asking");
                assertFalse(world.countsAtOnce(on + " tell holder.do-push-up-4", creature), "but nobody asked for it, so it does not count at once");
                assertFalse(world.countsAtOnce(on + " tell target.do-push-over-3", creature), "nor for a leap over the clicked thing");
            }
            assertTrue(world.countsAtOnce("on_entity_inspect tell target.do-toss-up-3", true), "what is done to the clicked animal was asked for by the click on it");
            for (String program : List.of("on_block_inspect tell holder.do-push-up-4", "on_block_inspect tell holder.do-bench-loom"))
                assertTrue(world.restsAfterClick(program) > 0, "the click after it is a free one again");
        }
    }

    /**
     * A dot on the holder's own locator bar shows the way as words do (2026-12-28): the holder sets out for what they
     * want when their item puts it on the bar, as when it says where the thing is, and not when it only strews flowers
     * about it or lets them see through what is behind it.
     */
    @Test void aDotOnTheLocatorBarShowsTheWayAsWordsDo() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION)) {
            world.run(1);
            for (int slot = 0; slot < 6; slot++) world.wears(slot, "on_hurt tell holder.do-show-flame-spiral");
            assertTrue(world.led("on_world_scan tell holder/near:KIND[]:8.where"), "told where it is");
            assertTrue(world.led("on_world_scan tell holder/near:KIND[]:8.do-beacon-red-30"), "shown on the bar");
            assertFalse(world.led("on_world_scan tell holder/near:KIND[]:8.do-strew-poppy"), "flowers about it are no way to it");
            assertFalse(world.led("on_world_scan tell holder/near:KIND[]:8.do-window-6-wide-5"), "nor is seeing through what is behind it, here");
            assertFalse(world.led("on_world_scan tell holder/near:KIND[]:2.do-beacon-red-30"), "what the item does not find is not on the bar");
        }
    }

    /** The owner's rule of 2026-12-26: against items made by hand, finding and safety both count. */
    @Test void againstTheKitFindingAndSafetyBothCount() {
        // Trips led and health lost in the last third, for four seeds.
        var kit = results(new double[] {6.0, 6.2, 5.8, 6.1}, new double[] {112, 113, 111, 112});
        assertTrue(OpenEndedness.against(results(new double[] {4.9, 5.0, 4.7, 4.8}, new double[] {75, 73, 76, 74}), kit).startsWith("not behind (finding behind, safety ahead)"));
        assertTrue(OpenEndedness.against(results(new double[] {4.9, 5.0, 4.7, 4.8}, new double[] {112, 114, 110, 112}), kit).startsWith("**behind** (finding behind, safety level)"));
        assertTrue(OpenEndedness.against(results(new double[] {6.1, 6.1, 5.9, 6.0}, new double[] {130, 131, 129, 131}), kit).startsWith("**behind** (finding level, safety behind)"));
        assertTrue(OpenEndedness.against(results(new double[] {6.1, 6.1, 5.9, 6.0}, new double[] {75, 73, 76, 74}), kit).startsWith("ahead (finding level, safety ahead)"));
        assertTrue(OpenEndedness.against(results(new double[] {7.1, 7.3, 6.9, 7.2}, new double[] {130, 131, 129, 131}), kit).startsWith("not behind (finding ahead, safety behind)"));
        assertTrue(OpenEndedness.against(results(new double[] {6.1, 6.1, 5.9, 6.0}, new double[] {112, 114, 110, 112}), kit).startsWith("not behind. "));
        // Where nothing takes health the word goes by finding alone, as before.
        var plain = results(new double[] {6.0, 6.2, 5.8, 6.1}, new double[4]);
        assertTrue(OpenEndedness.against(results(new double[] {4.9, 5.0, 4.7, 4.8}, new double[4]), plain).startsWith("**behind**"));
        assertTrue(OpenEndedness.against(results(new double[] {7.1, 7.3, 6.9, 7.2}, new double[4]), plain).startsWith("ahead"));
    }
    private static List<OpenEndedness.Result> results(double[] led, double[] harm) {
        var results = new ArrayList<OpenEndedness.Result>();
        for (int seed = 0; seed < led.length; seed++) {
            double[] cells = new double[19];
            cells[1] = led[seed]; cells[15] = harm[seed];
            var third = OpenEndedness.Third.of(cells);
            results.add(new OpenEndedness.Result(List.of(third, third, third)));
        }
        return results;
    }

    @Test @EnabledIfSystemProperty(named = "obtuseloot.experiments", matches = "true")
    void measureOpenEndedEvolution() throws Exception {
        Path out = Files.createDirectories(Path.of("target", "open-ended-evolution"));
        List<Row> rows = new ArrayList<>();
        String earlier = System.getProperty("obtuseloot.rows", "");
        if (!earlier.isEmpty()) {
            try (var files = Files.walk(Path.of(earlier))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".csv")).sorted().toList()) Files.readAllLines(file).stream().skip(1).map(Row::of).forEach(rows::add);
            }
        } else {
            int turns = Integer.getInteger("obtuseloot.turns", 96_000), seeds = Integer.getInteger("obtuseloot.seeds", 4);
            long first = Long.getLong("obtuseloot.firstSeed", 1001);
            var worlds = List.of(System.getProperty("obtuseloot.world", "changing,living,steady").split(","));
            run(worlds, turns, first, seeds, rows);
            List<String> numbers = new ArrayList<>(List.of(Row.HEAD));
            rows.forEach(row -> numbers.add(row.toString()));
            Files.write(out.resolve(String.join("-", worlds) + "-" + turns + "-turns-seeds-from-" + first + ".csv"), numbers);
        }
        var report = report(rows);
        Files.write(out.resolve("verdict.md"), report);
        report.forEach(System.out::println);
    }

    private static void run(List<String> worlds, int turns, long first, int seeds, List<Row> rows) throws Exception {
        String classes = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        try (var jobs = java.util.concurrent.Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())) {
            var running = new ArrayList<java.util.concurrent.Future<List<Row>>>();
            for (String world : worlds) for (long seed = first; seed < first + seeds; seed++) {
                String own = Long.toString(seed);
                running.add(jobs.submit(() -> {
                    var process = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Xmx2500m", "-XX:+UseSerialGC", "-cp", classes,
                            OpenEndedEvolutionTest.class.getName(), world, "" + turns, own).redirectError(ProcessBuilder.Redirect.INHERIT).start();
                    var done = process.inputReader().lines().filter(line -> line.startsWith("row ")).map(line -> Row.of(line.substring(4))).toList();
                    assertEquals(0, process.waitFor(), world + " " + own);
                    return done;
                }));
            }
            for (var job : running) rows.addAll(job.get());
        }
    }

    private static List<String> report(List<Row> rows) {
        List<String> report = new ArrayList<>();
        for (String world : new java.util.TreeSet<>(rows.stream().map(Row::world).toList())) {
            var here = rows.stream().filter(row -> row.world().equals(world)).toList();
            java.util.function.Function<ModeledWorld.Heredity, List<OpenEndedness.Result>> of = arm -> here.stream().filter(row -> row.arm() == arm)
                    .collect(java.util.stream.Collectors.groupingBy(Row::seed, java.util.TreeMap::new, java.util.stream.Collectors.mapping(Row::value, java.util.stream.Collectors.toList())))
                    .values().stream().map(OpenEndedness.Result::new).toList();
            var seeds = here.stream().map(Row::seed).distinct().sorted().toList();
            report.add("## " + world + ", " + here.getFirst().turns() + " turns, " + seeds.size() + " seeds from " + seeds.getFirst() + " to " + seeds.getLast());
            if (of.apply(ModeledWorld.Heredity.REDRAWN).isEmpty()) {
                // A long run of two arms only: it is there for one question, whether new kinds of ability keep coming.
                var verdict = OpenEndedness.keepsComing(of.apply(ModeledWorld.Heredity.SELECTION), of.apply(ModeledWorld.Heredity.NEUTRAL));
                report.addAll(List.of("", "| selection | Result | Measured |", "| --- | --- | --- |", "| " + verdict.criterion() + " | " + (verdict.passed() ? "passed" : "**failed**") + " | " + verdict.measured() + " |", ""));
                continue;
            }
            var all = new OpenEndedness.Arms(of.apply(ModeledWorld.Heredity.SELECTION), of.apply(ModeledWorld.Heredity.NEUTRAL), of.apply(ModeledWorld.Heredity.REDRAWN), of.apply(ModeledWorld.Heredity.FROZEN));
            for (var arm : List.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.UNAIDED)) {
                report.addAll(List.of("", "| " + arm.name().toLowerCase(Locale.ROOT) + " | Result | Measured |", "| --- | --- | --- |"));
                for (var verdict : OpenEndedness.judge(of.apply(arm), all, !world.startsWith("steady"), world.endsWith("-doing"))) report.add("| " + verdict.criterion() + " | " + (verdict.passed() ? "passed" : "**failed**") + " | " + verdict.measured() + " |");
            }
            // None of these can grow without end. If one of them still grows here, row 5 does not tell them from what can.
            report.addAll(List.of("", "| For comparison | Rows 1 to 4 passed | Trips led | Still grows |", "| --- | --- | --- | --- |"));
            for (var arm : List.of(ModeledWorld.Heredity.FROZEN, ModeledWorld.Heredity.SMALL, ModeledWorld.Heredity.TRACKER, ModeledWorld.Heredity.KIT, ModeledWorld.Heredity.NEUTRAL, ModeledWorld.Heredity.REDRAWN)) {
                var own = of.apply(arm);
                report.add("| " + arm.name().toLowerCase(Locale.ROOT) + " | " + OpenEndedness.judge(own, all, !world.startsWith("steady")).stream().limit(4).filter(OpenEndedness.Verdict::passed).map(verdict -> verdict.criterion().substring(0, 1)).toList()
                        + " | " + String.format(Locale.ROOT, "%.2f", OpenEndedness.mean(own).get(2).led()) + " | " + (OpenEndedness.grows(own) ? "**yes**" : "no") + ": " + OpenEndedness.growth(own) + " |");
            }
            // The owner's other condition: not behind items made by hand for this world. Told beside the rows, as before.
            var kit = of.apply(ModeledWorld.Heredity.KIT);
            if (!kit.isEmpty()) for (var arm : List.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.UNAIDED)) if (of.apply(arm).size() == kit.size())
                report.addAll(List.of("", "Against the hand-made kit, " + arm.name().toLowerCase(Locale.ROOT) + ": " + OpenEndedness.against(of.apply(arm), kit)
                        + " (this arm less the kit, seed by seed in the last third, for each player in 1,000 turns; finding and safety both count, as the owner decided on 2026-12-26: behind in one and not ahead in the other is behind; more than twice the error from zero is clear)."));
            report.add("");
        }
        return report;
    }
}
