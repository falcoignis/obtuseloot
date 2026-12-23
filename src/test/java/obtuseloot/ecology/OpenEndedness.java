package obtuseloot.ecology;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * What a run says about evolution, per third. An ability counts only for trips it caused: the player had not noticed the
 * thing, was told where it is, went there and used it. An act that merely agrees with a report is coincidence and counts
 * for nothing here, though a server cannot tell the two apart and credits both.
 */
final class OpenEndedness {
    /** An ability works once it caused this many trips, and is a family once this many items carry it at the same time. */
    static final int WORKS = 5, FAMILY = 5;
    private static final int STEP = 10;

    /**
     * {@code abilities} and {@code kinds} are effective numbers (the exponential of Shannon entropy) of the abilities that
     * caused trips and of the kinds of thing these went to. {@code working} counts abilities changed by mutation that
     * began to work, {@code uses} those among them that serve a set of kinds no working ability served before.
     */
    record Third(double met, double led, double acted, double abilities, double kinds, double working, double uses,
                 double born, double lost, double newcomers) { }
    record Result(List<Third> thirds) { }

    /** The first {@code turns} turns of the run; a shorter run with the same seed has the same history. */
    static Result measure(ModeledWorld world, int turns) {
        var founders = world.births.stream().filter(birth -> birth.parent() < 0).flatMap(birth -> birth.abilities().stream()).collect(Collectors.toSet());
        double[][] value = new double[10][3];
        List<Map<String, Integer>> byAbility = maps(), byKind = maps();
        var trips = new HashMap<String, Integer>();
        var served = new HashMap<String, Set<String>>();
        var known = new HashSet<Set<String>>();
        var works = new HashMap<String, Integer>();
        var newcomers = new HashSet<String>();
        for (var credit : world.credits) {
            if (credit.turn() >= turns) break;
            int third = third(credit.turn(), turns);
            value[2][third]++;
            if (!credit.led()) continue;
            byAbility.get(third).merge(credit.ability(), 1, Integer::sum);
            byKind.get(third).merge(credit.kind(), 1, Integer::sum);
            // Something that came into the world after its start and was found through an item in the same third.
            Integer arrived = world.arrivals.get(credit.kind());
            if (arrived != null && arrived > 0 && third(arrived, turns) == third && newcomers.add(credit.kind())) value[9][third]++;
            served.computeIfAbsent(credit.ability(), ignored -> new TreeSet<>()).add(credit.kind());
            if (trips.merge(credit.ability(), 1, Integer::sum) != WORKS || founders.contains(credit.ability())) continue;
            works.put(credit.ability(), credit.turn());
            value[5][third]++;
            if (known.add(Set.copyOf(served.get(credit.ability())))) value[6][third]++;
        }
        for (var met : world.met) if (met.turn() < turns) { value[0][third(met.turn(), turns)]++; if (met.led()) value[1][third(met.turn(), turns)]++; }
        families(world, turns, works, value[7], value[8]);
        double players = world.players(), items = world.population();
        return new Result(IntStream.range(0, 3).mapToObj(i -> {
            double thousands = turns / 3000.0;
            return new Third(value[0][i] / thousands / players, value[1][i] / thousands / players, value[2][i] / thousands / items, effective(byAbility.get(i)),
                    effective(byKind.get(i)), value[5][i] / thousands, value[6][i] / thousands, value[7][i], value[8][i], value[9][i] / thousands);
        }).toList());
    }
    /** A family is born when an ability that works, now or later, first has five carriers, and is lost with its last one. */
    private static void families(ModeledWorld world, int turns, Map<String, Integer> works, double[] born, double[] lost) {
        var living = new ArrayList<ModeledWorld.Birth>();
        var families = new HashSet<String>();
        int next = 0;
        for (int turn = 0; turn < turns; turn += STEP) {
            int now = turn;
            while (next < world.births.size() && world.births.get(next).turn() <= turn) living.add(world.births.get(next++));
            living.removeIf(birth -> world.deaths.getOrDefault(birth.item(), Integer.MAX_VALUE) <= now);
            var alive = new HashMap<String, Integer>();
            for (var birth : living) for (String ability : birth.abilities()) if (works.containsKey(ability)) alive.merge(ability, 1, Integer::sum);
            alive.forEach((ability, carriers) -> { if (carriers >= FAMILY && families.add(ability)) born[third(now, turns)]++; });
            families.removeIf(ability -> { if (alive.containsKey(ability)) return false; lost[third(now, turns)]++; return true; });
        }
    }
    private static int third(int turn, int turns) { return Math.min(2, (int) (turn * 3L / turns)); }
    private static List<Map<String, Integer>> maps() { return List.of(new HashMap<>(), new HashMap<>(), new HashMap<>()); }
    private static double effective(Map<String, Integer> counts) {
        double total = counts.values().stream().mapToInt(Integer::intValue).sum();
        return total == 0 ? 0 : Math.exp(-counts.values().stream().mapToDouble(count -> count / total * Math.log(count / total)).sum());
    }

