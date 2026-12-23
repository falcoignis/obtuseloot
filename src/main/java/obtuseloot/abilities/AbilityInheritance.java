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
 * use: what spreads afterwards is decided by what holders do with it, not here.
 */
public final class AbilityInheritance {
    /** A newborn founder has two abilities, and an awakened item at least three. */
    static final int AWAKENED_ABILITIES = 3;
    private final AbilityRegistry registry;

    public AbilityInheritance(AbilityRegistry registry) { this.registry = registry; }

    /** The child's abilities, or null when the parent never had any. The child's genes must already be set. */
    public StoredAbilities inherit(Artifact parent, Artifact child, RandomGenerator random) {
        var inherited = parent.getAbilities();
        if (inherited == null) return null;
        double rate = rate(parent);
        var change = new SenseMutation(random, SENSE_CHANGES * genes(parent), experience(parent), inputs(child), registry.skills(inherited));
        var entries = new ArrayList<StoredAbilities.Entry>();
        for (var entry : inherited.entries()) {
            boolean altered = random.nextDouble() < rate;
            if (altered && random.nextInt(3) == 0) continue;
            var next = altered ? draw(child, entries, change, random) : usable(entry, child, change);
            if (next != null) add(entries, next);
        }
        if (random.nextDouble() < rate) {
            // A copy of a sense is free to become something else while the original keeps working.
            var senses = entries.stream().filter(entry -> entry.sense() != null).toList();
            var added = senses.isEmpty() || random.nextBoolean() ? draw(child, entries, change, random)
                    : sense(change.mutate(senses.get(random.nextInt(senses.size())).sense()));
            if (added != null) add(entries, added);
        }
        if (entries.isEmpty()) add(entries, draw(child, entries, change, random));
        return new StoredAbilities(inherited.profileId(), entries);
    }

    /**
     * The chance that an ability is lost or drawn anew, and that one is added. A birth brings {@link #CHANGES} such changes
     * on average if the item held nothing but abilities with nothing in them, and fewer the more its senses hold: whatever
     * grows complex would otherwise lose whole abilities faster than selection can restore them. Living things do the same,
     * for the same reason (Drake's rule). The parent's genes make it more or less.
     */
    static double rate(Artifact parent) {
        int chances = 1 + parent.getAbilities().entries().stream().mapToInt(entry -> 1 + (entry.sense() == null ? 0 : SenseMutation.chances(entry.sense()))).sum();
        return Math.min(1, CHANGES * genes(parent) / chances);
    }
    /** How much the parent's genes make its offspring vary: 1 when both genes stand in the middle. */
    private static double genes(Artifact parent) { return GenomeMutationEngine.amplitude(parent.getGenome()) / GenomeMutationEngine.MEAN_AMPLITUDE; }
    static final double CHANGES = 1;
    /**
     * One change is drawn for each sense at a birth, on average, however long it is; {@link SenseMutation} says what a
     * change is, and that some draws cannot be taken. Trials with between one and four changes led players about as often,
     * and fewer than one led them more rarely.
     */
    static final double SENSE_CHANGES = 1;

    /** Awakening gives an item that has fewer than three abilities another one; those it has stay. */
    public StoredAbilities grow(Artifact item, RandomGenerator random) {
        var held = item.getAbilities();
        if (held == null || held.entries().size() >= AWAKENED_ABILITIES) return held;
        return new StoredAbilities(held.profileId(), draw(item, held.entries(), 1, random));
    }

    /** That many more abilities, each drawn evenly from what the item can use and does not have. */
    List<StoredAbilities.Entry> draw(Artifact item, List<StoredAbilities.Entry> held, int more, RandomGenerator random) {
        var entries = new ArrayList<>(held);
        var change = new SenseMutation(random, 0, experience(item), inputs(item));
        for (int i = 0; i < more; i++) {
            var added = draw(item, entries, change, random);
            if (added != null) add(entries, added);
        }
        return entries;
    }

    /** The first sense of a founder: the generator chose that it has one, and this decides what it is. */
    AbilityDefinition begin(AbilityDefinition chosen, Artifact item, RandomGenerator random) {
        if (!chosen.id().equals(SenseEffect.ID)) return chosen;
        return StoredAbilities.definition(sense(new SenseMutation(random, 0, experience(item), inputs(item)).begin()), registry);
    }

    /** Null when the child cannot use it: a sense then listens to something else, any other ability is lost. */
    private StoredAbilities.Entry usable(StoredAbilities.Entry entry, Artifact child, SenseMutation change) {
        if (entry.sense() != null) return sense(change.mutate(entry.sense()));
        var template = registry.templateById(entry.id());
        return template == null || registry.templatesFor(child).contains(template) ? entry : null;
    }

    private StoredAbilities.Entry draw(Artifact item, List<StoredAbilities.Entry> held, SenseMutation change, RandomGenerator random) {
        var open = registry.templatesFor(item).stream()
                .filter(template -> template.id().equals(SenseEffect.ID) || held.stream().noneMatch(entry -> entry.id().equals(template.id()))).toList();
        if (open.isEmpty()) return null;
        var template = open.get(random.nextInt(open.size()));
        return template.id().equals(SenseEffect.ID) ? sense(change.begin()) : StoredAbilities.entry(template);
    }

    private StoredAbilities.Entry sense(Sense sense) { return StoredAbilities.entry(registry.templateById(SenseEffect.ID), sense); }
    private static void add(List<StoredAbilities.Entry> entries, StoredAbilities.Entry added) {
        if (entries.stream().noneMatch(entry -> entry.id().equals(added.id()))) entries.add(added);
    }
    private static List<Thing> experience(Artifact item) { return item.getExperience().stream().map(Thing::parse).toList(); }
    private static List<AbilityTrigger> inputs(Artifact item) {
        return SenseMutation.INPUTS.stream().filter(input -> AbilityActivationPolicy.defaults(input).usableOn(item)).toList();
    }
}
