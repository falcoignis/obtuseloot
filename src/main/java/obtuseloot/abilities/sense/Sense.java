package obtuseloot.abilities.sense;

import obtuseloot.abilities.AbilityTrigger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * An ability made of inherited parts: on {@code input}, if every condition holds, tell each reading. None of the lists
 * has a fixed length, so there is no list of all possible senses.
 */
public record Sense(AbilityTrigger input, List<Condition> when, List<Reading> tell) {
    public static final int TICKS_PER_PART = 20;
    /** Remembers the place instead of telling something about it. */
    public static final String REMEMBER = "remember";
    public static final String WHERE = "where", KIND = "kind";

    public enum Origin { HOLDER, TARGET, MARK }
    public enum Side {
        UP(0, 1, 0), DOWN(0, -1, 0), NORTH(0, 0, -1), EAST(1, 0, 0), SOUTH(0, 0, 1), WEST(-1, 0, 0);
        final int x, y, z;
        Side(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    }
    /** A kind of thing, optionally only in some state: {@code wheat[age=7]}. */
    public record Kind(String name, SortedMap<String, String> state) {
        public Kind { state = Collections.unmodifiableSortedMap(new TreeMap<>(state)); }
        public boolean fits(Thing thing) {
            return thing.kind().equals(name) && state.entrySet().stream().allMatch(entry -> entry.getValue().equals(thing.state().get(entry.getKey())));
        }
    }
    public sealed interface Step { }
    public record Beside(Side side) implements Step { }
    public record Nearest(Kind kind, int range) implements Step {
        public Nearest { if (range < 1 || range > MAX_RANGE) throw new IllegalArgumentException("Range out of bounds"); }
        /** A mark shows from farther away than what it is on. Looking one up reads no blocks. */
        public int reach() { return kind.name().startsWith(Thing.MARK_OF) ? range * MARK_REACH : range; }
    }
    /** How far a block search may reach; it reads every block in that cube, on the server thread. */
    public static final int MAX_RANGE = 10;
    private static final int MARK_REACH = 6;
    public record Place(Origin origin, List<Step> steps) {
        public Place { steps = List.copyOf(steps); }
        int size() {
            return steps.stream().mapToInt(step -> step instanceof Nearest near
                    ? 1 + near.kind().state().size() + Math.ceilDiv(near.range(), 4) : 1).sum();
        }
    }
    public record Reading(Place of, String property) {
        int size() { return 1 + of.size(); }
    }
    public enum Test { IS, NOT, ABOVE, BELOW }
    public record Condition(Reading of, Test test, String value) {
        boolean holds(String actual) {
            if (actual == null) return false;
            return switch (test) {
                case IS -> actual.equals(value);
                case NOT -> !actual.equals(value);
                case ABOVE -> number(actual) > number(value);
                case BELOW -> number(actual) < number(value);
            };
        }
        /** NaN compares false, so an order between words never holds. */
        private static double number(String text) { return text.matches("-?[0-9]{1,9}") ? Integer.parseInt(text) : Double.NaN; }
    }
    /** What was told, what it was about, and the place to remember, if any. */
    public record Report(String text, List<Thing> about, Thing remember, int parts) { }

    public Sense {
        java.util.Objects.requireNonNull(input);
        when = List.copyOf(when); tell = List.copyOf(tell);
        if (tell.isEmpty()) throw new IllegalArgumentException("A sense tells something");
    }

    /** How many parts it has; four blocks of reach count as one. */
    public int size() {
        return 1 + when.stream().mapToInt(condition -> 1 + condition.of().size()).sum() + tell.stream().mapToInt(Reading::size).sum();
    }

    /** Null when a condition fails or nothing it names is there. */
    public Report sense(Surroundings around) {
        var found = new HashMap<Place, Optional<Thing>>();
        for (var condition : when) if (!condition.holds(read(condition.of(), around, found))) return null;
        Thing holder = around.holder(), remember = null;
        var facts = new LinkedHashMap<String, List<String>>();
        var about = new LinkedHashMap<String, Thing>();
        // Every part that had something to tell costs a second of recovery. What stays silent costs nothing, or every new
        // part would slow down those that already work.
        int parts = 1;
        for (var reading : tell) {
            String value = reading.property().equals(REMEMBER) ? "" : read(reading, around, found);
            Thing thing = find(reading.of(), around, found);
            if (value == null || thing == null) continue;
            parts += reading.size();
            if (reading.property().equals(REMEMBER)) remember = thing;
            else if (!thing.id().equals(holder.id())) about.put(thing.id(), thing);
            var told = facts.computeIfAbsent(thing.id().equals(holder.id()) ? "" : label(thing.kind()), ignored -> new ArrayList<>());
            // Hearing of something without the way to it helps nobody, so whatever a sense finds is told with it.
            if (!reading.property().equals(REMEMBER) && found(reading.of()) && !thing.id().equals(holder.id())) {
                String way = way(thing, holder);
                if (!told.contains(way)) told.add(way);
            }
            String fact = reading.property().equals(REMEMBER) && !thing.id().equals(holder.id()) ? "marked" : words(reading.property(), value);
            if (!fact.isEmpty() && !told.contains(fact)) told.add(fact);
        }
        if (facts.isEmpty()) return null;
        String text = facts.entrySet().stream().map(entry -> entry.getKey().isEmpty() || entry.getValue().isEmpty()
                ? entry.getKey() + String.join(", ", entry.getValue())
                : entry.getKey() + " " + String.join(", ", entry.getValue())).collect(Collectors.joining(" | "));
        return new Report(text, List.copyOf(about.values()), remember, parts);
    }

