package obtuseloot.abilities.sense;

import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense.*;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * How senses begin and change at birth. A change is first of all a whole reading: one comes, one goes or one is replaced by
 * another, each as likely as the others. One that comes or takes another's place is as often fresh as it is a copy turned
 * to something else: of any reading the sense has when it comes, of the one it replaces otherwise. So what a line has
 * found out about how to look, the way there and the reach, serves for the next thing too, and is not drawn anew each
 * time. A sense of two or more readings is as likely to grow as to shrink. One of a single reading can only grow, so even
 * with nothing selecting, length drifts upward, at most by about the square root of the number of births and less where
 * new readings repeat old ones; nothing else here opposes that, and a reading that is never told costs nothing. Whether
 * growth is of use is what the experiment's frozen arm asks, not this rule. A new reading comes at any place, as what
 * stands first is told first. One change in four is finer: a detail of one reading, a condition that comes, goes or is
 * altered, or what the sense listens to. Small changes inside a reading mostly break it; when they were the usual kind of
 * change, senses lost what worked faster than selection restored it.
 * {@code experience} holds what the parent's holders acted on; every kind, state and value comes from it. A new part always asks about something the input can offer.
 * {@code skills} are what the parent's own base abilities can do: a part may do one of those to the place it names
 * instead of telling of it. So what evolution puts together is made of what the item's line has carried, not of a list here.
 */
public final class SenseMutation {
    /**
     * The occasions an evolved ability may answer: every one the server delivers cheaply enough for any item to listen
     * to. Which of them an item can use depends on what it is; a bow has shots, a helmet has none.
     */
    public static final List<AbilityTrigger> INPUTS = List.of(AbilityTrigger.ON_WORLD_SCAN, AbilityTrigger.ON_PLAYER_WITNESS,
            AbilityTrigger.ON_BLOCK_HARVEST, AbilityTrigger.ON_BLOCK_INSPECT, AbilityTrigger.ON_ENTITY_INSPECT,
            AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_BLOCKED, AbilityTrigger.ON_SHOOT, AbilityTrigger.ON_PROJECTILE_APEX,
            AbilityTrigger.ON_PROJECTILE_LAND, AbilityTrigger.ON_PROJECTILE_HIT, AbilityTrigger.ON_SLAY, AbilityTrigger.ON_CRAFT, AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_JUMP,
            AbilityTrigger.ON_EAT, AbilityTrigger.ON_BLOCK_BREAK, AbilityTrigger.ON_BREED, AbilityTrigger.ON_NOTICED, Sense.WORN);
    /** What every place has, before an item has lived through anything. */
    private static final List<String> EVERYWHERE = List.of(Sense.KIND, Sense.WHERE, "light", "biome", "height", Sense.REMEMBER);

    private final RandomGenerator random;
    private final double rate;
    private final List<Thing> experience;
    private final List<AbilityTrigger> inputs;
    private final List<Skill> skills;

    public SenseMutation(RandomGenerator random, double rate, List<Thing> experience, List<AbilityTrigger> inputs) {
        this(random, rate, experience, inputs, List.of());
    }
    /** {@code rate} is the chance of a change for each of the {@link #chances} a sense holds. */
    public SenseMutation(RandomGenerator random, double rate, List<Thing> experience, List<AbilityTrigger> inputs, List<Skill> skills) {
        if (!(rate >= 0 && rate <= 1) || inputs.isEmpty()) throw new IllegalArgumentException("Invalid mutation");
        this.random = random; this.rate = rate; this.experience = List.copyOf(experience); this.inputs = List.copyOf(inputs);
        this.skills = skills.stream().distinct().toList();
    }

