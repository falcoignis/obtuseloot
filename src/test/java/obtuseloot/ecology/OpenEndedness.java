package obtuseloot.ecology;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * What a run says about evolution, per third. An ability counts only for trips it led: the player had not noticed the
 * thing, was told where it is, went there and used it. An act that merely agrees with a report is coincidence and counts
 * for nothing here, though a server cannot tell the two apart and credits both.
 *
 * <p>Following what players want is not enough: an item that only ever swaps the kind of thing it looks for does that
 * for ever. So what has to keep coming is new <em>designs</em>. The design of an ability is how its parts work, as
 * {@link ModeledWorld.Form} tells it, without the names, values and distances that the world supplies. Only parts that led
 * to something count.
 */
final class OpenEndedness {
    /** An ability, one of its parts or a kind of thing counts from this many trips, and a family from this many carriers. */
    static final int WORKS = 5, FAMILY = 5;
    /** Diversity is measured in random samples of this many trips, because more trips alone would show more of it. */
    static final int SAMPLE = 100;
    private static final int STEP = 10, SAMPLES = 50;

    /**
     * {@code abilities} and {@code kinds} are effective numbers (the exponential of Shannon entropy) in {@link #SAMPLE}
     * trips, or not a number when there were fewer. {@code designs} counts designs that no ability had before, and
     * {@code parts} is how many working parts an ability has, averaged over trips: every step of the way to a thing, every
     * condition that matters and every mark left is one.
     */
    record Third(double met, double led, double acted, double abilities, double kinds, double served, double designs, double parts,
                 double born, double lost, double newcomers) {
        double[] cells() { return new double[]{met, led, acted, abilities, kinds, served, designs, parts, born, lost, newcomers}; }
        static Third of(double[] v) { return new Third(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10]); }
    }
    record Result(List<Third> thirds) { }

    /** The first {@code turns} turns of the run; a shorter run with the same seed has the same history. */
    static Result measure(ModeledWorld world, int turns) {
        double[] acted = new double[3], met = new double[3], led = new double[3], designs = new double[3], parts = new double[3], working = new double[3];
        double[] born = new double[3], lost = new double[3], newcomers = new double[3];
        List<List<ModeledWorld.Credit>> trips = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        var byPart = new HashMap<String, Integer>();
        var designOf = new HashMap<String, SortedMap<String, ModeledWorld.Form>>();
        var known = new HashSet<List<String>>();
        var reached = new HashSet<String>();
        for (var credit : world.credits) {
            if (credit.turn() >= turns) break;
            int third = third(credit.turn(), turns);
            acted[third]++;
            if (!credit.led()) continue;
            trips.get(third).add(credit);
            // Something that came into the world after its start and was found through an item in the same third.
            Integer arrived = world.arrivals.get(credit.kind());
            if (arrived != null && arrived > 0 && third(arrived, turns) == third && reached.add(credit.kind())) newcomers[third]++;
            String part = credit.form().text() + " @ " + credit.form().place();
            if (byPart.merge(credit.ability() + " " + part, 1, Integer::sum) == WORKS) {
                var design = designOf.computeIfAbsent(credit.ability(), ignored -> new TreeMap<>());
                design.put(part, credit.form());
                if (known.add(design.values().stream().map(ModeledWorld.Form::text).sorted().toList())) designs[third]++;
            }
            if (designOf.containsKey(credit.ability())) { working[third]++; parts[third] += designOf.get(credit.ability()).values().stream().mapToInt(ModeledWorld.Form::parts).sum(); }
        }
        for (var want : world.met) if (want.turn() < turns) { met[third(want.turn(), turns)]++; if (want.led()) led[third(want.turn(), turns)]++; }
        families(world, turns, designOf.keySet(), born, lost);
        double thousands = turns / 3000.0, players = world.players(), items = world.population();
        return new Result(IntStream.range(0, 3).mapToObj(i -> new Third(met[i] / thousands / players, led[i] / thousands / players, acted[i] / thousands / items,
                effective(trips.get(i), ModeledWorld.Credit::ability), effective(trips.get(i), ModeledWorld.Credit::kind),
                trips.get(i).stream().collect(Collectors.groupingBy(ModeledWorld.Credit::kind, Collectors.counting())).values().stream().filter(count -> count >= WORKS).count(),
                designs[i] / thousands, working[i] == 0 ? 0 : parts[i] / working[i], born[i], lost[i], newcomers[i] / thousands)).toList());
    }
    /** A family is born when an ability that works, now or later, first has five carriers, and is lost with its last one. */
    private static void families(ModeledWorld world, int turns, Set<String> works, double[] born, double[] lost) {
        var living = new ArrayList<ModeledWorld.Birth>();
        var families = new HashSet<String>();
        int next = 0;
        for (int turn = 0; turn < turns; turn += STEP) {
            int now = turn;
            while (next < world.births.size() && world.births.get(next).turn() <= turn) living.add(world.births.get(next++));
            living.removeIf(birth -> world.deaths.getOrDefault(birth.item(), Integer.MAX_VALUE) <= now);
            var alive = new HashMap<String, Integer>();
            for (var birth : living) for (String ability : birth.abilities()) if (works.contains(ability)) alive.merge(ability, 1, Integer::sum);
            alive.forEach((ability, carriers) -> { if (carriers >= FAMILY && families.add(ability)) born[third(now, turns)]++; });
            families.removeIf(ability -> { if (alive.containsKey(ability)) return false; lost[third(now, turns)]++; return true; });
        }
    }
    private static int third(int turn, int turns) { return Math.min(2, (int) (turn * 3L / turns)); }
    /** The mean over random samples, always the same ones for the same trips. */
    static double effective(List<ModeledWorld.Credit> trips, java.util.function.Function<ModeledWorld.Credit, String> of) {
        if (trips.size() < SAMPLE) return Double.NaN;
        var random = new Random(SAMPLE);
        double sum = 0;
        for (int i = 0; i < SAMPLES; i++) {
            var shuffled = new ArrayList<>(trips);
            Collections.shuffle(shuffled, random);
            sum += Math.exp(-shuffled.subList(0, SAMPLE).stream().collect(Collectors.groupingBy(of, Collectors.counting())).values().stream()
                    .mapToDouble(count -> count / (double) SAMPLE * Math.log(count / (double) SAMPLE)).sum());
        }
        return sum / SAMPLES;
    }

    record Verdict(String criterion, boolean passed, String measured) { }
    private interface Holds { boolean test(Third middle, Third last, Third chance, Third redrawn); }

    /**
     * The criteria registered in docs/open-ended-evolution.md for one kind of world. That something lasts is judged on the
     * mean of all seeds, because a single run has too few events for a rate; that it beats breeding at random and drawing
     * abilities anew must hold for the mean and in five sixths of the seeds. {@code aided} is the plugin as it is.
     */
    static List<Verdict> judge(List<Result> arm, List<Result> aided, List<Result> neutral, List<Result> redrawn, boolean changing) {
        var own = mean(arm); var middle = own.get(1); var last = own.get(2); var chance = mean(neutral).get(2); var anew = mean(redrawn).get(2);
        var verdicts = new ArrayList<Verdict>();
        class Table {
            void add(String criterion, boolean lasts, Holds beats, String text, Object... measured) {
                int seeds = 0;
                for (int i = 0; i < arm.size(); i++) if (holds(beats, arm.get(i).thirds(), neutral.get(i).thirds(), redrawn.get(i).thirds())) seeds++;
                verdicts.add(new Verdict(criterion, lasts && holds(beats, own, mean(neutral), mean(redrawn)) && seeds * 6 >= arm.size() * 5,
                        String.format(Locale.ROOT, text, measured) + "; " + (lasts ? "lasts" : "does not last") + "; holds in " + seeds + " of " + arm.size() + " seeds"));
            }
        }
        var table = new Table();
        double withAids = mean(aided).get(2).abilities();
        table.add("1. Diversity lasts", lasts(middle.abilities(), last.abilities()) && lasts(withAids, last.abilities()), (before, now, random, drawn) -> now.abilities() >= 2,
                "%.1f, then %.1f abilities in 100 trips; with the aids %.1f", middle.abilities(), last.abilities(), withAids);
        table.add("2. Lineages are born and die", true, (before, now, random, drawn) -> Math.min(before.born(), before.lost()) > 0 && Math.min(now.born(), now.lost()) > 0 && now.born() > Math.max(random.born(), drawn.born()),
                "born %.1f, %.1f; lost %.1f, %.1f; random %.1f born, redrawn %.1f", middle.born(), last.born(), middle.lost(), last.lost(), chance.born(), anew.born());
        table.add("3. New niches", lasts(middle.kinds(), last.kinds()), (before, now, random, drawn) -> now.served() > Math.max(random.served(), drawn.served())
                        && (!changing || now.newcomers() > Math.max(random.newcomers(), drawn.newcomers())),
                "%.1f, then %.1f kinds in 100 trips; %.1f kinds served, random %.1f, redrawn %.1f; newcomers served per 1,000 turns %.2f, random %.2f, redrawn %.2f",
                middle.kinds(), last.kinds(), last.served(), chance.served(), anew.served(), last.newcomers(), chance.newcomers(), anew.newcomers());
        table.add("4. Driven by outcomes", true, (before, now, random, drawn) -> now.led() > Math.max(random.led(), drawn.led()) && now.met() > Math.max(random.met(), drawn.met()),
                "trips led %.2f, random %.2f, redrawn %.2f; wants met %.2f, random %.2f, redrawn %.2f", last.led(), chance.led(), anew.led(), last.met(), chance.met(), anew.met());
        table.add("5. New designs keep coming", lasts(middle.designs(), last.designs()), (before, now, random, drawn) -> now.designs() > Math.max(random.designs(), drawn.designs()),
                "%.2f, then %.2f new designs per 1,000 turns, random %.2f, redrawn %.2f; %.2f, then %.2f working parts per ability",
                middle.designs(), last.designs(), chance.designs(), anew.designs(), middle.parts(), last.parts());
        return verdicts;
    }
    private static boolean lasts(double middle, double last) { return last > 0 && last >= .75 * middle; }
    private static boolean holds(Holds holds, List<Third> own, List<Third> neutral, List<Third> redrawn) { return holds.test(own.get(1), own.get(2), neutral.get(2), redrawn.get(2)); }
    static List<Third> mean(List<Result> results) {
        return IntStream.range(0, 3).mapToObj(i -> Third.of(IntStream.range(0, results.getFirst().thirds().getFirst().cells().length)
                .mapToDouble(cell -> results.stream().mapToDouble(result -> result.thirds().get(i).cells()[cell]).average().orElse(0)).toArray())).toList();
    }
    private OpenEndedness() { }
}
