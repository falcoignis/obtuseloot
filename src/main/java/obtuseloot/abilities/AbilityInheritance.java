package obtuseloot.abilities;

import obtuseloot.abilities.effects.SenseEffect;
import obtuseloot.abilities.genome.GenomeMutationEngine;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.SenseMutation;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.Artifact;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Abilities pass from parent to child and change on the way. A new ability is drawn evenly from everything the item can
 * use, and at a birth also from the evolved abilities that were of use around there: what spreads afterwards is decided by
 * what holders do with it, not here.
 */
public final class AbilityInheritance {
    /** A newborn founder has two abilities, and an awakened item at least three. */
    static final int AWAKENED_ABILITIES = 3;
    private final AbilityRegistry registry;

    public AbilityInheritance(AbilityRegistry registry) { this.registry = registry; }

    /** The child's abilities, or null when the parent never had any. The child's genes must already be set. */
    public StoredAbilities inherit(Artifact parent, Artifact child, RandomGenerator random) { return inherit(parent, child, Proven.NOTHING, List::of, random); }
    /**
     * {@code proven} is what the parent was of use by. When abilities are lost or drawn anew, those that were of no use go
     * first, and inside an ability that was of use the parts that were of none ({@link SenseMutation#mutate}). A birth
     * brings as many changes as ever, shared between abilities and parts as ever, and where all was of use they fall on
     * that, so nothing is closed to change: an ability of a single part still varies in that part.
     * {@code nearby} are the abilities that were of measured use around the birthplace, asked for only when a whole ability
     * is drawn. The evolved ones among them that the child can use are then in the draw too, each once like everything else
     * in it (the others are in it anyway).
     */
    public StoredAbilities inherit(Artifact parent, Artifact child, Proven proven, java.util.function.Supplier<List<StoredAbilities.Entry>> nearby, RandomGenerator random) {
        var inherited = parent.getAbilities();
        if (inherited == null) return null;
        double rate = rate(parent);
        var change = new SenseMutation(random, rate, experience(parent), inputs(child), skills(child, inherited));
        var entries = new ArrayList<StoredAbilities.Entry>();
        var altered = altered(inherited.entries(), rate, proven, random);
        for (var entry : inherited.entries()) {
            if (altered.contains(entry.id()) && random.nextInt(3) == 0) continue;
            var next = altered.contains(entry.id()) ? draw(child, entries, change, nearby, random) : usable(entry, child, change, proven);
            if (next != null) add(entries, next);
        }
        if (random.nextDouble() < rate) {
            // A copy of a sense is free to become something else while the original keeps working.
            var senses = entries.stream().filter(entry -> entry.sense() != null).toList();
            var added = senses.isEmpty() || random.nextBoolean() ? draw(child, entries, change, nearby, random)
                    : sense(change.mutate(senses.get(random.nextInt(senses.size())).sense()));
            if (added != null) add(entries, added);
        }
        if (entries.isEmpty()) add(entries, draw(child, entries, change, nearby, random));
        return new StoredAbilities(inherited.profileId(), entries);
    }

    /** The abilities that are lost or drawn anew: as many as if chance struck each by itself, first of those that were of no use. */
    private static java.util.Set<String> altered(List<StoredAbilities.Entry> held, double rate, Proven proven, RandomGenerator random) {
        long many = held.stream().filter(entry -> random.nextDouble() < rate).count();
        var ids = new ArrayList<>(held.stream().map(StoredAbilities.Entry::id).toList());
        java.util.Collections.shuffle(ids, random);
        return ids.stream().sorted(java.util.Comparator.comparing(proven::ability)).limit(many).collect(java.util.stream.Collectors.toSet());
    }

    /**
     * The chance of a change for every one thing an item holds: that an ability is lost or drawn anew, that one is added, and
     * for each of the {@link SenseMutation#chances} of each sense. A birth brings {@link #CHANGES} changes on average for the
     * whole item, however much it holds: whatever grows complex would otherwise lose what works faster than selection can
     * restore it. Living things do the same, for the same reason (Drake's rule). So about four births in ten bring no
     * change at all, and a child is then just what its parent was. The parent's genes make it more or less.
     * What a change to a sense is, {@link SenseMutation} says.
     */
    static double rate(Artifact parent) {
        int chances = 1 + parent.getAbilities().entries().stream().mapToInt(entry -> 1 + (entry.sense() == null ? 0 : SenseMutation.chances(entry.sense()))).sum();
        return Math.min(1, CHANGES * genes(parent) / chances);
    }
    /** How much the parent's genes make its offspring vary: 1 when both genes stand in the middle. */
    private static double genes(Artifact parent) { return GenomeMutationEngine.amplitude(parent.getGenome()) / GenomeMutationEngine.MEAN_AMPLITUDE; }
    static final double CHANGES = 1;

    /** Awakening gives an item that has fewer than three abilities another one; those it has stay. */
    public StoredAbilities grow(Artifact item, RandomGenerator random) {
        var held = item.getAbilities();
        if (held == null || held.entries().size() >= AWAKENED_ABILITIES) return held;
        return new StoredAbilities(held.profileId(), draw(item, held.entries(), 1, random));
    }

