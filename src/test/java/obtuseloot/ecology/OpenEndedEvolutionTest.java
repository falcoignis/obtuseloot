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
        ModeledWorld selection = run(terms, ModeledWorld.Heredity.SELECTION, null, 3000), again = run(terms, ModeledWorld.Heredity.SELECTION, null, 3000);
        assertEquals(selection.credits, again.credits, "the same seed replays the same history");
        int own = selection.credits.size(), random = run(terms, ModeledWorld.Heredity.NEUTRAL, selection, 3000).credits.size();
        assertTrue(own > 2 * random, own + " against " + random);
    }
    private static ModeledWorld run(ModeledWorld.Terms terms, ModeledWorld.Heredity arm, ModeledWorld selection, int turns) {
        try (var world = new ModeledWorld(terms, arm, selection == null ? new double[0] : selection.foundersByTime())) { world.run(turns); return world; }
    }

    /** One seed of one world, judged at half its length and at its full length. */
    private record Row(String world, int turns, ModeledWorld.Heredity arm, long seed, int third, OpenEndedness.Third value) {
        static final String HEAD = "world,turns,arm,seed,third,wants_met,trips_led,acted_per_item_life,abilities_in_100,kinds_in_100,kinds_served,new_designs,working_parts,families_born,families_lost,newcomers";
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
    /** Runs every arm with one seed, in a process of its own: worlds in one process would influence each other. */
    public static void main(String[] args) {
        String name = args[0];
        int turns = Integer.parseInt(args[1]);
        long seed = Long.parseLong(args[2]);
        var terms = switch (name) {
            case "steady" -> ModeledWorld.Terms.steady(seed);
            case "sparse" -> ModeledWorld.Terms.sparse(seed);
            case "changing" -> ModeledWorld.Terms.changing(seed);
            case "village" -> ModeledWorld.Terms.village(seed, 2);
            case "village10" -> ModeledWorld.Terms.village(seed, 10);
            default -> throw new IllegalArgumentException(name);
        };
        ModeledWorld selection = null;
        for (var arm : List.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.NEUTRAL, ModeledWorld.Heredity.REDRAWN, ModeledWorld.Heredity.UNAIDED, ModeledWorld.Heredity.TRACKER)) {
            var world = run(terms, arm, selection, turns);
            if (arm == ModeledWorld.Heredity.SELECTION) selection = world;
            for (int length : List.of(turns / 2, turns)) {
                var thirds = OpenEndedness.measure(world, length).thirds();
                for (int i = 0; i < 3; i++) System.out.println("row " + new Row(name, length, arm, seed, i + 1, thirds.get(i)));
            }
        }
    }

    /** Writes every number and the computed verdict to target/open-ended-evolution; it asserts nothing about them. */
    @Test @EnabledIfSystemProperty(named = "obtuseloot.experiments", matches = "true")
    void measureOpenEndedEvolution() throws Exception {
        int turns = Integer.getInteger("obtuseloot.turns", 48_000), seeds = Integer.getInteger("obtuseloot.seeds", 6);
        long first = Long.getLong("obtuseloot.firstSeed", 301);
        var worlds = List.of(System.getProperty("obtuseloot.world", "sparse,steady,changing").split(","));
        String classes = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        List<Row> rows = new ArrayList<>();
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
        List<String> report = new ArrayList<>();
        for (String world : worlds) for (int length : List.of(turns / 2, turns)) {
            java.util.function.Function<ModeledWorld.Heredity, List<OpenEndedness.Result>> of = arm -> rows.stream()
                    .filter(row -> row.world().equals(world) && row.turns() == length && row.arm() == arm)
                    .collect(java.util.stream.Collectors.groupingBy(Row::seed, java.util.TreeMap::new, java.util.stream.Collectors.mapping(Row::value, java.util.stream.Collectors.toList())))
                    .values().stream().map(OpenEndedness.Result::new).toList();
            report.add("## " + world + ", " + length + " turns, seeds " + first + " to " + (first + seeds - 1));
            for (var arm : List.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.UNAIDED, ModeledWorld.Heredity.TRACKER)) {
                report.add("");
                report.add("| " + arm.name().toLowerCase(Locale.ROOT) + " | Result | Measured |");
                report.add("| --- | --- | --- |");
                for (var verdict : OpenEndedness.judge(of.apply(arm), arm == ModeledWorld.Heredity.UNAIDED ? of.apply(ModeledWorld.Heredity.SELECTION) : of.apply(arm), of.apply(ModeledWorld.Heredity.NEUTRAL), of.apply(ModeledWorld.Heredity.REDRAWN), !world.equals("steady")))
                    report.add("| " + verdict.criterion() + " | " + (verdict.passed() ? "passed" : "**failed**") + " | " + verdict.measured() + " |");
            }
            // The table itself is tested twice: a tracker has to fail row 5, and random breeding, compared with the random
            // breeding of the next seed, has to fail all but perhaps one.
            var random = of.apply(ModeledWorld.Heredity.NEUTRAL);
            var others = new ArrayList<>(random);
            java.util.Collections.rotate(others, -1);
            report.add("");
            report.add("Random breeding against random breeding passes: " + OpenEndedness.judge(random, random, others, of.apply(ModeledWorld.Heredity.REDRAWN), !world.equals("steady")).stream()
                    .filter(OpenEndedness.Verdict::passed).map(OpenEndedness.Verdict::criterion).toList());
            report.add("");
        }
        List<String> numbers = new ArrayList<>(List.of(Row.HEAD));
        rows.forEach(row -> numbers.add(row.toString()));
        Path out = Files.createDirectories(Path.of("target", "open-ended-evolution"));
        String file = String.join("-", worlds) + "-" + turns + "-turns-seeds-from-" + first;
        Files.write(out.resolve(file + ".csv"), numbers);
        Files.write(out.resolve(file + ".md"), report);
        report.forEach(System.out::println);
    }
}