    /** The simplest sense: one reading, no conditions. */
    public Sense begin() {
        var input = pick(inputs);
        if (input == Sense.WORN) {
            // What is kept up has to be something that can be: a line that knows nothing of the kind begins elsewhere.
            var kept = skills.stream().filter(skill -> skill.keeps() && skill.reaches().contains(Sense.Reach.HOLDER)).toList();
            var others = inputs.stream().filter(other -> other != Sense.WORN).toList();
            if (!kept.isEmpty()) return new Sense(input, List.of(), List.of(new Reading(SELF, fresh(pick(kept)))));
            if (others.isEmpty()) throw new IllegalStateException("Nothing to begin with");
            input = pick(others);
        }
        return new Sense(input, List.of(), List.of(stood(reading(origins(input, false)), input)));
    }
    private static final Place SELF = new Place(Origin.HOLDER, List.of());

    /** Not every occasion is about some thing, and a remembered place exists only for a sense that remembers. */
    private static List<Origin> origins(AbilityTrigger input, boolean remembers) {
        var origins = new ArrayList<>(List.of(Origin.HOLDER));
        if (Sense.targeted(input)) origins.add(Origin.TARGET);
        if (remembers && input != Sense.WORN) origins.add(Origin.MARK);
        return origins;
    }

    /**
     * How much there is in a sense. A birth brings about one change for all an item holds, so the more a sense holds, the
     * larger its share of that change, and the more rarely the item's list of abilities changes.
     */
    public static int chances(Sense sense) {
        return 3 + java.util.stream.Stream.concat(sense.when().stream().map(Condition::of), sense.tell().stream())
                .mapToInt(reading -> 4 + reading.of().steps().size()).sum();
    }

    /**
     * The sense as a child has it. How many changes it brings is drawn as if each of the sense's {@link #chances} changed by
     * itself, so most births bring none or one, and a child often has the sense just as its parent had it. Without that
     * there are no lines of descent to speak of, only a cloud in which no two items carry the same ability.
     */
    public Sense mutate(Sense parent) { return mutate(parent, java.util.Set.of()); }
    /**
     * {@code proven}: the parts that were of use to the parent's holder, by their place. Where parts are lost, replaced or
     * altered, those of the parent's that were of none go first, while there are any; then any part, as without this. How
     * many changes there are and which kinds is not touched, so another occasion or condition comes as often as ever.
     */
    public Sense mutate(Sense parent, java.util.Set<Integer> proven) {
        double mean = rate * chances(parent), none = Math.exp(-mean), drawn = random.nextDouble();
        int times = 0;
        while (drawn > none && times < 64) { times++; drawn *= random.nextDouble(); }
        return change(parent, times, proven);
    }

