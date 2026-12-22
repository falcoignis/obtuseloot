package obtuseloot.ecology;

import java.util.*;
import java.util.stream.Collectors;

/**
 * What the record of births, deaths and acted-on reports says about evolution, per third of a run. It reads nothing else,
 * so a live server's records could be judged in the same way. Activity is the use an ability has seen: one item carrying
 * it for one turn adds one (Bedau and Packard's evolutionary activity).
 */
final class OpenEndedness {
    /** Turns between two readings of the living population. */
    private static final int STEP = 10;
    /** An ability's carriers, counted together, make a family once this many live at the same time. */
    static final int FAMILY = 5;

    record Third(double diversity, double useful, double familiesBorn, double familiesLost, double newNiches, double niches, double creditsPerItemTurn, double size) { }
    record Result(List<Third> thirds, List<Double> activities, Map<String, Integer> usefulSince, Set<String> founders) { }

    /** {@code threshold} is the activity that chance alone rarely reaches: the neutral arm's 95th percentile. */
    static Result measure(ModeledWorld world, double threshold) {
        int turns = world.turn;
        var founders = world.births.stream().filter(birth -> birth.parent() < 0).flatMap(birth -> birth.abilities().stream()).collect(Collectors.toSet());
        var activity = new HashMap<String, Double>();
        var useful = new LinkedHashMap<String, Integer>();
        var alive = new HashMap<String, Integer>();
        var families = new HashSet<String>();
        double[] diversity = new double[3], size = new double[3];
        int[] readings = new int[3], born = new int[3], lost = new int[3];
        var living = new ArrayList<ModeledWorld.Birth>();
        int next = 0;
        for (int turn = 0; turn < turns; turn += STEP) {
            int now = turn, third = Math.min(2, turn * 3 / turns);
            while (next < world.births.size() && world.births.get(next).turn() <= turn) living.add(world.births.get(next++));
            living.removeIf(birth -> world.deaths.getOrDefault(birth.item(), Integer.MAX_VALUE) <= now);
            alive.clear();
            for (var birth : living) for (String ability : birth.abilities()) alive.merge(ability, 1, Integer::sum);
            double total = alive.values().stream().mapToInt(Integer::intValue).sum(), entropy = 0, parts = 0, senses = 0;
            for (var entry : alive.entrySet()) {
                double share = entry.getValue() / total;
                entropy -= share * Math.log(share);
                if (activity.merge(entry.getKey(), (double) entry.getValue() * STEP, Double::sum) > threshold && !founders.contains(entry.getKey()))
                    useful.putIfAbsent(entry.getKey(), turn);
                if (entry.getValue() >= FAMILY && !founders.contains(entry.getKey()) && families.add(entry.getKey())) born[third]++;
                Integer program = world.sizes.get(entry.getKey());
                if (program != null) { parts += program * (double) entry.getValue(); senses += entry.getValue(); }
            }
            for (var gone = families.iterator(); gone.hasNext(); ) if (!alive.containsKey(gone.next())) { gone.remove(); lost[third]++; }
            diversity[third] += Math.exp(entropy); size[third] += senses == 0 ? 0 : parts / senses; readings[third]++;
        }
        // A niche is a kind of thing that two or more items were acted on for within one evidence window.
        int window = 600;
        var holders = new TreeMap<Integer, Map<String, Set<Integer>>>();
        int[] credits = new int[3];
        for (var credit : world.credits) {
            holders.computeIfAbsent(credit.turn() / window, ignored -> new HashMap<>()).computeIfAbsent(credit.kind(), ignored -> new HashSet<>()).add(credit.item());
            credits[Math.min(2, credit.turn() * 3 / turns)]++;
        }
        var known = new HashSet<String>();
        int[] fresh = new int[3], open = new int[3], windows = new int[3];
        for (var entry : holders.entrySet()) {
            int third = Math.min(2, entry.getKey() * window * 3 / turns);
            windows[third]++;
            for (var niche : entry.getValue().entrySet()) if (niche.getValue().size() >= 2) { open[third]++; if (known.add(niche.getKey())) fresh[third]++; }
        }
        var thirds = new ArrayList<Third>();
        for (int i = 0; i < 3; i++) {
            int third = i;
            thirds.add(new Third(diversity[i] / readings[i], useful.values().stream().filter(turn -> Math.min(2, turn * 3 / turns) == third).count() * 3000.0 / turns,
                    born[i], lost[i], fresh[i], windows[i] == 0 ? 0 : open[i] / (double) windows[i], credits[i] * 3.0 / turns / world.population(), size[i] / readings[i]));
        }
        return new Result(thirds, activity.entrySet().stream().filter(entry -> !founders.contains(entry.getKey())).map(Map.Entry::getValue).sorted().toList(), useful, founders);
    }

