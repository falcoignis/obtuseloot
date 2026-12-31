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
public record Sense(AbilityTrigger input, Pace pace, List<Condition> when, List<Reading> tell) {
    public Sense(AbilityTrigger input, List<Condition> when, List<Reading> tell) { this(input, Pace.SHARED, when, tell); }
    /**
     * What it does, apart from how strongly, under what condition and how often: the occasion, and each act with whom
     * it is done to and the way it is done ("on_hurt: holder push up"). Null for an ability that only tells or shows.
     * Abilities with the same deed differ in numbers, conditions and pace only.
     */
    public String deed(java.util.function.Predicate<Reading> shows) {
        var acts = new java.util.TreeSet<String>();
        for (var reading : tell) if (reading.act() != null && !shows.test(reading)) acts.add(done(reading));
        return acts.isEmpty() ? null : input.name().toLowerCase(Locale.ROOT) + ": " + String.join(" + ", acts);
    }
    /** The same of the acts at these places of {@link #tell} alone, as when the others found nothing to do this time. Null for none. */
    public String deed(java.util.Collection<Integer> parts) {
        return parts.isEmpty() ? null : input.name().toLowerCase(Locale.ROOT) + ": " + parts.stream().map(part -> done(tell.get(part))).distinct().collect(java.util.stream.Collectors.joining(" + "));
    }
    private static String done(Reading act) {
        var words = new StringBuilder(act.of().steps().isEmpty() && act.of().origin() == Origin.HOLDER ? "holder " : "other ").append(act.act());
        for (String arg : act.args()) if (arg.matches("[a-z_]+")) words.append(' ').append(arg);
        return words.toString();
    }
    public static final int TICKS_PER_PART = 20;
    /** Remembers the place instead of telling something about it. */
    public static final String REMEMBER = "remember";
    public static final String WHERE = "where", KIND = "kind";
    /** A property that begins with this does what the base ability of that name does, to the place: {@code do-kindle}. */
    public static final String DO = "do-";
    /**
     * Something an evolved ability can do: what a base ability does, or one of the plain acts the plugin has. An act that
     * {@code spends} draws on something of its holder's, such as health or food. One that is only a {@code show} changes
     * nothing: it costs nothing and earns nothing. {@code keeps}: it can also last for as long as the item is worn.
     */
    public record Skill(String name, java.util.Set<Reach> reaches, List<Dial> dials, boolean spends, boolean show, boolean keeps) {
        public Skill {
            if (!name.matches("[a-z0-9_]+") || reaches.isEmpty()) throw new IllegalArgumentException("Not a skill: " + name);
            reaches = java.util.Collections.unmodifiableSet(java.util.EnumSet.copyOf(reaches)); dials = List.copyOf(dials);
        }
        /** What a base ability lends: one thing, done one way. */
        public Skill(String name, Reach reach) { this(name, java.util.Set.of(reach), List.of(), true, false, false); }
        public boolean at(Place place) { return reaches.stream().anyMatch(reach -> reach.at(place)); }
        public boolean can(Place place, AbilityTrigger input) { return reaches.stream().anyMatch(reach -> reach.can(place, input)); }
        /** The arguments as this skill reads them: one for each dial, and its first value where one is missing or unreadable. */
        public List<String> settled(List<String> args) {
            var settled = new ArrayList<String>(dials.size());
            for (int at = 0; at < dials.size(); at++) settled.add(at < args.size() && dials.get(at).reads(args.get(at)) ? args.get(at) : dials.get(at).first());
            return settled;
        }
        public String property(List<String> args) { return DO + name + settled(args).stream().map(arg -> "-" + arg).collect(Collectors.joining()); }
        /** The value of the dial of that name among {@code args}; its first value when the skill has no such dial. */
        public String value(String dial, List<String> args) {
            var settled = settled(args);
            for (int at = 0; at < dials.size(); at++) if (dials.get(at).name().equals(dial)) return settled.get(at);
            throw new IllegalArgumentException("No such dial: " + dial);
        }
        public int count(String dial, List<String> args) { return Integer.parseInt(value(dial, args)); }
    }
    /**
     * One thing about an act that offspring may vary: one of some words, or a whole number between two bounds. The words
     * are whatever the server has, such as the game's own names for its particles, so nothing here lists them.
     */
    public record Dial(String name, List<String> words, int least, int most) {
        public Dial {
            words = List.copyOf(words);
            if (words.isEmpty() ? least > most || least < 0 : words.stream().anyMatch(word -> !word.matches("[a-z0-9_.]+"))) throw new IllegalArgumentException("Not a dial: " + name);
        }
        public static Dial of(String name, List<String> words) { return new Dial(name, words, 0, 0); }
        public static Dial count(String name, int least, int most) { return new Dial(name, List.of(), least, most); }
        public boolean reads(String arg) {
            return words.isEmpty() ? arg.matches("[0-9]{1,6}") && Integer.parseInt(arg) >= least && Integer.parseInt(arg) <= most : words.contains(arg);
        }
        public String first() { return words.isEmpty() ? Integer.toString(least) : words.getFirst(); }
    }
    /**
     * What an act may be done to. By itself an item does something only to its holder, or to the holder with regard to
     * something else. Anything done to the world needs the holder's own part in it: a creature must be one the holder
     * clicked, struck or was struck by, a block may be one the sense found from a click, a projectile must be the
     * holder's own.
     */
    public enum Reach {
        /** The holder, whatever set it off. */
        HOLDER,
        /** The creature the holder clicked. */
        CLICKED,
        /** A block the sense found, when the holder asked by a click. */
        FOUND,
        /** The creature the occasion was about, when the two met in a way its guards let pass: a click, a blow given or a blow taken. */
        MET,
        /** The holder's own shot, on an occasion about it. */
        OWN,
        /** The holder, with regard to a thing that stays as it is: a leap over it, a look from it. Any thing, any occasion. */
        TOWARD,
        /**
         * The holder, and only when they asked by a click. For what would be in the way if it came by itself, such as
         * a bench that opens before their eyes: nobody wants that in answer to a blow.
         */
        ASKED;
        public boolean at(Place place) {
            boolean bare = place.steps().isEmpty();
            return switch (this) {
                case HOLDER, ASKED -> bare && place.origin() == Origin.HOLDER;
                case CLICKED, MET, OWN -> bare && place.origin() == Origin.TARGET;
                // A mark or a remembered place is nothing one can do something to, nor is what is found from one.
                case FOUND -> !(bare && place.origin() == Origin.HOLDER) && place.origin() != Origin.MARK
                        && place.steps().stream().noneMatch(step -> step instanceof Nearest near && near.kind().name().startsWith(Thing.MARK_OF));
                case TOWARD -> !(bare && place.origin() == Origin.HOLDER);
            };
        }
        public boolean on(AbilityTrigger input) {
            return switch (this) {
                case HOLDER, TOWARD -> true;
                case CLICKED -> input == AbilityTrigger.ON_ENTITY_INSPECT;
                case FOUND, ASKED -> click(input);
                case MET -> input == AbilityTrigger.ON_ENTITY_INSPECT || input == AbilityTrigger.ON_STRIKE || input == AbilityTrigger.ON_HURT || input == AbilityTrigger.ON_BLOCKED
                        || input == AbilityTrigger.ON_PROJECTILE_HIT;
                case OWN -> input == AbilityTrigger.ON_SHOOT || input == AbilityTrigger.ON_PROJECTILE_APEX || input == AbilityTrigger.ON_PROJECTILE_LAND;
            };
        }
        /** Whether a sense with this input can ever do it there. What is done to a block is never done to the creature that was clicked. */
        public boolean can(Place place, AbilityTrigger input) {
            return at(place) && on(input) && !(this == FOUND && input == AbilityTrigger.ON_ENTITY_INSPECT && place.steps().isEmpty());
        }
    }
    /** As long as the item is worn: nothing sets such an ability off, and it does what it does to its holder for as long as its conditions hold. */
    public static final AbilityTrigger WORN = AbilityTrigger.ON_WORN;
    /** Whether the occasion is about some thing: a click has what was clicked, a blow whoever was struck, a shot the shot. */
    public static boolean targeted(AbilityTrigger input) {
        return switch (input) { case ON_WORLD_SCAN, ON_SNEAK, ON_JUMP, ON_WORN -> false; default -> true; };
    }
    /** The inputs by which a holder asks for something. */
    public static boolean click(AbilityTrigger input) { return input == AbilityTrigger.ON_BLOCK_INSPECT || input == AbilityTrigger.ON_ENTITY_INSPECT; }
    /** What would be done now: said like "lit the campfire", costing the base ability's recovery in ticks, done by {@code commit}. */
    public record Act(String name, Thing at, String done, long ticks, Runnable commit, boolean spends, boolean show, boolean toward, int part) {
        /**
         * {@code toward}: it is done to the holder with regard to {@code at}, which stays as it is ({@link Reach#TOWARD}).
         * {@code part}: its place in {@link Sense#tell}, once an ability does it.
         */
        public Act { }
        public Act(String name, Thing at, String done, long ticks, Runnable commit, boolean spends, boolean show, boolean toward) { this(name, at, done, ticks, commit, spends, show, toward, -1); }
        public Act(String name, Thing at, String done, long ticks, Runnable commit, boolean spends, boolean show) { this(name, at, done, ticks, commit, spends, show, false); }
        Act by(int part) { return new Act(name, at, done, ticks, commit, spends, show, toward, part); }
        public Act(String name, Thing at, String done, long ticks, Runnable commit) { this(name, at, done, ticks, commit, true, false); }
    }
    /** What a worn ability keeps up: {@code begin} starts it and returns what ends it. Two with the same {@code key} are the same thing kept up. */
    public record Kept(String name, String key, double strength, java.util.function.Supplier<Runnable> begin) { }

