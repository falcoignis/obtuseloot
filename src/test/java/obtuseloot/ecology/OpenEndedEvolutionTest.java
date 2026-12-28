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
        ModeledWorld selection = run(terms, ModeledWorld.Heredity.SELECTION, new double[0], 3000), again = run(terms, ModeledWorld.Heredity.SELECTION, new double[0], 3000);
        assertEquals(selection.credits, again.credits, "the same seed replays the same history");
        int own = selection.credits.size(), random = run(terms, ModeledWorld.Heredity.NEUTRAL, selection.foundersByTime(), 3000).credits.size();
        assertTrue(own > 2 * random, own + " against " + random);
    }
    private static ModeledWorld run(ModeledWorld.Terms terms, ModeledWorld.Heredity arm, double[] founders, int turns) {
        try (var world = new ModeledWorld(terms, arm, founders)) { world.run(turns); return world; }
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
        double[] founders = new double[0];
        for (var arm : ARMS) {
            if (only != null && !only.contains(arm.name())) continue;
            var world = run(terms, arm, founders, turns);
            if (arm == ModeledWorld.Heredity.SELECTION) founders = world.foundersByTime();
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
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION, new double[0])) {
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

    /**
     * One ability opens one bench and pays for one, in the test world as in the plugin (2026-12-28). The first mirror
     * of that rule asked by the act's name, which is another here than on a server, and so never held; nothing drove
     * the test world with such an ability, so nothing noticed.
     */
    @Test void oneAbilityDoesOneBenchAndPaysForOneInTheTestWorldToo() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION, new double[0])) {
            world.run(1);
            long one = world.restsAfterClick("on_block_inspect tell holder.do-bench-loom");
            assertTrue(one > 0, "a bench is done on a click, and paid for");
            assertEquals(one, world.restsAfterClick("on_block_inspect tell holder.do-bench-stonecutter + holder.do-bench-loom"), "a second in the same ability is left undone and unpaid");
            long push = world.restsAfterClick("on_block_inspect tell holder.do-push-up-3");
            assertTrue(world.restsAfterClick("on_block_inspect tell holder.do-push-up-3 + holder.do-push-up-3") > push, "which is not so for an act a body can have two of");
        }
    }

    /**
     * A dot on the holder's own locator bar shows the way as words do (2026-12-28): the holder sets out for what they
     * want when their item puts it on the bar, as when it says where the thing is, and not when it only strews flowers
     * about it or lets them see through what is behind it.
     */
    @Test void aDotOnTheLocatorBarShowsTheWayAsWordsDo() {
        try (var world = new ModeledWorld(ModeledWorld.Terms.changing(1).withDeeds(), ModeledWorld.Heredity.SELECTION, new double[0])) {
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