    /** That many more abilities, each drawn evenly from what the item can use and does not have. */
    List<StoredAbilities.Entry> draw(Artifact item, List<StoredAbilities.Entry> held, int more, RandomGenerator random) {
        var entries = new ArrayList<>(held);
        var change = fresh(item, held, random);
        for (int i = 0; i < more; i++) {
            var added = draw(item, entries, change, List::of, random);
            if (added != null) add(entries, added);
        }
        return entries;
    }

    /** The first sense of a founder: the generator chose that it has one, and this decides what it is. */
    AbilityDefinition begin(AbilityDefinition chosen, Artifact item, RandomGenerator random) {
        if (!chosen.id().equals(SenseEffect.ID)) return chosen;
        // A founder's first part is drawn like any new part: from what its place has, the plain verbs among it.
        return StoredAbilities.definition(sense(fresh(item, List.of(), random).begin()), registry);
    }

    /** What begins a new part for this item: on the occasions it can answer, with what it has seen and what it can do. */
    SenseMutation fresh(Artifact item, List<StoredAbilities.Entry> held, RandomGenerator random) {
        return new SenseMutation(random, 0, experience(item), inputs(item), skills(item, new StoredAbilities("", held)));
    }

    /** Null when the child cannot use it: a sense then listens to something else, any other ability is lost. */
    private StoredAbilities.Entry usable(StoredAbilities.Entry entry, Artifact child, SenseMutation change, Proven proven) {
        if (entry.sense() != null) return sense(change.mutate(entry.sense(), proven.of(entry.id())));
        var template = registry.templateById(entry.id());
        return template == null || registry.templatesFor(child).contains(template) ? entry : null;
    }

    private StoredAbilities.Entry draw(Artifact item, List<StoredAbilities.Entry> held, SenseMutation change, java.util.function.Supplier<List<StoredAbilities.Entry>> nearby, RandomGenerator random) {
        var open = registry.templatesFor(item).stream()
                .filter(template -> template.id().equals(SenseEffect.ID) || held.stream().noneMatch(entry -> entry.id().equals(template.id()))).toList();
        // A starting ability that is written as an evolved one is drawn like any base ability, and is from then on its line's to change.
        var occasions = inputs(item);
        boolean asks = AbilityActivationPolicy.asks(item);
        var starters = registry.templateById(SenseEffect.ID) == null ? java.util.stream.Stream.<StoredAbilities.Entry>of() : registry.starters().stream()
                .filter(starter -> starter.fits(item)).map(starter -> sense(starter.sense()));
        var evolved = new java.util.LinkedHashMap<String, StoredAbilities.Entry>();
        java.util.stream.Stream.concat(starters, nearby.get().stream().filter(entry -> entry.sense() != null))
                .filter(entry -> occasions.contains(entry.sense().input()) && (asks || !asked(entry.sense())) && held.stream().noneMatch(has -> has.id().equals(entry.id())))
                .forEach(entry -> evolved.putIfAbsent(entry.id(), entry));
        if (open.isEmpty() && evolved.isEmpty()) return null;
        int drawn = random.nextInt(open.size() + evolved.size());
        if (drawn >= open.size()) return List.copyOf(evolved.values()).get(drawn - open.size());
        var template = open.get(drawn);
        return template.id().equals(SenseEffect.ID) ? sense(change.begin()) : StoredAbilities.entry(template);
    }

    /** Whether the ability names an act that is only ever done when asked for by a click, which some items can never be ({@link AbilityActivationPolicy#asks}). */
    private boolean asked(Sense sense) {
        for (var reading : sense.tell()) {
            if (reading.act() == null) continue;
            var lender = registry.lender(reading.act());
            var verb = registry.verbs().get(reading.act());
            var skill = lender != null ? lender.skill() : verb != null ? verb.skill() : null;
            if (skill != null && skill.reaches().equals(java.util.Set.of(Sense.Reach.ASKED))) return true;
        }
        return false;
    }
    private StoredAbilities.Entry sense(Sense sense) { return StoredAbilities.entry(registry.templateById(SenseEffect.ID), sense, registry.name(sense)); }
    private static void add(List<StoredAbilities.Entry> entries, StoredAbilities.Entry added) {
        if (entries.stream().noneMatch(entry -> entry.id().equals(added.id()))) entries.add(added);
    }
    private static List<Thing> experience(Artifact item) { return item.getExperience().stream().map(Thing::parse).toList(); }
    /**
     * What a new part of this item's abilities may do: what its line may ({@link AbilityRegistry#skills}), less what
     * could never happen on an item of its kind. What a parent of another kind had of that is then no act of the
     * child's either, and the reading that held it looks at something else.
     */
    List<obtuseloot.abilities.sense.Sense.Skill> skills(Artifact item, StoredAbilities held) {
        var skills = registry.skills(held);
        if (AbilityActivationPolicy.asks(item)) return skills;
        return skills.stream().filter(skill -> !skill.reaches().equals(java.util.Set.of(obtuseloot.abilities.sense.Sense.Reach.ASKED))).toList();
    }
    private List<AbilityTrigger> inputs(Artifact item) {
        return SenseMutation.INPUTS.stream().filter(input -> registry.occasions().contains(input) && AbilityActivationPolicy.fits(input, item)).toList();
    }
}
