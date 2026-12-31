package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;

import java.util.List;
import java.util.random.RandomGenerator;

/** Abilities without the generator: two even draws from what the item can use. */
public final class AbilityChoiceFixture {
    private AbilityChoiceFixture() { }
    public static StoredAbilities evenly(AbilityRegistry catalog, Artifact item, RandomGenerator random) {
        return new StoredAbilities("evenly", new AbilityInheritance(catalog).draw(item, List.of(), 2, random));
    }

    public static StoredAbilities inherit(AbilityRegistry catalog, Artifact parent, Artifact child, Proven proven, java.util.function.Supplier<List<StoredAbilities.Entry>> nearby, RandomGenerator random) { return new AbilityInheritance(catalog).inherit(parent, child, proven, nearby, random); }
    public static StoredAbilities only(StoredAbilities all, java.util.function.Predicate<StoredAbilities.Entry> fits) { return new StoredAbilities(all.profileId(), all.entries().stream().filter(fits).toList()); }

    /** One base ability and nothing else. */
    public static StoredAbilities base(AbilityRegistry catalog, String id) {
        return new StoredAbilities("base", List.of(StoredAbilities.entry(catalog.templateById(id))));
    }
    public static StoredAbilities sense(AbilityRegistry catalog, obtuseloot.abilities.sense.Sense sense) {
        return new StoredAbilities("sense", List.of(StoredAbilities.entry(catalog.templateById(obtuseloot.abilities.effects.SenseEffect.ID), sense)));
    }

    /** The generator compares founders with those chosen lately in the whole process; {@link Runnable#run} brings the earlier ones back. */
    @SuppressWarnings("unchecked") public static Runnable forgetEarlierFounders() {
        try {
            var field = AbilityDiversityIndex.class.getDeclaredField("recent");
            field.setAccessible(true);
            var recent = (java.util.Deque<Object>) field.get(AbilityDiversityIndex.instance());
            var before = List.copyOf(recent);
            recent.clear();
            return () -> { recent.clear(); recent.addAll(before); };
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }
}
