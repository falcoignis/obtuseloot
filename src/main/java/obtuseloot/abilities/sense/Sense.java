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
 * has a fixed length, so there is no list of all possible senses. A reading may also do something to the place it names
 * instead of telling of it: what a base ability does, borrowed by name ({@link #DO}).
 */
public record Sense(AbilityTrigger input, List<Condition> when, List<Reading> tell) {
    public static final int TICKS_PER_PART = 20;
    /** Remembers the place instead of telling something about it. */
    public static final String REMEMBER = "remember";
    public static final String WHERE = "where", KIND = "kind";
    /** A property that begins with this does what the base ability of that name does, to the place: {@code do-kindle}. */
    public static final String DO = "do-";
    /** Something a base ability can do for an evolved one; {@code self} when it is done to the holder and not to a thing. */
    public record Skill(String name, Reach reach) { }
    /**
     * What a borrowed act may be done to. By itself an item does something only to its holder. Anything done to the world
     * needs the holder's click: a creature must be the one clicked, a block may be one the sense found from there.
     */
    public enum Reach {
        HOLDER, CLICKED, FOUND;
        public boolean at(Place place) {
            boolean bare = place.steps().isEmpty();
            return switch (this) {
                case HOLDER -> bare && place.origin() == Origin.HOLDER;
                case CLICKED -> bare && place.origin() == Origin.TARGET;
                // A mark or a remembered place is nothing one can do something to, nor is what is found from one.
                case FOUND -> !(bare && place.origin() == Origin.HOLDER) && place.origin() != Origin.MARK
                        && place.steps().stream().noneMatch(step -> step instanceof Nearest near && near.kind().name().startsWith(Thing.MARK_OF));
            };
        }
        public boolean on(AbilityTrigger input) {
            return switch (this) { case HOLDER -> true; case CLICKED -> input == AbilityTrigger.ON_ENTITY_INSPECT; case FOUND -> click(input); };
        }
        /** Whether a sense with this input can ever do it there. What is done to a block is never done to the creature that was clicked. */
        public boolean can(Place place, AbilityTrigger input) {
            return at(place) && on(input) && !(this == FOUND && input == AbilityTrigger.ON_ENTITY_INSPECT && place.steps().isEmpty());
        }
    }
    /** The inputs by which a holder asks for something. */
    public static boolean click(AbilityTrigger input) { return input == AbilityTrigger.ON_BLOCK_INSPECT || input == AbilityTrigger.ON_ENTITY_INSPECT; }
    /** What would be done now: said like "lit the campfire", costing the base ability's recovery in ticks, done by {@code commit}. */
    public record Act(String name, Thing at, String done, long ticks, Runnable commit) { }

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
        /** The base ability whose act this does, or null when it only tells. */
        public String act() { return property.startsWith(DO) ? property.substring(DO.length()) : null; }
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
    public record Report(String text, List<Thing> about, Thing remember, int parts, List<Act> acts) {
        /** What the acts cost on top of the parts. */
        public long extraTicks() { return acts.stream().mapToLong(Act::ticks).sum(); }
    }

    public Sense {
        java.util.Objects.requireNonNull(input);
        when = List.copyOf(when); tell = List.copyOf(tell);
        if (tell.isEmpty()) throw new IllegalArgumentException("A sense tells something");
    }

    /** How many parts it has; four blocks of reach count as one. */
    public int size() {
        return 1 + when.stream().mapToInt(condition -> 1 + condition.of().size()).sum() + tell.stream().mapToInt(Reading::size).sum();
    }

    /**
     * How many characters are told at one time above the hotbar, names included. That line does not wrap: at the usual
     * interface size a screen shows about this much of it, and a longer one runs off both edges. A player sees one such
     * line at a time, so the senses of all worn items that speak at the same moment share it, joined by {@link #BETWEEN}.
     * Chat wraps, so what a click asked for is told in full.
     */
    public static final int LINE = 80;
    /** Stands between what two senses tell on one line. */
    public static final String BETWEEN = " \u00b7 ";

    /** Null when a condition fails or nothing it names is there. */
    public Report sense(Surroundings around) {
        var found = new HashMap<Place, Optional<Thing>>();
        for (var condition : when) if (!condition.holds(read(condition.of(), around, found))) return null;
        Thing holder = around.holder(), remember = null;
        var facts = new LinkedHashMap<String, List<String>>();
        var about = new LinkedHashMap<String, Thing>();
        // Every part that had something to tell costs a second of recovery. What stays silent costs nothing, or every new
        // part would slow down those that already work.
        int parts = 1, length = 0, room = click(input) ? Integer.MAX_VALUE : -1, taken = click(input) ? 0 : around.taken();
        boolean any = false, full = false;
        var acts = new ArrayList<Act>();
        for (var reading : tell) {
            boolean does = reading.act() != null || reading.property().equals(REMEMBER);
            // Once something found no room, the line is closed: nothing more is told, and nobody searches for it.
            if (full && !does) continue;
            String value = does ? "" : read(reading, around, found);
            Thing thing = find(reading.of(), around, found);
            if (value == null || thing == null) continue;
            // Doing costs what the base ability costs, and nothing when there is nothing to do. One firing does one thing:
            // each act is weighed against the world as it is now, and two of them could spend the same health or food twice.
            Act act = reading.act() == null || !acts.isEmpty() ? null : around.act(reading.act(), thing);
            if (reading.act() != null && act == null) continue;
            String subject = thing.id().equals(holder.id()) ? "" : label(thing.kind());
            var news = new ArrayList<String>(2);
            // Hearing of something without the way to it helps nobody, so whatever a sense finds is told with it.
            if (!reading.property().equals(REMEMBER) && found(reading.of()) && !thing.id().equals(holder.id())) news.add(way(thing, holder));
            String fact = act != null ? act.done() : reading.property().equals(REMEMBER) && !thing.id().equals(holder.id()) ? "marked" : words(reading.property(), value);
            if (!fact.isEmpty() && !news.contains(fact)) news.add(fact);
            // What a holder is, they know.
            if (subject.isEmpty() && news.isEmpty()) continue;
            var told = facts.get(subject);
            if (told != null) news.removeAll(told);
            int more = news.stream().mapToInt(String::length).sum() + 2 * Math.max(0, news.size() - 1);
            if (told == null) more += (facts.isEmpty() ? 0 : 3) + subject.length() + (subject.isEmpty() || news.isEmpty() ? 0 : 1);
            else if (!news.isEmpty()) more += told.isEmpty() ? 1 : 2;
            // What stands first in a sense comes first, and the first thing on an empty line is told however long it is.
            boolean fits = !full;
            if (fits && more > 0 && (!facts.isEmpty() || taken > 0)) {
                if (room < 0) room = Math.max(0, LINE - name().length() - 2 - (taken > 0 ? taken + BETWEEN.length() : 0));
                fits = length + more <= room;
            }
            if (!fits) full = true;
            // What found no room is not told, costs nothing and earns nothing. What a sense does, it does without a word.
            if (!fits && !does) continue;
            any = true;
            parts += reading.size();
            if (act != null) acts.add(act);
            if (reading.property().equals(REMEMBER)) remember = thing;
            else if (!thing.id().equals(holder.id())) about.put(thing.id(), thing);
            if (!fits) continue;
            length += more;
            if (told == null) facts.put(subject, news); else told.addAll(news);
        }
        if (!any) return null;
        String text = facts.entrySet().stream().map(entry -> entry.getKey().isEmpty() || entry.getValue().isEmpty()
                ? entry.getKey() + String.join(", ", entry.getValue())
                : entry.getKey() + " " + String.join(", ", entry.getValue())).collect(Collectors.joining(" | "));
        return new Report(text, List.copyOf(about.values()), remember, parts, List.copyOf(acts));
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

    /** Named after what it looks for, such as "Wheat Sense", or after what it does and to what, such as "Campfire Kindle Reflex". */
    public String name() {
        var doing = tell.stream().filter(part -> part.act() != null).findFirst().orElse(null);
        if (doing != null) {
            String to = doing.of().steps().reversed().stream().filter(Nearest.class::isInstance).map(step -> ((Nearest) step).kind().name())
                    .map(kind -> kind.startsWith(Thing.MARK_OF) ? kind.substring(Thing.MARK_OF.length()) : kind).findFirst().orElse("");
            return title(to + "_" + doing.act(), "Reflex");
        }
        var reading = tell.getFirst();
        for (int at = reading.of().steps().size() - 1; at >= 0; at--)
            if (reading.of().steps().get(at) instanceof Nearest near) return title(near.kind().name().startsWith(Thing.MARK_OF)
                    ? near.kind().name().substring(Thing.MARK_OF.length()) + "_mark" : near.kind().name());
        return reading.property().equals(REMEMBER) ? title("path") : reading.of().origin() == Origin.MARK ? title("return")
                : reading.property().equals(KIND) ? title("name") : title(reading.property());
    }
    private static String title(String word) { return title(word, "Sense"); }
    private static String title(String word, String what) {
        return java.util.Arrays.stream(word.split("_")).filter(part -> !part.isEmpty())
                .map(part -> part.substring(0, 1).toUpperCase(Locale.ROOT) + part.substring(1)).collect(Collectors.joining(" ")) + " " + what;
    }

    /** One line telling a player when it works and what it tells. */
    public String describe() { return describe(act -> title(act, "").trim()); }
    /** {@code named} gives the name players know a base ability by, or null for one that is gone. */
    public String describe(java.util.function.UnaryOperator<String> named) {
        var places = new LinkedHashMap<Place, List<String>>();
        for (var reading : tell) {
            var asked = places.computeIfAbsent(reading.of(), ignored -> new ArrayList<>());
            if (found(reading.of()) && !reading.property().equals(REMEMBER) && !asked.contains("where it is")) asked.add("where it is");
            String borrowed = reading.act() == null ? null : named.apply(reading.act());
            String what = reading.act() != null ? borrowed == null ? "an ability this server no longer has"
                    : "uses " + borrowed + (found(reading.of()) || reading.of().origin() != Origin.HOLDER ? " on it" : "") + " if it can" : switch (reading.property()) { case KIND -> "what it is"; case WHERE -> "where it is"; case REMEMBER -> reading.of().steps().isEmpty() && reading.of().origin() == Origin.HOLDER ? "remembers the place" : "marks it for other artifacts"; default -> label(reading.property()); };
            if (!asked.contains(what)) asked.add(what);
        }
        String told = places.entrySet().stream().map(entry -> describe(entry.getKey()) + " (" + String.join(", ", entry.getValue()) + ")").collect(Collectors.joining("; "));
        String only = when.stream().map(condition -> describe(condition.of().of()) + ": " + (condition.of().property().equals(KIND) ? "" : label(condition.of().property()) + " ")
                + switch (condition.test()) { case IS -> ""; case NOT -> "not "; case ABOVE -> "above "; case BELOW -> "below "; } + label(condition.value())).collect(Collectors.joining(" and "));
        return cue() + ": " + told + (only.isEmpty() ? "" : ". Only if " + only) + ".";
    }
    /** A sense that looks at more places than this is told in short on its item, where every line counts. */
    public static final int PLACES_IN_FULL = 3;
    /**
     * What an item says of this sense: {@link #describe} while that is short. A longer sense names the first kinds of
     * thing it looks for, which are those it tells of first, and says how many more there are; {@code more} tells where to
     * read all of it.
     */
    public String brief(java.util.function.UnaryOperator<String> named, String more) {
        var places = tell.stream().map(Reading::of).distinct().toList();
        var kinds = places.stream().map(Sense::sought).filter(java.util.Objects::nonNull).distinct().toList();
        if (places.size() <= PLACES_IN_FULL) return describe(named);
        // Every place counts once, and those that look for the same kind of thing count as one.
        int others = (int) places.stream().filter(place -> sought(place) == null).count() + kinds.size() - Math.min(PLACES_IN_FULL, kinds.size());
        var acts = tell.stream().map(Reading::act).filter(java.util.Objects::nonNull).map(named).filter(java.util.Objects::nonNull).distinct().toList();
        return cue() + (kinds.isEmpty() ? ": tells of " + places.size() + " places"
                : ": looks for " + String.join(", ", kinds.subList(0, Math.min(PLACES_IN_FULL, kinds.size()))) + (others > 0 ? " and " + others + " more" : "")) + (acts.isEmpty() ? "" : ", and can use " + String.join(", ", acts))
                + (when.isEmpty() ? "" : ", under " + when.size() + (when.size() == 1 ? " condition" : " conditions")) + ". " + more;
    }
    /** The kind of thing a place ends at, in a player's words, or null when it ends at nothing that is searched for. */
    private static String sought(Place place) {
        return !place.steps().isEmpty() && place.steps().getLast() instanceof Nearest near ? label(near.kind().name()) : null;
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