    private static String read(Reading reading, Surroundings around, Map<Place, Optional<Thing>> found) {
        Thing thing = find(reading.of(), around, found);
        if (thing == null) return null;
        Thing holder = around.holder();
        return switch (reading.property()) {
            case KIND -> thing.kind();
            // Where the holder stands is no news to them.
            case WHERE -> thing.id().equals(holder.id()) ? null : way(thing, holder);
            default -> thing.state().get(reading.property());
        };
    }
    private static String way(Thing thing, Thing holder) {
        String way = Thing.way(thing.x() - holder.x(), thing.y() - holder.y(), thing.z() - holder.z());
        return way.isEmpty() ? "right here" : way;
    }
    /** Anything but the holder and what they clicked or met. */
    private static boolean found(Place place) { return place.origin() == Origin.MARK || !place.steps().isEmpty(); }

    private static Thing find(Place place, Surroundings around, Map<Place, Optional<Thing>> found) {
        var known = found.get(place);
        if (known != null) return known.orElse(null);
        Thing thing;
        if (place.steps().isEmpty()) thing = switch (place.origin()) {
            case HOLDER -> around.holder(); case TARGET -> around.target(); case MARK -> around.mark(); };
        else {
            int last = place.steps().size() - 1;
            Thing from = find(new Place(place.origin(), place.steps().subList(0, last)), around, found);
            thing = from == null ? null : switch (place.steps().get(last)) {
                case Beside beside -> around.at(from.x() + beside.side().x, from.y() + beside.side().y, from.z() + beside.side().z);
                case Nearest near -> around.nearest(from, near);
            };
        }
        found.put(place, Optional.ofNullable(thing));
        return thing;
    }

    // ------------------------------------------------------------------ words for players

    static String label(String name) { return name.replace('_', ' '); }

    private static String words(String property, String value) {
        return switch (property) {
            case KIND -> "";
            case WHERE, "name" -> value;
            case REMEMBER -> "remembered";
            default -> switch (value) {
                case "true" -> label(property);
                case "false" -> "not " + label(property);
                default -> label(property) + " " + label(value);
            };
        };
    }

    /** Named after what it looks for, such as "Wheat Sense". */
    public String name() {
        var reading = tell.getFirst();
        for (int at = reading.of().steps().size() - 1; at >= 0; at--)
            if (reading.of().steps().get(at) instanceof Nearest near) return title(near.kind().name().startsWith(Thing.MARK_OF)
                    ? near.kind().name().substring(Thing.MARK_OF.length()) + "_mark" : near.kind().name());
        return reading.property().equals(REMEMBER) ? title("path") : reading.of().origin() == Origin.MARK ? title("return")
                : reading.property().equals(KIND) ? title("name") : title(reading.property());
    }
    private static String title(String word) {
        return java.util.Arrays.stream(word.split("_")).filter(part -> !part.isEmpty())
                .map(part -> part.substring(0, 1).toUpperCase(Locale.ROOT) + part.substring(1)).collect(Collectors.joining(" ")) + " Sense";
    }

