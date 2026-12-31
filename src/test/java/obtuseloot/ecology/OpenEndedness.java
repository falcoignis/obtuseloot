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
 * for ever. So growth is measured on its own: how many parts work together in an ability, and new <em>ways</em> to lead
 * somebody. A way is what is listened to and every step from there to the thing, as {@link ModeledWorld.Form} tells it,
 * without the names, values and distances that the world supplies, and without conditions and mixtures.
 *
 * <p>Since abilities also do things, and the owner asked for plenty of different ones in place of ever larger ones,
 * variety in what they do is measured as well. Nothing in the game says whether a holder wanted a leap, so nothing here
 * counts how often one came about: an ability counts once for each way of doing that works for it.
 */
final class OpenEndedness {
    /** An ability, one of its parts or a kind of thing counts from this many trips, and a family from this many carriers. */
    static final int WORKS = 5, FAMILY = 5;
    /** Diversity is measured in random samples of this many trips, because more trips alone would show more of it. */
    static final int SAMPLE = 100;
    private static final int STEP = 10, SAMPLES = 50;

    /**
     * {@code abilities} and {@code kinds} are effective numbers (the exponential of Shannon entropy) in {@link #SAMPLE}
     * trips. A third with fewer trips counts with those it has. {@code ways} counts ways that no ability had led anybody
     * before, and {@code evenWays} the same with as many trips, drawn at random, in the last third as in the middle one:
     * more trips alone show more. {@code parts} is how many working parts an ability has, averaged over trips: every step of
     * the way to a thing, every condition that matters and every mark left is one.
     */
    record Third(double met, double led, double acted, double abilities, double kinds, double served, double ways, double evenWays, double parts,
                 double born, double lost, double newcomers, double doing, double doers, double fresh, double harm, double died, double proven, double shapes) {
        double[] cells() { return new double[]{met, led, acted, abilities, kinds, served, ways, evenWays, parts, born, lost, newcomers, doing, doers, fresh, harm, died, proven, shapes}; }
        /**
         * Numbers written before abilities did anything have twelve cells, those written before a fight could go
         * otherwise have fifteen, and those written before what is done unasked was tried have seventeen.
         */
        static Third of(double[] v) {
            return new Third(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v.length > 12 ? v[12] : 0, v.length > 12 ? v[13] : 0, v.length > 12 ? v[14] : 0,
                    v.length > 15 ? v[15] : 0, v.length > 15 ? v[16] : 0, v.length > 17 ? v[17] : 0, v.length > 17 ? v[18] : 0);
        }
    }
    record Result(List<Third> thirds) { }

