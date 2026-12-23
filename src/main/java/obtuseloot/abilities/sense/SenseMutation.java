package obtuseloot.abilities.sense;

import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense.*;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * How senses begin and change at birth. Each part may be lost or altered, and each list may gain one, all with the same
 * chance, so without selection lists stay short: about two entries. The chance is smaller the more there is to change.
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

    /** How many chances to change {@link #mutate} gives this sense: some for itself, more for every part. */
    public static int chances(Sense sense) {
        return 3 + java.util.stream.Stream.concat(sense.when().stream().map(Condition::of), sense.tell().stream())
                .mapToInt(reading -> 4 + reading.of().steps().size()).sum();
    }

    public Sense mutate(Sense parent) {
        var input = !inputs.contains(parent.input()) || happens() ? pick(inputs) : parent.input();
        var origins = origins(input, parent.tell().stream().anyMatch(reading -> reading.property().equals(Sense.REMEMBER)));
        var when = new ArrayList<Condition>();
        for (var condition : parent.when()) {
            boolean altered = happens();
            if (altered && random.nextBoolean()) continue;
            // A condition asks how something is; it never does anything.
            when.add(new Condition(plain(vary(condition.of(), origins)), altered ? pick(tests(condition.value())) : condition.test(), condition.value()));
        }
        if (happens()) { var added = condition(origins); if (added != null) when.add(added); }
        var tell = new ArrayList<Reading>();
        for (var reading : parent.tell()) {
            if (!happens()) tell.add(vary(reading, origins));
            else if (random.nextBoolean()) tell.add(reading(origins));
        }
        // A new reading either starts afresh or asks something else about a place already looked at.
        if (happens()) tell.add(tell.isEmpty() || random.nextBoolean() ? reading(origins) : another(pick(tell)));
        if (tell.isEmpty()) tell.add(vary(parent.tell().getFirst(), origins));
        tell.replaceAll(reading -> settled(reading, input));
        return new Sense(input, distinct(when), distinct(tell));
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

    private Reading another(Reading reading) { return new Reading(reading.of(), property(reading.of())); }

    private Reading vary(Reading reading, List<Origin> origins) {
        var steps = new ArrayList<Step>();
        for (var step : reading.of().steps()) {
            if (!happens()) steps.add(step);
            else if (random.nextBoolean()) steps.add(step instanceof Nearest near ? vary(near) : step());
        }
        if (happens()) steps.add(random.nextInt(steps.size() + 1), step());
        var place = new Place(happens() || !origins.contains(reading.of().origin()) ? pick(origins) : reading.of().origin(), steps);
        return new Reading(place, happens() ? property(place) : reading.property());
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
    private int range() { return random.nextInt(2, Sense.MAX_RANGE + 1); }
    private boolean happens() { return random.nextDouble() < rate; }
    private <T> T pick(List<T> from) { return from.get(random.nextInt(from.size())); }
    private static <T> List<T> distinct(List<T> parts) { return parts.stream().distinct().toList(); }
}
