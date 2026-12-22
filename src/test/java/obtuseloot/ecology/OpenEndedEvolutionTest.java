package obtuseloot.ecology;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Whether evolution keeps producing something new that is of use, compared with the same births without selection.
 * The expectations were registered in docs/open-ended-evolution.md before the first run.
 */
class OpenEndedEvolutionTest {
    /** A quick guard for every build, on one seed. It keeps the mechanism working; it is no evidence of open-endedness. */
    @Test void breedingFromWhatHoldersActedOnBeatsBreedingAtRandom() {
        var terms = ModeledWorld.Terms.changing(1);
        var credits = java.util.stream.Stream.of(ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.NEUTRAL, ModeledWorld.Heredity.SELECTION).map(arm -> {
            try (var world = new ModeledWorld(terms, arm)) { world.run(3000); return world.credits; }
        }).toList();
        assertEquals(credits.get(0), credits.get(2), "the same seed replays the same history");
        assertTrue(credits.get(0).size() > 2 * credits.get(1).size(), credits.get(0).size() + " against " + credits.get(1).size());
    }

    /** One kind of world. Writes every number and the computed verdict to target/open-ended-evolution; it asserts nothing. */
    @Test @EnabledIfSystemProperty(named = "obtuseloot.experiments", matches = "true")
    void measureOpenEndedEvolution() throws Exception {
        int turns = Integer.getInteger("obtuseloot.turns", 12_000), seeds = Integer.getInteger("obtuseloot.seeds", 6);
        String name = System.getProperty("obtuseloot.world", "changing");
        long first = Long.getLong("obtuseloot.firstSeed", 101);
        var arms = List.of(ModeledWorld.Heredity.NEUTRAL, ModeledWorld.Heredity.SELECTION, ModeledWorld.Heredity.UNAIDED, ModeledWorld.Heredity.REDRAWN);
        record Run(ModeledWorld.Heredity arm, long seed, OpenEndedness.Result result, List<String> useful) { }
        var runs = LongStream.range(first, first + seeds).boxed().flatMap(seed -> {
            var terms = switch (name) {
                case "steady" -> ModeledWorld.Terms.steady(seed); case "sparse" -> ModeledWorld.Terms.sparse(seed);
                case "changing" -> ModeledWorld.Terms.changing(seed); default -> throw new IllegalArgumentException(name); };
            var done = new ArrayList<Run>();
            double threshold = 0;
            for (var arm : arms) {
                ModeledWorld world;
                try (var modeled = world = new ModeledWorld(terms, arm)) { modeled.run(turns); }
                if (arm == ModeledWorld.Heredity.NEUTRAL) threshold = OpenEndedness.percentile(OpenEndedness.measure(world, 0).activities(), 0.95);
                var result = OpenEndedness.measure(world, threshold);
                done.add(new Run(arm, seed, result, result.usefulSince().entrySet().stream()
                        .map(entry -> entry.getValue() + "\t" + world.programs.getOrDefault(entry.getKey(), entry.getKey())).toList()));
            }
            return done.stream();
        }).toList();

        List<String> numbers = new ArrayList<>(), abilities = new ArrayList<>(), report = new ArrayList<>();
        numbers.add("world,turns,arm,seed,third,diversity,useful_per_1000,families_born,families_lost,new_niches,niches,credits_per_item_turn,sense_size");
        abilities.add("arm\tseed\tturn\tability");
        report.add("## " + name + ", " + turns + " turns, seeds " + first + " to " + (first + seeds - 1));
        for (var arm : arms) {
            var own = runs.stream().filter(run -> run.arm() == arm).toList();
            for (var run : own) {
                for (int i = 0; i < 3; i++) {
                    var third = run.result().thirds().get(i);
                    numbers.add(String.format(Locale.ROOT, "%s,%d,%s,%d,%d,%.2f,%.2f,%.0f,%.0f,%.0f,%.2f,%.6f,%.2f", name, turns, arm.name().toLowerCase(Locale.ROOT), run.seed(), i + 1,
                            third.diversity(), third.useful(), third.familiesBorn(), third.familiesLost(), third.newNiches(), third.niches(), third.creditsPerItemTurn(), third.size()));
                }
                run.useful().forEach(line -> abilities.add(arm.name().toLowerCase(Locale.ROOT) + "\t" + run.seed() + "\t" + line));
            }
            if (arm == ModeledWorld.Heredity.NEUTRAL) continue;
            report.add("");
            report.add("| " + arm.name().toLowerCase(Locale.ROOT) + " | Result | Measured |");
            report.add("| --- | --- | --- |");
            for (var verdict : OpenEndedness.judge(own.stream().map(Run::result).toList(), runs.stream().filter(run -> run.arm() == ModeledWorld.Heredity.NEUTRAL).map(Run::result).toList()))
                report.add("| " + verdict.criterion() + " | " + (verdict.passed() ? "passed" : "**failed**") + " | " + verdict.measured() + " |");
        }
        Path out = Files.createDirectories(Path.of("target", "open-ended-evolution"));
        Files.write(out.resolve(name + "-" + turns + ".csv"), numbers);
        Files.write(out.resolve(name + "-" + turns + "-abilities.tsv"), abilities);
        Files.write(out.resolve(name + "-" + turns + ".md"), report);
        report.forEach(System.out::println);
    }
}