    /**
     * How an ability comes back after use. With no {@code charges} it waits for the item's shared recovery, as abilities
     * always did. Otherwise it holds that many charges of its own, spends one each time it does something, and {@code by}
     * says what brings one back. More charges make each one dearer: see {@link #dearer}.
     */
    public record Pace(int charges, Refill by) {
        public static final Pace SHARED = new Pace(0, null);
        public static final int MOST = 5;
        public Pace {
            if (charges < 0 || charges > MOST || (charges == 0) != (by == null)) throw new IllegalArgumentException("Not a pace");
        }
        /** What one charge costs, given what one use costs: a fifth more for every charge beyond the first. */
        public long dearer(long ticks) { return charges <= 1 ? ticks : ticks + ticks * (charges - 1) / 5; }
    }
    public sealed interface Refill permits Wait, Deed { }
    /** A charge returns with time. {@code away}: by the clock, also while the holder is gone. Otherwise only while they play, and then twice as fast. */
    public record Wait(boolean away) implements Refill { }
    /** A charge returns for something the holder does with the item on them: an occasion, narrowed by conditions about it. */
    public record Deed(AbilityTrigger on, List<Condition> when) implements Refill {
        public Deed { java.util.Objects.requireNonNull(on); when = List.copyOf(when); }
    }
    /** The occasions that stand for something won, made or gathered, and so can bring a charge back. */
    public static final List<AbilityTrigger> DEEDS = List.of(AbilityTrigger.ON_SLAY, AbilityTrigger.ON_CRAFT, AbilityTrigger.ON_BLOCK_HARVEST,
            AbilityTrigger.ON_BLOCK_BREAK, AbilityTrigger.ON_BREED, AbilityTrigger.ON_EAT);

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
        /** The act this does, by name, or null when it only tells. What follows the name are its arguments: {@code do-push-over-3}. */
        public String act() {
            if (!property.startsWith(DO)) return null;
            int end = property.indexOf('-', DO.length());
            return end < 0 ? property.substring(DO.length()) : property.substring(DO.length(), end);
        }
        public List<String> args() {
            if (!property.startsWith(DO)) return List.of();
            int end = property.indexOf('-', DO.length());
            return end < 0 ? List.of() : List.of(property.substring(end + 1).split("-", -1));
        }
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
    /** What was told, what it was about, and the place to remember, if any. {@code named}: which parts each thing it was about came from. */
    public record Report(String text, List<Thing> about, Thing remember, int parts, List<Act> acts, Map<String, List<Integer>> named) {
        /** What the acts cost on top of the parts. */
        public long extraTicks() { return acts.stream().mapToLong(Act::ticks).sum(); }
        /** Whether it changed anything: an act that is more than a show. */
        public boolean did() { return acts.stream().anyMatch(act -> !act.show()); }
        /** Nothing but show: it told nothing, marked nothing and changed nothing. */
        public boolean showOnly() { return !acts.isEmpty() && !did() && text.isEmpty() && remember == null; }
        /**
         * The acts the holder asked for, which is what counts at once; none when nothing they asked for was done. They ask by a click. One that the
         * game had a use of its own for ({@code taken}: it opened a door, fed a cow) asked for that; it still says what
         * the item is to deal with, so what was done to the clicked thing was asked for all the same, and what happened
         * to the holder (a leap over the cow too) or anywhere else was not. {@code clicked} is only looked up when needed.
         */
        public List<Act> asked(AbilityTrigger on, boolean taken, java.util.function.Supplier<Thing> clicked) {
            if (!click(on) || !did()) return List.of();
            var thing = taken ? clicked.get() : null;
            return acts.stream().filter(act -> !act.show() && (!taken || thing != null && !act.toward() && act.at().id().equals(thing.id()))).toList();
        }
        /** Which parts stand behind it: behind {@code asked}, or behind all that was done when nothing was asked for. */
        public Parts by(List<Act> asked) {
            return new Parts((asked.isEmpty() ? acts.stream().filter(act -> !act.show()) : asked.stream()).map(Act::part).toList(), named);
        }
    }