    record Verdict(String criterion, boolean passed, String measured) { }
    private interface Holds { boolean test(Third middle, Third last, Third chance, Third redrawn); }

    /**
     * The criteria registered in docs/open-ended-evolution.md for one kind of world. That something lasts is judged on the
     * mean of all seeds, because a single run has too few events for a rate; that it beats breeding at random and drawing
     * abilities anew must hold for the mean and in five sixths of the seeds.
     */
    static List<Verdict> judge(List<Result> arm, List<Result> neutral, List<Result> redrawn, boolean changing) {
        var own = mean(arm); var middle = own.get(1); var last = own.get(2); var chance = mean(neutral).get(2); var anew = mean(redrawn).get(2);
        var verdicts = new ArrayList<Verdict>();
        class Table {
            void add(String criterion, boolean lasts, Holds beats, String text, Object... measured) {
                int seeds = 0;
                for (int i = 0; i < arm.size(); i++) if (holds(beats, arm.get(i).thirds(), neutral.get(i).thirds(), redrawn.get(i).thirds())) seeds++;
                verdicts.add(new Verdict(criterion, lasts && holds(beats, own, mean(neutral), mean(redrawn)) && seeds * 6 >= arm.size() * 5,
                        String.format(Locale.ROOT, text, measured) + "; " + (lasts ? "lasts" : "does not last") + "; beats chance in " + seeds + " of " + arm.size() + " seeds"));
            }
        }
        var table = new Table();
        table.add("1. Diversity lasts", lasts(middle.abilities(), last.abilities()), (before, now, random, drawn) -> now.abilities() > Math.max(random.abilities(), drawn.abilities()),
                "%.1f, then %.1f abilities at work; random %.1f, redrawn %.1f", middle.abilities(), last.abilities(), chance.abilities(), anew.abilities());
        table.add("2. Lineages are born and die", true, (before, now, random, drawn) -> Math.min(before.born(), before.lost()) > 0 && Math.min(now.born(), now.lost()) > 0 && now.born() > Math.max(random.born(), drawn.born()),
                "born %.1f, %.1f; lost %.1f, %.1f; random %.1f born, redrawn %.1f", middle.born(), last.born(), middle.lost(), last.lost(), chance.born(), anew.born());
        table.add("3. New niches", lasts(middle.kinds(), last.kinds()), (before, now, random, drawn) -> now.kinds() > Math.max(random.kinds(), drawn.kinds())
                        && (!changing || now.newcomers() > Math.max(random.newcomers(), drawn.newcomers())),
                "%.1f, then %.1f kinds served, random %.1f, redrawn %.1f; newcomers served per 1,000 turns %.2f, random %.2f, redrawn %.2f",
                middle.kinds(), last.kinds(), chance.kinds(), anew.kinds(), last.newcomers(), chance.newcomers(), anew.newcomers());
        table.add("4. Driven by outcomes", true, (before, now, random, drawn) -> now.led() > Math.max(random.led(), drawn.led()) && now.met() > Math.max(random.met(), drawn.met()),
                "trips caused %.2f, random %.2f, redrawn %.2f; wants met %.2f, random %.2f, redrawn %.2f", last.led(), chance.led(), anew.led(), last.met(), chance.met(), anew.met());
        table.add("5. It does not run dry", lasts(middle.working(), last.working()) && lasts(middle.uses(), last.uses()),
                (before, now, random, drawn) -> now.working() > Math.max(random.working(), drawn.working()) && now.uses() > Math.max(random.uses(), drawn.uses()),
                "%.2f, then %.2f new working abilities per 1,000 turns, random %.2f, redrawn %.2f; with a new use %.2f, then %.2f, random %.2f, redrawn %.2f",
                middle.working(), last.working(), chance.working(), anew.working(), middle.uses(), last.uses(), chance.uses(), anew.uses());
        return verdicts;
    }
    private static boolean lasts(double middle, double last) { return last > 0 && last >= .75 * middle; }
    private static boolean holds(Holds holds, List<Third> own, List<Third> neutral, List<Third> redrawn) { return holds.test(own.get(1), own.get(2), neutral.get(2), redrawn.get(2)); }
    static List<Third> mean(List<Result> results) {
        return IntStream.range(0, 3).mapToObj(i -> {
            java.util.function.Function<java.util.function.ToDoubleFunction<Third>, Double> average =
                    of -> results.stream().map(result -> result.thirds().get(i)).mapToDouble(of).average().orElse(0);
            return new Third(average.apply(Third::met), average.apply(Third::led), average.apply(Third::acted), average.apply(Third::abilities), average.apply(Third::kinds),
                    average.apply(Third::working), average.apply(Third::uses), average.apply(Third::born), average.apply(Third::lost), average.apply(Third::newcomers));
        }).toList();
    }
    private OpenEndedness() { }
}
