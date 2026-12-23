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

    /** One seed of one world, judged at half its length and at its full length. */
    private record Row(String world, int turns, ModeledWorld.Heredity arm, long seed, int third, OpenEndedness.Third value) {
        static final String HEAD = "world,turns,arm,seed,third,wants_met,trips_led,acted_per_item_life,abilities_in_100,kinds_in_100,kinds_served,new_ways,new_ways_at_equal_trips,working_parts,families_born,families_lost,newcomers";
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
    /** Runs every arm with one seed, in a process of its own: worlds in one process would influence each other. */
    public static void main(String[] args) {
        String name = args[0];
        int turns = Integer.parseInt(args[1]);
        long seed = Long.parseLong(args[2]);
        var terms = switch (name) {
            case "steady" -> ModeledWorld.Terms.steady(seed);
            case "sparse" -> ModeledWorld.Terms.sparse(seed);
            case "changing" -> ModeledWorld.Terms.changing(seed);
            case "living" -> ModeledWorld.Terms.living(seed);
            case "village" -> ModeledWorld.Terms.village(seed, 2);
            case "village10" -> ModeledWorld.Terms.village(seed, 10);
            default -> throw new IllegalArgumentException(name);
        };
        double[] founders = new double[0];
        for (var arm : ARMS) {
            var world = run(terms, arm, founders, turns);
            if (arm == ModeledWorld.Heredity.SELECTION) founders = world.foundersByTime();
            for (int length : List.of(turns / 2, turns)) {
                var thirds = OpenEndedness.measure(world, length).thirds();
                for (int i = 0; i < 3; i++) System.out.println("row " + new Row(name, length, arm, seed, i + 1, thirds.get(i)));
            }
        }
    }

    /**
     * Writes every number and the computed verdict to target/open-ended-evolution; it asserts nothing about them. With
     * {@code obtuseloot.rows} it runs nothing and judges the numbers that earlier runs wrote below that directory.
     */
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

    /** The registered length is the longest one; half of it is shown to compare. */
    private static List<String> report(List<Row> rows) {
        List<String> report = new ArrayList<>();
        for (String world : new java.util.TreeSet<>(rows.stream().map(Row::world).toList())) for (int length : new java.util.TreeSet<>(rows.stream().filter(row -> row.world().equals(world)).map(Row::turns).toList()).descendingSet()) {
            var here = rows.stream().filter(row -> row.world().equals(world) && row.turns() == length).toList();
            java.util.function.Function<ModeledWorld.Heredity, List<OpenEndedness.Result>> of = arm -> here.stream().filter(row -> row.arm() == arm)
                    .collect(java.util.stream.Collectors.groupingBy(Row::seed, java.util.TreeMap::new, java.util.stream.Collectors.mapping(Row::value, java.util.stream.Collectors.toList())))
                    .values().stream().map(OpenEndedness.Result::new).toList();
            var seeds = here.stream().map(Row::seed).distinct().sorted().toList();
            report.add("## " + world + ", " + length + " turns, " + seeds.size() + " seeds from " + seeds.getFirst() + " to " + seeds.getLast());
            boolean changing = !world.equals("steady");
            var all = new OpenEndedness.Arms(of.apply(ModeledWorld.Heredity.SELECTION), of.apply(ModeledWorld.Heredity.NEUTRAL), of.apply(ModeledWorld.Heredity.REDRAWN), of.apply(ModeledWorld.Heredity.SMALL));
            for (var arm : List.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.UNAIDED)) {
                report.addAll(List.of("", "| " + arm.name().toLowerCase(Locale.ROOT) + " | Result | Measured |", "| --- | --- | --- |"));
                for (var verdict : OpenEndedness.judge(of.apply(arm), all, changing)) report.add("| " + verdict.criterion() + " | " + (verdict.passed() ? "passed" : "**failed**") + " | " + verdict.measured() + " |");
            }
            // The table itself is tested too. Everything here is closed or has no selection, so all of it has to fail row 5.
            // An arm that would be compared with itself is compared with its own next seed.
            for (var arm : List.of(ModeledWorld.Heredity.TRACKER, ModeledWorld.Heredity.KIT, ModeledWorld.Heredity.TINY, ModeledWorld.Heredity.SMALL, ModeledWorld.Heredity.NEUTRAL, ModeledWorld.Heredity.REDRAWN)) {
                java.util.function.BiFunction<ModeledWorld.Heredity, List<OpenEndedness.Result>, List<OpenEndedness.Result>> other = (own, results) -> {
                    var turned = new ArrayList<>(results);
                    if (own == arm) java.util.Collections.rotate(turned, -1);
                    return turned;
                };
                var verdicts = OpenEndedness.judge(of.apply(arm), new OpenEndedness.Arms(all.aided(), other.apply(ModeledWorld.Heredity.NEUTRAL, all.neutral()), other.apply(ModeledWorld.Heredity.REDRAWN, all.redrawn()),
                        other.apply(ModeledWorld.Heredity.SMALL, all.small())), changing);
                report.addAll(List.of("", "**" + arm.name().toLowerCase(Locale.ROOT) + "** passes " + verdicts.stream().filter(OpenEndedness.Verdict::passed).map(verdict -> verdict.criterion().substring(0, 1)).toList()
                        + "; row 5 " + (verdicts.getLast().passed() ? "**passed, so the table proves nothing**" : "failed as it must") + ": " + verdicts.getLast().measured()));
            }
            report.add("");
        }
        return report;
    }
}