    /** The sense after that many changes. A change that cannot be made, as when the only reading would go, is drawn again. */
    Sense change(Sense parent, int times) { return change(parent, times, java.util.Set.of()); }
    private Sense change(Sense parent, int times, java.util.Set<Integer> proven) {
        var idle = idle(parent, proven);
        var input = inputs.contains(parent.input()) ? parent.input() : pick(inputs);
        var pace = parent.pace();
        var when = new ArrayList<>(parent.when());
        var tell = new ArrayList<>(parent.tell());
        for (int left = times, draws = 0; left > 0 && draws < 16 * times; draws++) {
            var origins = origins(input, tell);
            boolean made = true;
            switch (random.nextInt(4)) {
                case 0 -> {
                    var come = another(tell, tell.get(random.nextInt(tell.size())), origins);
                    if (come != null) tell.add(random.nextInt(tell.size() + 1), come);
                }
                case 1 -> { if (tell.size() > 1) tell.remove(spot(tell, idle)); else made = false; }
                case 2 -> {
                    int at = spot(tell, idle);
                    var next = another(tell, tell.get(at), origins);
                    if (next != null) tell.set(at, next);
                }
                default -> {
                    switch (random.nextInt(6)) {
                        case 0 -> { int at = spot(tell, idle); tell.set(at, vary(tell.get(at), origins)); }
                        case 1 -> input = pick(inputs);
                        case 5 -> { var next = vary(pace); if (next.equals(pace)) made = false; else pace = next; }
                        case 2 -> { var added = condition(origins); if (added != null) when.add(added); else made = false; }
                        case 3 -> { if (!when.isEmpty()) when.remove(random.nextInt(when.size())); else made = false; }
                        default -> {
                            if (when.isEmpty()) { made = false; break; }
                            int at = random.nextInt(when.size());
                            var condition = when.get(at);
                            // A condition asks how something is; it never does anything.
                            when.set(at, random.nextBoolean() ? new Condition(condition.of(), pick(tests(condition.value())), condition.value())
                                    : new Condition(plain(vary(condition.of(), origins)), condition.test(), condition.value()));
                        }
                    }
                }
            }
            if (made) left--;
        }
        if (input == Sense.WORN && !kept(tell)) {
            // Nothing in it can be kept up, so it goes on answering what its parent answered, or something else.
            var others = inputs.stream().filter(other -> other != Sense.WORN).toList();
            input = parent.input() != Sense.WORN && inputs.contains(parent.input()) || others.isEmpty() ? parent.input() : pick(others);
        }
        if (input == Sense.WORN) {
            // Such an ability looks at nothing but its holder, and what it does not keep up it has no use for.
            pace = Sense.Pace.SHARED;
            when.replaceAll(condition -> new Condition(new Reading(SELF, condition.of().property()), condition.test(), condition.value()));
            tell.removeIf(reading -> !keeps(reading));
            tell.replaceAll(reading -> new Reading(SELF, reading.property()));
        }
        // Whatever starts from something this input does not offer, or from a place no reading remembers any more, starts elsewhere.
        var heard = input;
        var origins = origins(input, tell);
        when.replaceAll(condition -> new Condition(plain(from(condition.of(), origins)), condition.test(), condition.value()));
        tell.replaceAll(reading -> settled(from(reading, origins), heard));
        return new Sense(input, pace, distinct(when), distinct(tell));
    }
    /**
     * The parts that were of no use, when some of the same ability are known to have been. What leads back to a place is of
     * use only together with the part that remembers it, and so is everything where a condition asks about that place.
     */
    private static java.util.Set<Reading> idle(Sense parent, java.util.Set<Integer> proven) {
        var used = new java.util.HashSet<Reading>();
        for (int at : proven) if (at >= 0 && at < parent.tell().size()) used.add(parent.tell().get(at));
        if (used.isEmpty()) return java.util.Set.of();
        if (java.util.stream.Stream.concat(used.stream(), parent.when().stream().map(Condition::of)).anyMatch(reading -> reading.of().origin() == Origin.MARK))
            for (int at : parent.marking().did()) used.add(parent.tell().get(at));
        var idle = new java.util.HashSet<>(parent.tell());
        idle.removeAll(used);
        return idle;
    }
    /** Where a change falls: on any of the {@code idle} parts that are left, or on any part at all when none is. */
    private int spot(List<Reading> tell, java.util.Set<Reading> idle) {
        var left = java.util.stream.IntStream.range(0, tell.size()).filter(at -> idle.contains(tell.get(at))).toArray();
        return left.length == 0 ? random.nextInt(tell.size()) : left[random.nextInt(left.length)];
    }
    private Skill skill(String name) { return skills.stream().filter(known -> known.name().equals(name)).findFirst().orElse(null); }
    private boolean keeps(Reading reading) {
        var skill = reading.act() == null ? null : skill(reading.act());
        return skill != null && skill.keeps() && skill.reaches().contains(Sense.Reach.HOLDER);
    }
    private boolean kept(List<Reading> tell) { return tell.stream().anyMatch(this::keeps); }