    record Verdict(String criterion, boolean passed, String measured) { }

    /**
     * The criteria registered in docs/open-ended-evolution.md for one kind of world. Each passes when it holds for the
     * mean of all seeds and for at least five sixths of the single seeds.
     */
    static List<Verdict> judge(List<Result> arm, List<Result> neutral) {
        var verdicts = new ArrayList<Verdict>();
        verdicts.add(verdict("1. Diversity lasts", arm, neutral, (own, chance) -> own.get(2).diversity() >= 0.75 * own.get(1).diversity(),
                (own, chance) -> text("%.1f, then %.1f different abilities in even use", own.get(1).diversity(), own.get(2).diversity())));
        verdicts.add(verdict("2. Lineages are born and die", arm, neutral, (own, chance) -> own.stream().allMatch(third -> third.familiesBorn() > 0 && third.familiesLost() > 0),
                (own, chance) -> text("born %.1f, %.1f, %.1f; lost %.1f, %.1f, %.1f", own.get(0).familiesBorn(), own.get(1).familiesBorn(), own.get(2).familiesBorn(),
                        own.get(0).familiesLost(), own.get(1).familiesLost(), own.get(2).familiesLost())));
        verdicts.add(verdict("3. New niches", arm, neutral, (own, chance) -> own.get(2).newNiches() > 0,
                (own, chance) -> text("%.1f, %.1f, %.1f new kinds of thing", own.get(0).newNiches(), own.get(1).newNiches(), own.get(2).newNiches())));
        verdicts.add(verdict("4. Driven by outcomes", arm, neutral, (own, chance) -> own.get(2).creditsPerItemTurn() > chance.get(2).creditsPerItemTurn() && own.get(2).useful() > chance.get(2).useful(),
                (own, chance) -> text("acted-on reports %.1f times neutral, useful new abilities %.1f against %.1f", own.get(2).creditsPerItemTurn() / Math.max(1e-9, chance.get(2).creditsPerItemTurn()),
                        own.get(2).useful(), chance.get(2).useful())));
        verdicts.add(verdict("Open-ended", arm, neutral, (own, chance) -> own.get(2).useful() > 0 && own.get(2).useful() >= 0.5 * own.get(1).useful(),
                (own, chance) -> text("%.1f, %.1f, %.1f useful new abilities per 1000 turns", own.get(0).useful(), own.get(1).useful(), own.get(2).useful())));
        return verdicts;
    }
    private static Verdict verdict(String criterion, List<Result> arm, List<Result> neutral, java.util.function.BiPredicate<List<Third>, List<Third>> holds,
                                   java.util.function.BiFunction<List<Third>, List<Third>, String> measured) {
        int seeds = 0;
        for (int i = 0; i < arm.size(); i++) if (holds.test(arm.get(i).thirds(), neutral.get(i).thirds())) seeds++;
        var own = mean(arm);
        var chance = mean(neutral);
        return new Verdict(criterion, holds.test(own, chance) && seeds * 6 >= arm.size() * 5, measured.apply(own, chance) + "; holds in " + seeds + " of " + arm.size() + " seeds");
    }
    private static List<Third> mean(List<Result> results) {
        return java.util.stream.IntStream.range(0, 3).mapToObj(i -> {
            java.util.function.Function<java.util.function.ToDoubleFunction<Third>, Double> average =
                    of -> results.stream().map(result -> result.thirds().get(i)).mapToDouble(of).average().orElse(0);
            return new Third(average.apply(Third::diversity), average.apply(Third::useful), average.apply(Third::familiesBorn), average.apply(Third::familiesLost),
                    average.apply(Third::newNiches), average.apply(Third::niches), average.apply(Third::creditsPerItemTurn), average.apply(Third::size));
        }).toList();
    }
    private static String text(String format, Object... values) { return String.format(Locale.ROOT, format, values); }

    static double percentile(List<Double> sorted, double share) {
        return sorted.isEmpty() ? 0 : sorted.get(Math.min(sorted.size() - 1, (int) Math.ceil(share * sorted.size()) - 1));
    }
    private OpenEndedness() { }
}
