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