    /** One thing about how it comes back changes: it gets charges of its own or gives them up, holds one more or fewer, or they return another way. */
    private Sense.Pace vary(Sense.Pace pace) {
        if (pace.charges() == 0) return new Sense.Pace(1, refill());
        return switch (random.nextInt(4)) {
            case 0 -> pace.charges() < Sense.Pace.MOST ? new Sense.Pace(pace.charges() + 1, pace.by()) : pace;
            case 1 -> pace.charges() > 1 ? new Sense.Pace(pace.charges() - 1, pace.by()) : Sense.Pace.SHARED;
            case 2 -> new Sense.Pace(pace.charges(), refill());
            default -> new Sense.Pace(pace.charges(), pace.by() instanceof Sense.Deed deed ? vary(deed) : refill());
        };
    }
    private Sense.Refill refill() {
        return switch (random.nextInt(3)) { case 0 -> new Sense.Wait(true); case 1 -> new Sense.Wait(false); default -> deed(); };
    }
    /** Something the holder does, as often narrowed to what the line's holders have met as left open. */
    private Sense.Deed deed() {
        var on = pick(Sense.DEEDS);
        var about = random.nextBoolean() ? condition(origins(on, false)) : null;
        return new Sense.Deed(on, about == null ? List.of() : List.of(about));
    }
    private Sense.Deed vary(Sense.Deed deed) {
        var when = new ArrayList<>(deed.when());
        switch (random.nextInt(4)) {
            case 0 -> { return new Sense.Deed(pick(Sense.DEEDS), when); }
            case 1 -> { var added = condition(origins(deed.on(), false)); if (added != null) when.add(added); }
            case 2 -> { if (!when.isEmpty()) when.remove(random.nextInt(when.size())); }
            default -> {
                if (when.isEmpty()) break;
                int at = random.nextInt(when.size());
                var condition = when.get(at);
                when.set(at, new Condition(condition.of(), pick(tests(condition.value())), condition.value()));
            }
        }
        return new Sense.Deed(deed.on(), distinct(when));
    }
    private static List<Origin> origins(AbilityTrigger input, List<Reading> tell) {
        return origins(input, tell.stream().anyMatch(reading -> reading.property().equals(Sense.REMEMBER)));
    }
    private Reading from(Reading reading, List<Origin> origins) {
        return origins.contains(reading.of().origin()) ? reading : new Reading(new Place(pick(origins), reading.of().steps()), reading.property());
    }

    /**
     * An act stays only where it can happen: at a place its ability reaches, for a thing only when the holder asks by a
     * click, and only while the ability exists.
     */
    private Reading settled(Reading reading, AbilityTrigger input) {
        if (reading.act() == null) return reading;
        var skill = skill(reading.act());
        if (skill == null || !skill.can(reading.of(), input) || input == Sense.WORN && !skill.keeps()) return plain(reading);
        return new Reading(reading.of(), skill.property(reading.args()));
    }
    /**
     * A reading as it can stand on that occasion. An act that cannot leaves a plain reading in its place; of the
     * holder alone that would tell nothing, so it then looks around them, as a plain reading of the holder does from
     * the start, and what it comes to is settled like anything else. Only a reading of the holder alone is turned:
     * what an act beside them leaves behind reads the block there, as it always did.
     */
    private Reading stood(Reading reading, AbilityTrigger input) {
        var settled = settled(reading, input);
        boolean bare = settled.of().origin() == Origin.HOLDER && settled.of().steps().isEmpty();
        return reading.act() != null && settled.act() == null && bare && input != Sense.WORN ? settled(outward(settled), input) : settled;
    }
    /** An act as a line first has it: every dial anywhere it can stand. */
    private String fresh(Skill skill) {
        var args = new ArrayList<String>();
        for (var dial : skill.dials()) args.add(dial.words().isEmpty() ? Integer.toString(random.nextInt(dial.least(), dial.most() + 1)) : pick(dial.words()));
        return skill.property(args);
    }
    /** One dial of an act turns: a number by about a quarter, a word to another. */
    private Reading turned(Reading reading, Skill skill) {
        var args = new ArrayList<>(skill.settled(reading.args()));
        int at = random.nextInt(args.size());
        var dial = skill.dials().get(at);
        if (dial.words().isEmpty()) {
            int value = Integer.parseInt(args.get(at)), step = Math.max(1, value / 4);
            args.set(at, Integer.toString(Math.clamp(value + (random.nextBoolean() ? step : -step), dial.least(), dial.most())));
        } else args.set(at, pick(dial.words()));
        return new Reading(reading.of(), skill.property(args));
    }
    private Reading plain(Reading reading) { return reading.act() == null ? reading : new Reading(reading.of(), property(reading.of(), false)); }