    /** The first {@code turns} turns of the run; a shorter run with the same seed has the same history. */
    static Result measure(ModeledWorld world, int turns) {
        double[] acted = new double[3], met = new double[3], led = new double[3], parts = new double[3], working = new double[3];
        double[] born = new double[3], lost = new double[3], newcomers = new double[3];
        List<List<ModeledWorld.Credit>> trips = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        var byPart = new HashMap<String, Integer>();
        var designOf = new HashMap<String, SortedMap<String, ModeledWorld.Form>>();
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
                designOf.computeIfAbsent(credit.ability(), ignored -> new TreeMap<>()).put(part, credit.form());
            }
            if (designOf.containsKey(credit.ability())) { working[third]++; parts[third] += designOf.get(credit.ability()).values().stream().mapToInt(ModeledWorld.Form::parts).sum(); }
        }
        for (var want : world.met) if (want.turn() < turns) { met[third(want.turn(), turns)]++; if (want.led()) led[third(want.turn(), turns)]++; }
        families(world, turns, designOf.keySet(), born, lost);
        double[] ways = new double[3], even = new double[3];
        for (int i = 0; i < 3; i++) ways[i] = newWays(trips.subList(0, i), trips.get(i), Integer.MAX_VALUE);
        int fewer = Math.min(trips.get(1).size(), trips.get(2).size());
        for (int i = 1; i < 3; i++) even[i] = newWays(trips.subList(0, i), trips.get(i), fewer);
        double thousands = turns / 3000.0, players = world.players(), items = world.population();
        var doing = doing(world, turns);
        // Health lost and deaths, for each player in 1,000 turns.
        double[] harm = new double[3], died = new double[3];
        for (var hurt : world.harms) if (hurt.turn() < turns) { harm[third(hurt.turn(), turns)] += hurt.lost(); if (hurt.died()) died[third(hurt.turn(), turns)]++; }
        var shapes = freshByPeriod(world, turns, 3);
        double[] proven = new double[3]; int[] looks = new int[3];
        for (var look : world.carried) if (look.turn() < turns) { proven[third(look.turn(), turns)] += look.share(); looks[third(look.turn(), turns)]++; }
        return new Result(IntStream.range(0, 3).mapToObj(i -> new Third(met[i] / thousands / players, led[i] / thousands / players, acted[i] / thousands / items,
                effective(trips.get(i), ModeledWorld.Credit::ability), effective(trips.get(i), ModeledWorld.Credit::kind),
                trips.get(i).stream().collect(Collectors.groupingBy(ModeledWorld.Credit::kind, Collectors.counting())).values().stream().filter(count -> count >= WORKS).count(),
                ways[i] / thousands, even[i] / thousands, working[i] == 0 ? 0 : parts[i] / working[i], born[i], lost[i], newcomers[i] / thousands,
                doing.get(i)[0], doing.get(i)[1] / thousands / players, doing.get(i)[2] / thousands, harm[i] / thousands / players, died[i] / thousands / players, looks[i] == 0 ? 0 : proven[i] / looks[i], shapes.get(i)[3] / thousands)).toList());
    }
    /**
     * What abilities did besides telling, for each third: the effective number of ways of doing among {@link #SAMPLE}
     * abilities that do something, how many abilities do something, and how many ways work that worked for nobody in an
     * earlier third. An ability does something in a way when one item did it at least {@link #WORKS} times in the third.
     * A way is the occasion, whom or what it was done to, and what was done, without how far or how long: a leap at a
     * jump, a halt in the air at a blow taken, a shove of the creature a shot struck.
     */
    private static List<double[]> doing(ModeledWorld world, int turns) {
        List<Map<List<Object>, Integer>> counts = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>());
        for (var done : world.done) if (done.turn() < turns) counts.get(third(done.turn(), turns)).merge(List.of(done.item(), done.ability(), done.way()), 1, Integer::sum);
        var known = new HashSet<String>();
        var result = new ArrayList<double[]>();
        for (var third : counts) {
            var works = third.entrySet().stream().filter(entry -> entry.getValue() >= WORKS).map(Map.Entry::getKey).toList();
            var ways = works.stream().map(key -> (String) key.get(2)).sorted().toList();
            long fresh = ways.stream().distinct().filter(way -> !known.contains(way)).count();
            known.addAll(ways);
            result.add(new double[] {ways.isEmpty() ? 0 : effective(ways, way -> way), works.stream().map(key -> key.subList(0, 2)).distinct().count(), fresh});
        }
        return result;
    }
    /** How many ways work in this third and never led anybody before it, in {@code most} random trips of it. */
    private static double newWays(List<List<ModeledWorld.Credit>> before, List<ModeledWorld.Credit> third, int most) {
        var known = new HashSet<String>();
        for (var earlier : before) for (var trip : earlier) known.add(trip.form().way());
        if (third.size() <= most) return working(third).stream().filter(way -> !known.contains(way)).count();
        var random = new Random(SAMPLE);
        double sum = 0;
        for (int i = 0; i < SAMPLES; i++) {
            var shuffled = new ArrayList<>(third);
            Collections.shuffle(shuffled, random);
            sum += working(shuffled.subList(0, most)).stream().filter(way -> !known.contains(way)).count();
        }
        return sum / SAMPLES;
    }
    private static Set<String> working(List<ModeledWorld.Credit> trips) {
        return trips.stream().collect(Collectors.groupingBy(credit -> List.of(credit.ability(), credit.form().way()), Collectors.counting())).entrySet().stream()
                .filter(entry -> entry.getValue() >= WORKS).map(entry -> entry.getKey().get(1)).collect(Collectors.toSet());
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
    /**
     * The run cut into {@code periods} equal pieces, and for each: how many ways of doing worked that had worked for
     * nobody in an earlier piece; how many of the ways that worked in it had not worked in the piece just before; how
     * many ways worked at all; and how many shapes of ability worked that had worked for nobody in an earlier piece.
     *
     * <p>A way is one thing done on an occasion, and there are only some hundreds of those, so new ones must become
     * rarer however evolution goes: half of them have been seen after 72,000 turns. A {@link #shape} is the whole of
     * what an ability does together and on what conditions, apart from numbers, and of those there is no end. So it is
     * by shapes that one can tell whether new things go on being made and taken up.
     */
    static List<int[]> freshByPeriod(ModeledWorld world, int turns, int periods) {
        List<Map<List<Object>, Integer>> counts = new ArrayList<>();
        for (int i = 0; i < periods; i++) counts.add(new HashMap<>());
        for (var done : world.done) if (done.turn() < turns)
            counts.get(Math.min(periods - 1, (int) ((long) done.turn() * periods / turns))).merge(List.of(done.item(), done.ability(), done.way()), 1, Integer::sum);
        var known = new HashSet<String>();
        var shapes = new HashSet<String>();
        var shaped = new HashMap<String, String>();
        Set<String> before = Set.of();
        var result = new ArrayList<int[]>();
        for (var period : counts) {
            var works = period.entrySet().stream().filter(entry -> entry.getValue() >= WORKS).map(Map.Entry::getKey).toList();
            var ways = works.stream().map(key -> (String) key.get(2)).collect(Collectors.toSet());
            var made = works.stream().map(key -> shaped.computeIfAbsent((String) key.get(1), id -> shape(world.programs.get(id)))).filter(Objects::nonNull).collect(Collectors.toSet());
            Set<String> earlier = before;
            result.add(new int[] {(int) ways.stream().filter(way -> !known.contains(way)).count(), (int) ways.stream().filter(way -> !earlier.contains(way)).count(), ways.size(),
                    (int) made.stream().filter(shape -> !shapes.contains(shape)).count(), made.size()});
            known.addAll(ways);
            shapes.addAll(made);
            before = ways;
        }
        return result;
    }
    /**
     * The shape of an evolved ability: its occasion, everything it does there with whom it is done to and the way it
     * is done, and what its conditions look at and how. Numbers are left out: how far, how long, how often, and the
     * value a condition compares with. Null for something that is no evolved ability.
     */
    static String shape(String program) {
        if (program == null) return null;
        var sense = obtuseloot.abilities.sense.Sense.parse(program);
        String deed = deed(sense, act -> false);
        if (deed == null) return null;
        var conditions = new TreeSet<String>();
        for (var condition : sense.when()) conditions.add((condition.of().of().steps().isEmpty() ? "" : "near ") + condition.of().property() + " " + condition.test());
        return deed + (conditions.isEmpty() ? "" : " if " + String.join(" & ", conditions));
    }
    /** All that an ability could do, in one order whatever the order of its parts. Null for one that only tells or shows. */
    static String deed(obtuseloot.abilities.sense.Sense sense, java.util.function.Predicate<obtuseloot.abilities.sense.Sense.Reading> shows) {
        var acts = new TreeSet<String>();
        String on = null;
        for (int part = 0; part < sense.tell().size(); part++) if (sense.tell().get(part).act() != null && !shows.test(sense.tell().get(part))) {
            var one = sense.deed(List.of(part)).split(": ", 2);
            on = one[0]; acts.add(one[1]);
        }
        return on == null ? null : on + ": " + String.join(" + ", acts);
    }
    /** The mean over random samples, always the same ones for the same trips. */
    static <T> double effective(List<T> trips, java.util.function.Function<T, String> of) {
        int size = Math.min(SAMPLE, trips.size());
        var random = new Random(SAMPLE);
        double sum = 0;
        for (int i = 0; i < SAMPLES; i++) {
            var shuffled = new ArrayList<>(trips);
            Collections.shuffle(shuffled, random);
            sum += Math.exp(-shuffled.subList(0, size).stream().collect(Collectors.groupingBy(of, Collectors.counting())).values().stream()
                    .mapToDouble(count -> count / (double) size * Math.log(count / (double) size)).sum());
        }
        return sum / SAMPLES;
    }

    record Verdict(String criterion, boolean passed, String measured) { }
    /** The arms that others are compared with, each with one result per seed in the same order. */
    record Arms(List<Result> aided, List<Result> neutral, List<Result> redrawn, List<Result> frozen) { }

    /**
     * The criteria registered in docs/open-ended-evolution.md for one kind of world. That something lasts is judged on the
     * mean of all seeds, because a single run has too few events for a rate. One number beats another when the difference,
     * taken seed by seed, is on average more than twice its standard error; arms are compared in the last third. Rows 1 to 4
     * are the owner's four conditions. A system that cannot grow can meet those, so row 5 asks whether growth goes on.
     */
    /**
     * As many ways of doing, in even use, as count for plenty: with ten verbs, fewer would mean less than one way for each
     * verb's worth. Row 5 asks besides that the number lasts, that it does not need the aids, that ways nobody used before
     * still come into use in the last third, and that more abilities do something than when parents are chosen at random.
     */
    static final double PLENTY = 10;
    static List<Verdict> judge(List<Result> arm, Arms all, boolean changing) { return judge(arm, all, changing, false); }
    /**
     * In a world where players do things besides looking for them, row 5 asks for plenty of different things done, as the
     * owner decided on 2026-12-24, and growth is told without being judged. The worlds without deeds keep row 5 as it was.
     */
    static List<Verdict> judge(List<Result> arm, Arms all, boolean changing, boolean deeds) {
        var own = mean(arm); var middle = own.get(1); var last = own.get(2);
        var chance = mean(all.neutral).get(2); var anew = mean(all.redrawn).get(2);
        double withAids = mean(all.aided).get(2).abilities();
        var rows = new ArrayList<>(judged(arm, all, changing, own, middle, last, chance, anew, withAids));
        if (deeds) {
            double aided = mean(all.aided).get(2).doing();
            rows.set(4, new Verdict("5. Plenty of different things done", last.doing() >= PLENTY && lasts(middle.doing(), last.doing()) && lasts(aided, last.doing()) && last.fresh() > 0
                    && beats(arm, all.neutral, Third::doers),
                    text("%.1f, then %.1f ways of doing among 100 abilities that do something; with the aids %.1f; random %.1f; redrawn %.1f; new ways per 1,000 turns %.2f, then %.2f; abilities that do something for each player in 1,000 turns %.1f, random %.1f, redrawn %.1f",
                            middle.doing(), last.doing(), aided, chance.doing(), anew.doing(), middle.fresh(), last.fresh(), last.doers(), chance.doers(), anew.doers())));
            // Round 7: whether items that do, unasked, something trials have shown to help become more common than chance makes them.
            rows.add(new Verdict("6. What is done unasked is selected for", last.proven() > 0 && beats(arm, all.neutral, Third::proven),
                    text("%.1f%%, then %.1f%% of worn items do unasked something shown to help; random %.1f%%, difference %s; health lost for each player in 1,000 turns %.1f, random %.1f, difference %s",
                            100 * middle.proven(), 100 * last.proven(), 100 * chance.proven(), spread(java.util.Arrays.stream(differences(arm, all.neutral, Third::proven)).map(share -> 100 * share).toArray()),
                            last.harm(), chance.harm(), spread(differences(arm, all.neutral, Third::harm)))));
            rows.add(keepsComing(arm, all.neutral));
            rows.add(new Verdict("Not judged: growth", grows(arm) && beats(arm, all.frozen, Third::led), growth(arm)));
        }
        return List.copyOf(rows);
    }
    /**
     * Round 7, the owner's "evolution needs to not level off, at least not too bad": shapes of ability that worked for
     * nobody before still come into use in the last third at no less than half the rate of the middle third, and at a
     * higher rate than when parents are chosen at random. Half is what "not too bad" is taken to mean. Shapes and not
     * single ways, because there are only some hundreds of single ways and new ones must run out (see
     * {@link #freshByPeriod}).
     */
    static Verdict keepsComing(List<Result> arm, List<Result> neutral) {
        var own = mean(arm); var chance = mean(neutral);
        return new Verdict("7. New kinds of ability keep coming", own.get(2).shapes() > 0 && own.get(2).shapes() >= own.get(1).shapes() / 2 && beats(arm, neutral, Third::shapes),
                text("shapes of ability new to the run that worked, per 1,000 turns: %.1f, then %.1f, then %.1f; random %.1f, then %.1f, then %.1f; ahead of random in the last third by %s",
                        own.get(0).shapes(), own.get(1).shapes(), own.get(2).shapes(), chance.get(0).shapes(), chance.get(1).shapes(), chance.get(2).shapes(), spread(differences(arm, neutral, Third::shapes))));
    }
    private static List<Verdict> judged(List<Result> arm, Arms all, boolean changing, List<Third> own, Third middle, Third last, Third chance, Third anew, double withAids) {
        return List.of(
                new Verdict("1. Diversity lasts", last.abilities() >= 2 && lasts(middle.abilities(), last.abilities()) && lasts(withAids, last.abilities()),
                        text("%.1f, then %.1f abilities in 100 trips; with the aids %.1f", middle.abilities(), last.abilities(), withAids)),
                new Verdict("2. Lineages are born and die", List.of(middle.born(), middle.lost(), last.born(), last.lost()).stream().allMatch(count -> count > 0)
                        && beats(arm, all.neutral, Third::born) && beats(arm, all.redrawn, Third::born),
                        text("born %.1f, then %.1f; lost %.1f, then %.1f; random %.1f born, redrawn %.1f", middle.born(), last.born(), middle.lost(), last.lost(), chance.born(), anew.born())),
                new Verdict("3. New niches", lasts(middle.kinds(), last.kinds()) && beats(arm, all.neutral, Third::served) && beats(arm, all.redrawn, Third::served)
                        && (!changing || beats(arm, all.neutral, Third::newcomers) && beats(arm, all.redrawn, Third::newcomers)),
                        text("%.1f, then %.1f kinds in 100 trips; %.1f kinds served, random %.1f, redrawn %.1f; newcomers served per 1,000 turns %.2f, random %.2f, redrawn %.2f",
                                middle.kinds(), last.kinds(), last.served(), chance.served(), anew.served(), last.newcomers(), chance.newcomers(), anew.newcomers())),
                new Verdict("4. Driven by outcomes", beats(arm, all.neutral, Third::led) && beats(arm, all.redrawn, Third::led) && beats(arm, all.neutral, Third::met) && beats(arm, all.redrawn, Third::met),
                        text("trips led %.2f, random %.2f, redrawn %.2f; wants met %.2f, random %.2f, redrawn %.2f", last.led(), chance.led(), anew.led(), last.met(), chance.met(), anew.met())),
                new Verdict("5. Growth goes on", grows(arm) && beats(arm, all.frozen, Third::led), growth(arm) + "; trips led " + text("%.2f", last.led()) + " against "
                        + text("%.2f", mean(all.frozen).get(2).led()) + " without further growth, difference " + spread(differences(arm, all.frozen, Third::led))));
    }
    /** Whether the abilities in use have more working parts in the last third than in the middle one. */
    static boolean grows(List<Result> arm) { return clear(growths(arm)); }
    private static double[] growths(List<Result> arm) { return arm.stream().mapToDouble(result -> result.thirds().get(2).parts() - result.thirds().get(1).parts()).toArray(); }
    /** How far this arm is ahead of another in the last third, with the error of that difference over the seeds. */
    static String ahead(List<Result> arm, List<Result> other, java.util.function.ToDoubleFunction<Third> of) { return spread(differences(arm, other, of)); }

    /**
     * The owner's rule of 2026-12-26 for the comparison with items made by hand: finding and safety both count. Finding is
     * trips led, safety is health lost, each this arm less the kit, seed by seed in the last third; more than twice the
     * error from zero is clear. Behind in one and not ahead in the other is behind. Ahead in one and not behind in the
     * other is ahead. Anything else, behind in one and ahead in the other included, is not behind. Where nothing takes
     * health both arms lose none, and the word goes by finding alone, as it did before.
     */
    static String against(List<Result> arm, List<Result> kit) {
        int finding = beats(arm, kit, Third::led) ? 1 : beats(kit, arm, Third::led) ? -1 : 0;
        int safety = beats(kit, arm, Third::harm) ? 1 : beats(arm, kit, Third::harm) ? -1 : 0;
        String word = finding < 0 && safety <= 0 || safety < 0 && finding <= 0 ? "**behind**" : finding > 0 && safety >= 0 || safety > 0 && finding >= 0 ? "ahead" : "not behind";
        var own = mean(arm).get(2); var made = mean(kit).get(2);
        String sides = finding == 0 && safety == 0 ? "" : " (finding " + side(finding) + ", safety " + side(safety) + ")";
        return word + sides + ". Trips led " + ahead(arm, kit, Third::led) + share(own.led(), made.led()) + ", health lost " + ahead(arm, kit, Third::harm) + share(own.harm(), made.harm())
                + ", wants met " + ahead(arm, kit, Third::met);
    }
    private static String side(int side) { return side > 0 ? "ahead" : side < 0 ? "behind" : "level"; }
    private static String share(double own, double made) { return made == 0 ? "" : text(" (%+.0f%% of the kit's %.2f)", 100 * (own - made) / made, made); }
    static String growth(List<Result> arm) {
        var middle = mean(arm).get(1); var last = mean(arm).get(2);
        return text("working parts per ability %.2f, then %.2f, difference %s; new ways per 1,000 turns in equally many trips %.3f, then %.3f", middle.parts(), last.parts(), spread(growths(arm)), middle.evenWays(), last.evenWays());
    }
    private static String text(String format, Object... values) { return String.format(Locale.ROOT, format, values); }

    private static double[] differences(List<Result> arm, List<Result> other, java.util.function.ToDoubleFunction<Third> of) {
        return IntStream.range(0, arm.size()).mapToDouble(i -> of.applyAsDouble(arm.get(i).thirds().get(2)) - of.applyAsDouble(other.get(i).thirds().get(2))).toArray();
    }
    private static double error(double[] differences) {
        double mean = Arrays.stream(differences).average().orElseThrow();
        return Math.sqrt(Arrays.stream(differences).map(value -> (value - mean) * (value - mean)).sum() / (differences.length - 1) / differences.length);
    }
    private static boolean clear(double[] differences) { return Arrays.stream(differences).average().orElseThrow() > 2 * error(differences); }
    static boolean beats(List<Result> arm, List<Result> other, java.util.function.ToDoubleFunction<Third> of) { return clear(differences(arm, other, of)); }
    private static String spread(double[] differences) { return text("%.2f \u00b1 %.2f", Arrays.stream(differences).average().orElseThrow(), error(differences)); }
    private static boolean lasts(double middle, double last) { return last > 0 && last >= .75 * middle; }
    static List<Third> mean(List<Result> results) {
        return IntStream.range(0, 3).mapToObj(i -> Third.of(IntStream.range(0, results.getFirst().thirds().getFirst().cells().length)
                .mapToDouble(cell -> results.stream().mapToDouble(result -> result.thirds().get(i).cells()[cell]).average().orElse(0)).toArray())).toList();
    }
    private OpenEndedness() { }
}