    public Sense {
        java.util.Objects.requireNonNull(input); java.util.Objects.requireNonNull(pace);
        when = List.copyOf(when); tell = List.copyOf(tell);
        if (tell.isEmpty()) throw new IllegalArgumentException("A sense tells something");
        if (input == WORN && pace.charges() > 0) throw new IllegalArgumentException("What is kept up has no charges");
    }
    public Sense with(Pace pace) { return new Sense(input, pace, when, tell); }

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
        var named = new HashMap<String, List<Integer>>();
        for (int at = 0; at < tell.size(); at++) {
            var reading = tell.get(at);
            boolean does = reading.act() != null || reading.property().equals(REMEMBER);
            // Once something found no room, the line is closed: nothing more is told, and nobody searches for it.
            if (full && !does) continue;
            String value = does ? "" : read(reading, around, found);
            Thing thing = find(reading.of(), around, found);
            if (value == null || thing == null) continue;
            // Doing costs what the act costs, and nothing when there is nothing to do. One firing does one thing that draws
            // on its holder: each act is weighed against the world as it is now, and two of them could spend the same health
            // or food twice. What draws on nothing may come with it.
            Act act = reading.act() == null ? null : around.act(reading.act(), reading.args(), thing);
            if (reading.act() != null && (act == null || act.spends() && acts.stream().anyMatch(Act::spends))) continue;
            // Of what one body has one of at a time, an ability that names it twice does it once and pays for it once:
            // the first is not begun yet when the second is weighed, so the second would look as if it could be done.
            String single = act == null ? null : around.single(act.name());
            if (single != null && acts.stream().anyMatch(done -> single.equals(around.single(done.name())) && done.at().id().equals(act.at().id()))) continue;
            // A show is seen, not told: it takes no room on the line and is no part of what the ability costs.
            if (act != null && act.show()) { any = true; acts.add(act.by(at)); continue; }
            // So is anything else that says nothing of itself: it is done, it costs its part, and no word stands for it.
            if (act != null && act.done().isEmpty()) {
                any = true;
                parts += reading.size();
                acts.add(act.by(at));
                if (!thing.id().equals(holder.id())) name(thing, at, about, named);
                continue;
            }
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
            if (act != null) acts.add(act.by(at));
            if (reading.property().equals(REMEMBER)) remember = thing;
            else if (!thing.id().equals(holder.id())) name(thing, at, about, named);
            if (!fits) continue;
            length += more;
            if (told == null) facts.put(subject, news); else told.addAll(news);
        }
        if (!any) return null;
        String text = facts.entrySet().stream().map(entry -> entry.getKey().isEmpty() || entry.getValue().isEmpty()
                ? entry.getKey() + String.join(", ", entry.getValue())
                : entry.getKey() + " " + String.join(", ", entry.getValue())).collect(Collectors.joining(" | "));
        return new Report(text, List.copyOf(about.values()), remember, parts, List.copyOf(acts), named);
    }
    private static void name(Thing thing, int part, Map<String, Thing> about, Map<String, List<Integer>> named) {
        about.put(thing.id(), thing);
        named.computeIfAbsent(thing.id(), ignored -> new ArrayList<>()).add(part);
    }
    /** The parts that leave a mark. */
    public Parts marking() { return Parts.of(java.util.stream.IntStream.range(0, tell.size()).filter(at -> tell.get(at).property().equals(REMEMBER)).boxed().toList()); }

    /**
     * What an ability that is {@link #WORN} keeps up right now: each of its acts on the holder, while every condition
     * holds. It is asked several times a second, so it looks at nothing but the holder; whatever else such an ability
     * names is passed over.
     */
    public List<Kept> keep(Surroundings around) {
        if (input != WORN) return List.of();
        var found = new HashMap<Place, Optional<Thing>>();
        for (var condition : when) if (!self(condition.of().of()) || !condition.holds(read(condition.of(), around, found))) return List.of();
        var kept = new ArrayList<Kept>();
        for (var reading : tell) {
            if (reading.act() == null || !self(reading.of())) continue;
            var keeps = around.keep(reading.act(), reading.args());
            if (keeps != null && kept.stream().noneMatch(other -> other.key().equals(keeps.key()))) kept.add(keeps);
        }
        return kept;
    }
    public static boolean self(Place place) { return place.origin() == Origin.HOLDER && place.steps().isEmpty(); }
    /** Whether all of these hold right now. */
    public static boolean holds(List<Condition> when, Surroundings around) {
        var found = new HashMap<Place, Optional<Thing>>();
        for (var condition : when) if (!condition.holds(read(condition.of(), around, found))) return false;
        return true;
    }

    /**
     * What one use costs in ticks, as far as the ability itself says: its parts, and what {@code ticks} says each act costs.
     * This is what a charge is worth. Shows are no part of it.
     */
    public long price(java.util.function.ToLongFunction<Reading> ticks, java.util.function.Predicate<Reading> show) {
        long price = TICKS_PER_PART;
        for (var reading : tell) if (reading.act() == null || !show.test(reading)) price += (long) reading.size() * TICKS_PER_PART + (reading.act() == null ? 0 : ticks.applyAsLong(reading));
        return price;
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

    /**
     * What the catalog knows of the acts an ability borrows: how a player reads one, what it costs, and what to call it.
     * An ability can be read without one; then an act is called by its bare name.
     */
    public interface Acts {
        Acts NONE = act -> null;
        /** Such as "throws you over it" or "uses Kindle on it if it can"; null for an act the server no longer has. */
        String says(Reading act);
        /** The same where it matters what sets the ability off: what a worn ability does, it keeps up. */
        default String says(Reading act, AbilityTrigger input) { return says(act); }
        /** A word or two to name an ability after, such as "Vault"; null to use the act's own name. */
        default String noun(Reading act) { return null; }
        /** What doing it costs, in ticks of recovery. */
        default long ticks(Reading act) { return 0; }
        default boolean show(Reading act) { return false; }
        /** How many ticks of a charge one such deed pays. */
        default long pays(AbilityTrigger deed) { return 0; }
    }

    /** Named after what it looks for, such as "Wheat Sense", or after what it does and to what, such as "Campfire Kindle Reflex". */
    public String name() { return name(Acts.NONE); }
    /** With the catalog's words for what it does: "Zenith Halt and Gaze", "Mantle of Dwindling". */
    public String name(Acts acts) {
        var doing = tell.stream().filter(part -> part.act() != null).toList();
        if (!doing.isEmpty()) {
            // What changes something names the ability before what is only for show.
            var real = doing.stream().filter(part -> !acts.show(part)).toList();
            var first = (real.isEmpty() ? doing : real).getFirst();
            String to = first.of().steps().reversed().stream().filter(Nearest.class::isInstance).map(step -> ((Nearest) step).kind().name())
                    .map(kind -> kind.startsWith(Thing.MARK_OF) ? kind.substring(Thing.MARK_OF.length()) : kind).findFirst().orElse("");
            var nouns = (real.isEmpty() ? doing : real).stream().map(acts::noun).filter(java.util.Objects::nonNull).distinct().limit(2).toList();
            if (nouns.isEmpty()) return title(to + "_" + first.act(), "Reflex");
            String what = (to.isEmpty() ? "" : title(to, "")) + String.join(" and ", nouns);
            String occasion = occasion(input);
            return occasion.isEmpty() ? what + " Reflex" : occasion + " " + what;
        }
        var reading = tell.getFirst();
        for (int at = reading.of().steps().size() - 1; at >= 0; at--)
            if (reading.of().steps().get(at) instanceof Nearest near) return title(near.kind().name().startsWith(Thing.MARK_OF)
                    ? near.kind().name().substring(Thing.MARK_OF.length()) + "_mark" : near.kind().name());
        return reading.property().equals(REMEMBER) ? title("path") : reading.of().origin() == Origin.MARK ? title("return")
                : reading.property().equals(KIND) ? title("name") : title(reading.property());
    }
    /** The first word of the name of an ability that does something, after what sets it off. */
    private static String occasion(AbilityTrigger input) {
        return switch (input) {
            case ON_STRIKE -> "Striking"; case ON_HURT -> "Wounded"; case ON_BLOCKED -> "Warding"; case ON_SHOOT -> "Loosed";
            case ON_PROJECTILE_APEX -> "Zenith"; case ON_PROJECTILE_LAND -> "Landing"; case ON_PROJECTILE_HIT -> "Marksman's"; case ON_SLAY -> "Slayer's"; case ON_CRAFT -> "Maker's";
            case ON_SNEAK -> "Crouching"; case ON_JUMP -> "Springing"; case ON_EAT -> "Feasting"; case ON_BLOCK_BREAK -> "Delver's";
            case ON_BREED -> "Herder's"; case ON_NOTICED -> "Hunted"; case ON_WORN -> "Mantle of"; case ON_BLOCK_HARVEST -> "Reaper's";
            case ON_PLAYER_WITNESS -> "Company"; case ON_WORLD_SCAN -> "Wayfarer's";
            default -> "";
        };
    }
    private static String title(String word) { return title(word, "Sense"); }
    private static String title(String word, String what) {
        return java.util.Arrays.stream(word.split("_")).filter(part -> !part.isEmpty())
                .map(part -> part.substring(0, 1).toUpperCase(Locale.ROOT) + part.substring(1)).collect(Collectors.joining(" ")) + " " + what;
    }
    /** The catalog's words when all it has for an act is the name of the base ability that lends it. */
    public static Acts lent(java.util.function.UnaryOperator<String> named) {
        return reading -> {
            String borrowed = named.apply(reading.act());
            return borrowed == null ? null : "uses " + borrowed + (found(reading.of()) || reading.of().origin() != Origin.HOLDER ? " on it" : "") + " if it can";
        };
    }

    /** One line telling a player when it works and what it tells. */
    public String describe() { return describe((java.util.function.UnaryOperator<String>) act -> title(act, "").trim()); }
    /** {@code named} gives the name players know a base ability by, or null for one that is gone. */
    public String describe(java.util.function.UnaryOperator<String> named) { return explain(lent(named)); }
    /** The same line with the catalog's own words for what the ability does. */
    public String explain(Acts acts) {
        var places = new LinkedHashMap<Place, List<String>>();
        for (var reading : tell) {
            var asked = places.computeIfAbsent(reading.of(), ignored -> new ArrayList<>());
            if (found(reading.of()) && !reading.property().equals(REMEMBER) && !asked.contains("where it is")) asked.add("where it is");
            String said = reading.act() == null ? null : acts.says(reading, input);
            String what = reading.act() != null ? said == null ? "an ability this server no longer has" : said : switch (reading.property()) { case KIND -> "what it is"; case WHERE -> "where it is"; case REMEMBER -> reading.of().steps().isEmpty() && reading.of().origin() == Origin.HOLDER ? "remembers the place" : "marks it for other artifacts"; default -> label(reading.property()); };
            if (!asked.contains(what)) asked.add(what);
        }
        // What is only done to the holder needs no "you" in front of it.
        String told = places.entrySet().stream().map(entry -> self(entry.getKey()) && tell.stream().allMatch(reading -> !reading.of().equals(entry.getKey()) || reading.act() != null)
                ? String.join(", ", entry.getValue()) : describe(entry.getKey()) + " (" + String.join(", ", entry.getValue()) + ")").collect(Collectors.joining("; "));
        String only = only(when, input);
        return cue() + ": " + told + (only.isEmpty() ? "" : ". Only if " + only) + "." + charges(acts);
    }
    private static String only(List<Condition> when, AbilityTrigger input) {
        return when.stream().map(condition -> describe(condition.of().of(), input) + ": " + (condition.of().property().equals(KIND) ? "" : label(condition.of().property()) + " ")
                + switch (condition.test()) { case IS -> ""; case NOT -> "not "; case ABOVE -> "above "; case BELOW -> "below "; } + label(condition.value())).collect(Collectors.joining(" and "));
    }
    /** What a player reads about its charges; nothing for an ability that waits for its item. */
    public String charges(Acts acts) {
        if (pace.charges() == 0) return "";
        long price = pace.dearer(price(acts::ticks, acts::show));
        String back = switch (pace.by()) {
            case Wait wait when wait.away() -> "after " + time(price) + ", also while you are away";
            case Wait wait -> "after " + time(Math.ceilDiv(price, 2)) + " of play";
            case Deed deed -> {
                long pays = acts.pays(deed.on()), times = pays <= 0 ? 1 : Math.max(1, Math.ceilDiv(price, pays));
                String only = only(deed.when(), deed.on());
                yield cue(deed.on()).substring(0, 1).toLowerCase(Locale.ROOT) + cue(deed.on()).substring(1) + (only.isEmpty() ? "" : " (" + only + ")")
                        + (times == 1 ? "" : ", " + times + " times");
            }
        };
        return " Holds " + pace.charges() + (pace.charges() == 1 ? " charge" : " charges") + "; one returns " + back + ".";
    }
    /** A span of ticks as a player reads it: "45 s", "3 min", "2 h". */
    public static String time(long ticks) {
        long seconds = Math.max(1, Math.ceilDiv(ticks, 20L));
        return seconds < 120 ? seconds + " s" : seconds < 7200 ? Math.round(seconds / 60.0) + " min" : Math.round(seconds / 3600.0) + " h";
    }
    /** A sense that looks at more places than this is told in short on its item, where every line counts. */
    public static final int PLACES_IN_FULL = 3;
    /**
     * What an item says of this sense: {@link #describe} while that is short. A longer sense names the first kinds of
     * thing it looks for, which are those it tells of first, and says how many more there are; {@code more} tells where to
     * read all of it.
     */
    public String brief(java.util.function.UnaryOperator<String> named, String more) { return brief(lent(named), named, more); }
    public String brief(Acts words, java.util.function.UnaryOperator<String> named, String more) {
        var places = tell.stream().map(Reading::of).distinct().toList();
        var kinds = places.stream().map(Sense::sought).filter(java.util.Objects::nonNull).distinct().toList();
        if (places.size() <= PLACES_IN_FULL) return explain(words);
        // Every place counts once, and those that look for the same kind of thing count as one.
        int others = (int) places.stream().filter(place -> sought(place) == null).count() + kinds.size() - Math.min(PLACES_IN_FULL, kinds.size());
        var acts = tell.stream().filter(reading -> reading.act() != null).map(reading -> words.noun(reading) != null ? words.noun(reading) : named.apply(reading.act()))
                .filter(java.util.Objects::nonNull).distinct().toList();
        return cue() + (kinds.isEmpty() ? ": tells of " + places.size() + " places"
                : ": looks for " + String.join(", ", kinds.subList(0, Math.min(PLACES_IN_FULL, kinds.size()))) + (others > 0 ? " and " + others + " more" : "")) + (acts.isEmpty() ? "" : ", and can use " + String.join(", ", acts))
                + (when.isEmpty() ? "" : ", under " + when.size() + (when.size() == 1 ? " condition" : " conditions")) + ". " + more;
    }
    /** The kind of thing a place ends at, in a player's words, or null when it ends at nothing that is searched for. */
    private static String sought(Place place) {
        return !place.steps().isEmpty() && place.steps().getLast() instanceof Nearest near ? label(near.kind().name()) : null;
    }
    private String cue() { return cue(input); }
    /** What sets an ability off, as a player reads it. */
    public static String cue(AbilityTrigger input) {
        return switch (input) {
            case ON_BLOCK_INSPECT -> "Hold it and right-click a block";
            case ON_ENTITY_INSPECT -> "Hold it and right-click a creature";
            case ON_BLOCK_HARVEST -> "When you harvest a crop";
            case ON_PLAYER_WITNESS -> "When someone shares your chunk";
            case ON_STRIKE -> "When you strike a creature";
            case ON_HURT -> "When you are hurt";
            case ON_BLOCKED -> "When your shield takes a blow";
            case ON_SHOOT -> "When you shoot or throw";
            case ON_PROJECTILE_APEX -> "When your shot is at its highest";
            case ON_PROJECTILE_LAND -> "When your shot lands";
            case ON_PROJECTILE_HIT -> "When your shot strikes a creature";
            case ON_SLAY -> "When you slay a creature";
            case ON_CRAFT -> "When you craft something";
            case ON_SNEAK -> "When you start to sneak";
            case ON_JUMP -> "When you jump";
            case ON_EAT -> "When you eat or drink";
            case ON_BLOCK_BREAK -> "When you break a block";
            case ON_BREED -> "When you breed animals";
            case ON_NOTICED -> "When a creature turns on you";
            case ON_WORN -> "While it is equipped";
            default -> "As you travel";
        };
    }
    private String describe(Place place) { return describe(place, input); }
    private static String describe(Place place, AbilityTrigger input) {
        String text = switch (place.origin()) {
            case HOLDER -> "you";
            case MARK -> "the remembered place";
            case TARGET -> switch (input) {
                case ON_ENTITY_INSPECT, ON_NOTICED -> "that creature"; case ON_PLAYER_WITNESS -> "that player";
                case ON_STRIKE -> "the creature you struck"; case ON_PROJECTILE_HIT -> "the creature your shot struck"; case ON_HURT -> "whoever hurt you"; case ON_BLOCKED -> "whoever struck your shield";
                case ON_SHOOT, ON_PROJECTILE_APEX, ON_PROJECTILE_LAND -> "your shot"; case ON_SLAY -> "the creature you slew";
                case ON_CRAFT -> "what you made"; case ON_EAT -> "what you ate"; case ON_BREED -> "the young one";
                default -> "that block";
            };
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

    private static final Pattern PLACE = Pattern.compile("(holder|target|mark)((?:/[a-z0-9_:\\[\\]=,-]+)*)\\.([a-z0-9_.-]+)");
    private static final Pattern NEAR = Pattern.compile("near:([a-z0-9_]+)\\[([a-z0-9_=,-]*)]:([0-9]{1,2})");

    /** One line holding every part, for example {@code on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where}. */
    public String encode() {
        return input.name().toLowerCase(Locale.ROOT) + encode(pace)
                + (when.isEmpty() ? "" : " when " + encode(when))
                + " tell " + tell.stream().map(Sense::encode).collect(Collectors.joining(" + "));
    }
    private static String encode(List<Condition> when) {
        return when.stream().map(condition -> encode(condition.of()) + " "
                + condition.test().name().toLowerCase(Locale.ROOT) + " " + condition.value()).collect(Collectors.joining(" & "));
    }
    /** Nothing for an ability that waits for its item; otherwise {@code holds 3 by clock}, {@code by play} or {@code by on_slay if target.kind is zombie}. */
    private static String encode(Pace pace) {
        if (pace.charges() == 0) return "";
        return " holds " + pace.charges() + " by " + switch (pace.by()) {
            case Wait wait -> wait.away() ? "clock" : "play";
            case Deed deed -> deed.on().name().toLowerCase(Locale.ROOT) + (deed.when().isEmpty() ? "" : " if " + encode(deed.when()));
        };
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
        var when = head.length == 2 ? conditions(head[1]) : new ArrayList<Condition>();
        var tell = new ArrayList<Reading>();
        for (String part : halves[1].split(" \\+ ", -1)) tell.add(reading(part));
        String[] start = head[0].split(" holds ", -1);
        if (start.length > 2) throw new IllegalArgumentException("Not a sense: " + text);
        return new Sense(AbilityTrigger.valueOf(start[0].toUpperCase(Locale.ROOT)), start.length == 1 ? Pace.SHARED : pace(start[1]), when, tell);
    }
    private static List<Condition> conditions(String text) {
        var when = new ArrayList<Condition>();
        for (String part : text.split(" & ", -1)) {
            String[] words = part.split(" ", -1);
            if (words.length != 3 || !words[2].matches("[a-z0-9_-]+")) throw new IllegalArgumentException("Not a condition: " + part);
            when.add(new Condition(reading(words[0]), Test.valueOf(words[1].toUpperCase(Locale.ROOT)), words[2]));
        }
        return when;
    }
    private static Pace pace(String text) {
        String[] parts = text.split(" by ", -1);
        if (parts.length != 2 || !parts[0].matches("[1-9]")) throw new IllegalArgumentException("Not a pace: " + text);
        String[] deed = parts[1].split(" if ", -1);
        if (deed.length > 2) throw new IllegalArgumentException("Not a pace: " + text);
        Refill by = parts[1].equals("clock") ? new Wait(true) : parts[1].equals("play") ? new Wait(false)
                : new Deed(AbilityTrigger.valueOf(deed[0].toUpperCase(Locale.ROOT)), deed.length == 2 ? conditions(deed[1]) : List.of());
        return new Pace(Integer.parseInt(parts[0]), by);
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
