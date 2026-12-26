package obtuseloot.ecology;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;

/**
 * Looks into one run of the modeled world, to see why items lead players as often as they do. Nothing here is judged.
 * Arguments: world, turns, seed, then the arms. Counts are from the last third and per 1,000 player turns. Counting reads
 * senses that the experiment does not read, which can clear a mark, so compare runs of this tool with each other only.
 */
final class ModeledWorldLook {
    public static void main(String[] args) {
        int turns = Integer.parseInt(args[1]);
        long seed = Long.parseLong(args[2]);
        for (int a = 3; a < args.length; a++) {
            var arm = ModeledWorld.Heredity.valueOf(args[a].toUpperCase(Locale.ROOT));
            boolean deeds = args[0].endsWith("-doing");
            var plain = switch (deeds ? args[0].substring(0, args[0].length() - "-doing".length()) : args[0]) {
                case "steady" -> ModeledWorld.Terms.steady(seed);
                case "living" -> ModeledWorld.Terms.living(seed);
                default -> ModeledWorld.Terms.changing(seed);
            };
            var terms = deeds ? plain.withDeeds() : plain;
            try (var world = new ModeledWorld(terms, arm, new double[0])) {
                world.lookFrom = turns - turns / 3;
                world.run(turns);
                double per = world.players() * (turns / 3) / 1000.0;
                System.out.printf(Locale.ROOT, "== %s %s seed %d, %d turns%n", args[0], arm, seed, turns);
                world.look.forEach((what, times) -> System.out.printf(Locale.ROOT, "%9.2f  %s%n", times / per, what));
                var led = new HashMap<String, Integer>();
                int all = 0;
                for (var credit : world.credits) if (credit.led() && credit.turn() >= world.lookFrom) { led.merge(credit.ability(), 1, Integer::sum); all++; }
                System.out.printf(Locale.ROOT, "%9.2f  trips led, by %d abilities%n", all / per, led.size());
                led.entrySet().stream().sorted(Comparator.comparingInt((java.util.Map.Entry<String, Integer> entry) -> -entry.getValue())).limit(Integer.getInteger("obtuseloot.lookTop", 15))
                        .forEach(entry -> System.out.printf(Locale.ROOT, "%9.2f  %s%n", entry.getValue() / per, world.programs.getOrDefault(entry.getKey(), entry.getKey())));
                System.out.println(world.wornNow());
                // What selection saw: the items born in the last third against the parents of those births, each counted per child.
                var born = world.births.stream().filter(birth -> birth.turn() >= world.lookFrom).toList();
                var byItem = new HashMap<Integer, ModeledWorld.Birth>();
                for (var birth : world.births) byItem.put(birth.item(), birth);
                var parents = born.stream().filter(birth -> birth.parent() >= 0).map(birth -> byItem.get(birth.parent())).toList();
                var ledBy = new HashMap<Integer, Integer>(); var creditBy = new HashMap<Integer, Integer>();
                for (var credit : world.credits) { creditBy.merge(credit.item(), 1, Integer::sum); if (credit.led()) ledBy.merge(credit.item(), 1, Integer::sum); }
                System.out.printf(Locale.ROOT, "births in the last third: %d, %.0f%% with a parent; %d different parents; credits %d, %.0f%% of them for a trip the item led%n", born.size(), 100.0 * parents.size() / born.size(),
                        parents.stream().map(ModeledWorld.Birth::item).distinct().count(), world.credits.stream().filter(credit -> credit.turn() >= world.lookFrom).count(),
                        100.0 * world.credits.stream().filter(credit -> credit.turn() >= world.lookFrom && credit.led()).count() / Math.max(1, world.credits.stream().filter(credit -> credit.turn() >= world.lookFrom).count()));
                for (var group : java.util.List.of(born, parents)) {
                    double items = group.size(), readings = 0, nearest = 0, range = 0, trips = 0, credit = 0, scan = 0, senses = 0, abilities = 0;
                    for (var birth : group) {
                        trips += ledBy.getOrDefault(birth.item(), 0); credit += creditBy.getOrDefault(birth.item(), 0); abilities += birth.abilities().size();
                        for (String id : birth.abilities()) if (world.programs.containsKey(id)) {
                            var sense = obtuseloot.abilities.sense.Sense.parse(world.programs.get(id));
                            senses++;
                            if (sense.input() == obtuseloot.abilities.AbilityTrigger.ON_WORLD_SCAN) scan++;
                            for (var reading : sense.tell()) {
                                readings++;
                                if (!reading.of().steps().isEmpty() && reading.of().steps().getLast() instanceof obtuseloot.abilities.sense.Sense.Nearest near) { nearest++; range += near.range(); }
                            }
                        }
                    }
                    System.out.printf(Locale.ROOT, "  %s: %.2f abilities, %.2f senses, %.0f%% of senses listen to travelling, %.2f readings an item, %.2f that end at the nearest of a kind with mean range %.2f; over its life an item got %.2f credits and led %.2f trips%n",
                            group == born ? "born   " : "parents", abilities / items, senses / items, 100 * scan / Math.max(1, senses), readings / items, nearest / items, range / Math.max(1, nearest), credit / items, trips / items);
                }
                // The range of the reading that led each trip, against the ranges that exist.
                var range = java.util.regex.Pattern.compile("range=(\\d+)");
                int[] ledAt = new int[11], bornAt = new int[11];
                for (var credit : world.credits) if (credit.led() && credit.turn() >= world.lookFrom) {
                    var found = range.matcher(credit.form().place());
                    int last = 0;
                    while (found.find()) last = Integer.parseInt(found.group(1));
                    ledAt[last]++;
                }
                for (var birth : born) for (String id : birth.abilities()) if (world.programs.containsKey(id))
                    for (var reading : obtuseloot.abilities.sense.Sense.parse(world.programs.get(id)).tell())
                        if (!reading.of().steps().isEmpty() && reading.of().steps().getLast() instanceof obtuseloot.abilities.sense.Sense.Nearest near) bornAt[near.range()]++;
                double ledAll = java.util.Arrays.stream(ledAt).sum(), bornAll = java.util.Arrays.stream(bornAt).sum();
                var line = new StringBuilder("trips led per reading that exists, by its range (1 = as many as its share of readings):");
                for (int r = 1; r <= 10; r++) line.append(String.format(Locale.ROOT, " %d: %.2f (%.0f%% of readings)", r, ledAt[r] / ledAll / Math.max(1e-9, bornAt[r] / bornAll), 100 * bornAt[r] / bornAll));
                System.out.println(line + String.format(Locale.ROOT, "; %.0f%% of trips were led by a place without a search", 100 * ledAt[0] / ledAll));
                // Is leading inherited? Children grouped by how many trips their parent led in its whole life, and by its coincidental credits.
                double[] children = new double[4], childLed = new double[4], childrenC = new double[4], childLedC = new double[4];
                for (var birth : born) if (birth.parent() >= 0 && birth.turn() < turns - 600) {
                    int parentLed = Math.min(3, ledBy.getOrDefault(birth.parent(), 0)), parentOther = Math.min(3, creditBy.getOrDefault(birth.parent(), 0) - ledBy.getOrDefault(birth.parent(), 0));
                    children[parentLed]++; childLed[parentLed] += ledBy.getOrDefault(birth.item(), 0);
                    if (parentLed == 0) { childrenC[parentOther]++; childLedC[parentOther] += ledBy.getOrDefault(birth.item(), 0); }
                }
                var inherited = new StringBuilder("children by the trips their parent led (0, 1, 2, 3 or more): share of births");
                double total = java.util.Arrays.stream(children).sum();
                for (int k = 0; k < 4; k++) inherited.append(String.format(Locale.ROOT, " %.0f%%", 100 * children[k] / total));
                inherited.append("; trips each child led");
                for (int k = 0; k < 4; k++) inherited.append(String.format(Locale.ROOT, " %.2f", childLed[k] / Math.max(1, children[k])));
                inherited.append("; children of parents that led nothing, by the parent's other credits (0, 1, 2, 3 or more): trips each child led");
                for (int k = 0; k < 4; k++) inherited.append(String.format(Locale.ROOT, " %.2f (%.0f%%)", childLedC[k] / Math.max(1, childrenC[k]), 100 * childrenC[k] / total));
                System.out.println(inherited);
                var sixths = new int[6];
                for (var credit : world.credits) if (credit.led()) sixths[Math.min(5, credit.turn() * 6 / turns)]++;
                System.out.println("trips led in each sixth of the run: " + java.util.Arrays.stream(sixths).mapToObj(times -> String.format(Locale.ROOT, "%.2f", times / (world.players() * (turns / 6) / 1000.0))).toList());
            }
        }
    }
}
