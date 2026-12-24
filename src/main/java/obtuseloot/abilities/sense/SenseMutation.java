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
    /** The inputs the server delivers cheaply enough for any item to listen to. */
    public static final List<AbilityTrigger> INPUTS = List.of(AbilityTrigger.ON_WORLD_SCAN, AbilityTrigger.ON_PLAYER_WITNESS,
            AbilityTrigger.ON_BLOCK_HARVEST, AbilityTrigger.ON_BLOCK_INSPECT, AbilityTrigger.ON_ENTITY_INSPECT);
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
        return new Sense(input, List.of(), List.of(settled(reading(origins(input, false)), input)));
    }

    /** Travelling points at nothing, and a remembered place exists only for a sense that remembers. */
    private static List<Origin> origins(AbilityTrigger input, boolean remembers) {
        var origins = new ArrayList<>(List.of(Origin.HOLDER));
        if (input != AbilityTrigger.ON_WORLD_SCAN) origins.add(Origin.TARGET);
        if (remembers) origins.add(Origin.MARK);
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
    public Sense mutate(Sense parent) {
        double mean = rate * chances(parent), none = Math.exp(-mean), drawn = random.nextDouble();
        int times = 0;
        while (drawn > none && times < 64) { times++; drawn *= random.nextDouble(); }
        return change(parent, times);
    }

    /** The sense after that many changes. A change that cannot be made, as when the only reading would go, is drawn again. */
    Sense change(Sense parent, int times) {
        var input = inputs.contains(parent.input()) ? parent.input() : pick(inputs);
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
                case 1 -> { if (tell.size() > 1) tell.remove(random.nextInt(tell.size())); else made = false; }
                case 2 -> {
                    int at = random.nextInt(tell.size());
                    var next = another(tell, tell.get(at), origins);
                    if (next != null) tell.set(at, next);
                }
                default -> {
                    switch (random.nextInt(5)) {
                        case 0 -> { int at = random.nextInt(tell.size()); tell.set(at, vary(tell.get(at), origins)); }
                        case 1 -> input = pick(inputs);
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
        // Whatever starts from something this input does not offer, or from a place no reading remembers any more, starts elsewhere.
        var heard = input;
        var origins = origins(input, tell);
        when.replaceAll(condition -> new Condition(plain(from(condition.of(), origins)), condition.test(), condition.value()));
        tell.replaceAll(reading -> settled(from(reading, origins), heard));
        return new Sense(input, distinct(when), distinct(tell));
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
        var skill = skills.stream().filter(known -> known.name().equals(reading.act())).findFirst().orElse(null);
        return skill != null && skill.reach().can(reading.of(), input) ? reading : plain(reading);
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
        var reading = new Reading(place, property(place));
        // Nobody can act on how they themselves are doing, or needs to be told what is right beside them. A condition can ask it.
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
        if (acts) for (var skill : skills) if (skill.reach().at(place)) known.add(Sense.DO + skill.name());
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