    /** One line telling a player when it works and what it tells. */
    public String describe() {
        var places = new LinkedHashMap<Place, List<String>>();
        for (var reading : tell) {
            var asked = places.computeIfAbsent(reading.of(), ignored -> new ArrayList<>());
            if (found(reading.of()) && !reading.property().equals(REMEMBER) && !asked.contains("where it is")) asked.add("where it is");
            String what = switch (reading.property()) { case KIND -> "what it is"; case WHERE -> "where it is"; case REMEMBER -> reading.of().steps().isEmpty() && reading.of().origin() == Origin.HOLDER ? "remembers the place" : "marks it for other artifacts"; default -> label(reading.property()); };
            if (!asked.contains(what)) asked.add(what);
        }
        String told = places.entrySet().stream().map(entry -> describe(entry.getKey()) + " (" + String.join(", ", entry.getValue()) + ")").collect(Collectors.joining("; "));
        String only = when.stream().map(condition -> describe(condition.of().of()) + ": " + (condition.of().property().equals(KIND) ? "" : label(condition.of().property()) + " ")
                + switch (condition.test()) { case IS -> ""; case NOT -> "not "; case ABOVE -> "above "; case BELOW -> "below "; } + label(condition.value())).collect(Collectors.joining(" and "));
        return cue() + ": " + told + (only.isEmpty() ? "" : ". Only if " + only) + ".";
    }
    private String cue() {
        return switch (input) {
            case ON_BLOCK_INSPECT -> "Hold it and right-click a block";
            case ON_ENTITY_INSPECT -> "Hold it and right-click a creature";
            case ON_BLOCK_HARVEST -> "When you harvest a crop";
            case ON_PLAYER_WITNESS -> "When someone shares your chunk";
            default -> "As you travel";
        };
    }
    private String describe(Place place) {
        String text = switch (place.origin()) {
            case HOLDER -> "you";
            case MARK -> "the remembered place";
            case TARGET -> switch (input) { case ON_ENTITY_INSPECT -> "that creature"; case ON_PLAYER_WITNESS -> "that player"; default -> "that block"; };
        };
        for (Step step : place.steps()) text = switch (step) {
            case Beside beside -> "the block " + (beside.side() == Side.UP ? "above" : beside.side() == Side.DOWN ? "below"
                    : beside.side().name().toLowerCase(Locale.ROOT) + " of") + " " + text;
            case Nearest near -> "the nearest " + label(near.kind().name()) + (near.kind().state().isEmpty() ? "" : " with "
                    + near.kind().state().entrySet().stream().map(entry -> words(entry.getKey(), entry.getValue())).collect(Collectors.joining(", ")))
                    + " within " + near.reach() + (near.reach() == 1 ? " block of " : " blocks of ") + text;
        };
        return text;
    }

    // ------------------------------------------------------------------ inherited and saved form

    private static final Pattern PLACE = Pattern.compile("(holder|target|mark)((?:/[a-z0-9_:\\[\\]=,-]+)*)\\.([a-z0-9_-]+)");
    private static final Pattern NEAR = Pattern.compile("near:([a-z0-9_]+)\\[([a-z0-9_=,-]*)]:([0-9]{1,2})");

    /** One line holding every part, for example {@code on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where}. */
    public String encode() {
        return input.name().toLowerCase(Locale.ROOT)
                + (when.isEmpty() ? "" : " when " + when.stream().map(condition -> encode(condition.of()) + " "
                + condition.test().name().toLowerCase(Locale.ROOT) + " " + condition.value()).collect(Collectors.joining(" & ")))
                + " tell " + tell.stream().map(Sense::encode).collect(Collectors.joining(" + "));
    }
    private static String encode(Reading reading) {
        var text = new StringBuilder(reading.of().origin().name().toLowerCase(Locale.ROOT));
        for (Step step : reading.of().steps()) text.append('/').append(switch (step) {
            case Beside beside -> beside.side().name().toLowerCase(Locale.ROOT);
            case Nearest near -> "near:" + near.kind().name() + "[" + Thing.pairs(near.kind().state()) + "]:" + near.range();
        });
        return text.append('.').append(reading.property()).toString();
    }

    /** Throws on anything {@link #encode()} would not write. */
    public static Sense parse(String text) {
        String[] halves = text.split(" tell ", -1);
        if (halves.length != 2) throw new IllegalArgumentException("Not a sense: " + text);
        String[] head = halves[0].split(" when ", -1);
        if (head.length > 2) throw new IllegalArgumentException("Not a sense: " + text);
        var when = new ArrayList<Condition>();
        if (head.length == 2) for (String part : head[1].split(" & ", -1)) {
            String[] words = part.split(" ", -1);
            if (words.length != 3 || !words[2].matches("[a-z0-9_-]+")) throw new IllegalArgumentException("Not a condition: " + part);
            when.add(new Condition(reading(words[0]), Test.valueOf(words[1].toUpperCase(Locale.ROOT)), words[2]));
        }
        var tell = new ArrayList<Reading>();
        for (String part : halves[1].split(" \\+ ", -1)) tell.add(reading(part));
        return new Sense(AbilityTrigger.valueOf(head[0].toUpperCase(Locale.ROOT)), when, tell);
    }
    private static Reading reading(String text) {
        var match = PLACE.matcher(text);
        if (!match.matches()) throw new IllegalArgumentException("Not a reading: " + text);
        var steps = new ArrayList<Step>();
        if (!match.group(2).isEmpty()) for (String step : match.group(2).substring(1).split("/", -1)) {
            var near = NEAR.matcher(step);
            steps.add(near.matches() ? new Nearest(new Kind(near.group(1), Thing.state(near.group(2))), Integer.parseInt(near.group(3)))
                    : new Beside(Side.valueOf(step.toUpperCase(Locale.ROOT))));
        }
        return new Reading(new Place(Origin.valueOf(match.group(1).toUpperCase(Locale.ROOT)), steps), match.group(3));
    }
}