    /**
     * A reading the sense does not have yet: as often a fresh one as a copy of {@code model} turned to something else.
     * Null when the line's holders have seen too little for another one.
     */
    private Reading another(List<Reading> tell, Reading model, List<Origin> origins) {
        for (int draws = 0; draws < 8; draws++) {
            var drawn = random.nextBoolean() ? reading(origins) : turned(model, origins);
            if (!tell.contains(drawn)) return drawn;
        }
        return null;
    }

    /**
     * A copy of a reading that looks for something else the line's holders acted on. The way there, the reach and what is
     * asked stay as they were, so what a line has found out about how to look serves for the next thing too. A reading
     * that looks for nothing has one detail changed instead.
     */
    private Reading turned(Reading reading, List<Origin> origins) {
        var steps = new ArrayList<>(reading.of().steps());
        for (int at = steps.size() - 1; at >= 0 && !outside().isEmpty(); at--) {
            if (!(steps.get(at) instanceof Nearest near)) continue;
            steps.set(at, nearest(near.range()));
            return new Reading(new Place(reading.of().origin(), steps), reading.property());
        }
        return vary(reading, origins);
    }

    /** One detail of a reading changes: where it starts, what it asks, or one step of the way, which is altered, lost or gained. */
    private Reading vary(Reading reading, List<Origin> origins) {
        var steps = new ArrayList<>(reading.of().steps());
        int which = random.nextInt(3 + steps.size());
        if (which == 0) return new Reading(new Place(pick(origins), steps), reading.property());
        var skill = reading.act() == null ? null : skill(reading.act());
        // What an act is done with changes as often as the act itself.
        if (which == 1 && skill != null && !skill.dials().isEmpty() && random.nextBoolean()) return turned(reading, skill);
        if (which == 1) return new Reading(reading.of(), property(reading.of()));
        if (which == 2) steps.add(random.nextInt(steps.size() + 1), step());
        else if (random.nextBoolean()) steps.set(which - 3, steps.get(which - 3) instanceof Nearest near ? vary(near) : step());
        else steps.remove(which - 3);
        return new Reading(new Place(reading.of().origin(), steps), reading.property());
    }

    private Nearest vary(Nearest near) {
        var state = new TreeMap<>(near.kind().state());
        switch (random.nextInt(4)) {
            case 0 -> { return new Nearest(near.kind(), Math.clamp(near.range() + (random.nextBoolean() ? 2 : -2), 1, Sense.MAX_RANGE)); }
            case 1 -> {
                if (state.isEmpty()) break;
                state.remove(pick(List.copyOf(state.keySet())));
                return new Nearest(new Kind(near.kind().name(), state), near.range());
            }
            case 2 -> { return new Nearest(marked(near) ? new Kind(plain(near), new TreeMap<>()) : mark(plain(near)), near.range()); }
            default -> { }
        }
        // Another state the same kind was seen in, or another kind altogether.
        var seen = experience.stream().filter(thing -> thing.kind().equals(plain(near)) && !thing.state().isEmpty()).toList();
        if (seen.isEmpty() || marked(near) || random.nextBoolean()) return outside().isEmpty() ? near : nearest(near.range());
        var entry = pick(List.copyOf(pick(seen).state().entrySet()));
        state.put(entry.getKey(), entry.getValue());
        return new Nearest(new Kind(near.kind().name(), state), near.range());
    }

    private Reading reading(List<Origin> origins) {
        var steps = new ArrayList<Step>();
        if (random.nextBoolean()) steps.add(step());
        var place = new Place(pick(origins), steps);
        return outward(new Reading(place, property(place)));
    }
    /** Nobody can act on how they themselves are doing, or needs to be told what is right beside them. A condition can ask it. */
    private Reading outward(Reading reading) {
        var place = reading.of(); var steps = place.steps();
        if (place.origin() != Origin.HOLDER || !steps.isEmpty() && steps.getFirst() instanceof Nearest || reading.property().equals(Sense.REMEMBER) || reading.act() != null) return reading;
        place = new Place(Origin.HOLDER, List.of(outside().isEmpty() ? step() : nearest(range())));
        return new Reading(place, property(place));
    }

    /** Only numbers have an order. */
    private static List<Test> tests(String value) {
        return value.matches("-?[0-9]+") ? List.of(Test.values()) : List.of(Test.IS, Test.NOT);
    }

    private Condition condition(List<Origin> origins) {
        var known = experience.stream().filter(thing -> !thing.state().isEmpty()).toList();
        if (known.isEmpty()) return null;
        var thing = pick(known);
        var entry = pick(List.copyOf(thing.state().entrySet()));
        boolean self = thing.kind().equals(Thing.HOLDER);
        var place = self ? new Place(Origin.HOLDER, List.of()) : origins.contains(Origin.TARGET) && random.nextBoolean() ? new Place(Origin.TARGET, List.of())
                : new Place(Origin.HOLDER, List.of(new Nearest(new Kind(thing.kind(), new TreeMap<>()), range())));
        if (!self && random.nextInt(3) == 0) return new Condition(new Reading(place, Sense.KIND), Test.IS, thing.kind());
        return new Condition(new Reading(place, entry.getKey()), pick(tests(entry.getValue())), entry.getValue());
    }

    private Step step() {
        return outside().isEmpty() || random.nextBoolean() ? new Beside(pick(List.of(Side.values()))) : nearest(range());
    }
    private Nearest nearest(int range) {
        var thing = pick(outside());
        if (random.nextBoolean()) return new Nearest(mark(thing.kind()), range);
        var state = new TreeMap<String, String>();
        if (!thing.state().isEmpty() && random.nextBoolean()) {
            var entry = pick(List.copyOf(thing.state().entrySet()));
            state.put(entry.getKey(), entry.getValue());
        }
        return new Nearest(new Kind(thing.kind(), state), range);
    }
    /** A sense can look for a thing itself or for marks on such things. */
    private static Kind mark(String on) { return new Kind(Thing.MARK_OF + on, new TreeMap<>()); }
    private static boolean marked(Nearest near) { return near.kind().name().startsWith(Thing.MARK_OF); }
    private static String plain(Nearest near) { return marked(near) ? near.kind().name().substring(Thing.MARK_OF.length()) : near.kind().name(); }

    /** Something the place has, as far as anyone knows. */
    private String property(Place place) { return property(place, true); }
    /** {@code acts}: whether it may also be something a borrowed ability does there. */
    private String property(Place place, boolean acts) {
        String kind = place.steps().isEmpty() ? place.origin() == Origin.HOLDER ? Thing.HOLDER : null
                : place.steps().getLast() instanceof Nearest near ? plain(near) : null;
        var known = new ArrayList<>(EVERYWHERE);
        for (var thing : experience) if (kind == null ? !thing.kind().equals(Thing.HOLDER) : thing.kind().equals(kind))
            for (String property : thing.state().keySet()) if (!known.contains(property)) known.add(property);
        if (acts) for (var skill : skills) if (skill.at(place)) known.add(fresh(skill));
        return pick(known);
    }

    private List<Thing> outside() { return experience.stream().filter(thing -> !thing.kind().equals(Thing.HOLDER)).toList(); }
    /**
     * A new search looks as far as a sense can. This is set by hand: while a new search started anywhere between near and
     * far, selection made nothing of reach, because most credit is for what a holder uses in passing and says nothing
     * about how far a sense sees. Offspring still change reach two blocks at a time, and where a reading tells something
     * a shorter reach recovers sooner; that change is rare, so in practice reach stays where it starts.
     */
    private static int range() { return Sense.MAX_RANGE; }
    private <T> T pick(List<T> from) { return from.get(random.nextInt(from.size())); }
    private static <T> List<T> distinct(List<T> parts) { return parts.stream().distinct().toList(); }
}
