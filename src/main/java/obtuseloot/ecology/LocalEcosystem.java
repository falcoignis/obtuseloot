package obtuseloot.ecology;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityOutcomeObservation;
import obtuseloot.abilities.genome.ArtifactGenome;
import obtuseloot.abilities.genome.GenomeMutationEngine;
import obtuseloot.artifacts.*;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.names.ArtifactNameResolver;
import obtuseloot.persistence.PlayerStateLoadException;
import obtuseloot.persistence.PlayerStateStore;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/** Reproduction changes future item ancestry; it never removes an owned item. */
public final class LocalEcosystem {
    private final PlayerStateStore store;
    private final ArtifactManager artifacts;
    private final LocalInheritancePool pool;
    private final Supplier<String> storageKeys;
    private final GenomeMutationEngine mutation = new GenomeMutationEngine();
    private final java.util.Set<String> unreadableParents = new java.util.HashSet<>();
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts) {
        this(store, artifacts, LocalInheritancePool.decode(store.loadEcologyState()));
    }
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool) {
        this(store, artifacts, pool, ArtifactStorageKeys::create);
    }
    /** Tests can replay item identities independently of the birth/parent-choice RNG. */
    LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool,
                   Supplier<String> storageKeys) {
        this.store = Objects.requireNonNull(store); this.artifacts = Objects.requireNonNull(artifacts);
        this.pool = Objects.requireNonNull(pool);
        this.storageKeys = Objects.requireNonNull(storageKeys);
    }
    public LocalInheritancePool pool() { return pool; }
    public LocalEcosystemHealth healthSnapshot(WorldPosition origin) {
        var settings = RuntimeSettings.get();
        var resolved = new java.util.HashMap<String, Artifact>();
        var competition = pool.competitiveEvidence(origin, settings.inheritanceRadiusChunks(),
                settings.inheritanceOutcomeWindowTicks(), candidate -> isCurrent(candidate, resolved));
        return LocalEcosystemHealth.capture(pool.gameTick(), settings.inheritanceRadiusChunks(),
                settings.inheritanceOutcomeWindowTicks(), pool.recentEvidence(origin, settings.inheritanceRadiusChunks(),
                        settings.inheritanceOutcomeWindowTicks()), competition,
                key -> resolved.computeIfAbsent(key, artifacts::resolveByStorageKey));
    }
    private boolean isCurrent(LocalInheritancePool.ParentCandidate candidate, java.util.Map<String, Artifact> resolved) {
        Artifact item;
        try {
            item = resolved.computeIfAbsent(candidate.storageKey(), artifacts::resolveByStorageKey);
        } catch (PlayerStateLoadException exception) {
            // One damaged record must not stop every birth near where that item was used. The record stays untouched.
            if (unreadableParents.add(candidate.storageKey())) {
                logger().warning("[Ecology] The record of artifact " + candidate.storageKey()
                        + " cannot be read, so new artifacts do not inherit from it until it loads again: " + exception.getMessage());
            }
            return false;
        }
        if (item == null) throw new IllegalStateException("Missing reproductive parent profile " + candidate.storageKey());
        return item.getArtifactSeed() == candidate.seed() && item.getGenomeRevision() == candidate.genomeRevision();
    }
    private static Logger logger() {
        return ObtuseLoot.get() != null ? ObtuseLoot.get().getLogger() : Logger.getLogger("ObtuseLoot");
    }
    public void advanceTick() { pool.advanceTick(RuntimeSettings.get().inheritanceOutcomeWindowTicks()); }
    public void observe(AbilityOutcomeObservation observation) {
        pool.record(observation, RuntimeSettings.get().inheritanceOutcomeWindowTicks());
    }
    public void save() { store.saveEcologyState(pool.encode()); }
    public Artifact createEquipment(UUID initialHolder, EquipmentArchetype archetype, WorldPosition origin) {
        return createEquipment(initialHolder, archetype, origin, ThreadLocalRandom.current());
    }
    public Artifact createEquipment(UUID initialHolder, EquipmentArchetype archetype, WorldPosition origin, RandomGenerator random) {
        return createEquipment(initialHolder, archetype, origin, random, initialHolder);
    }
    /** The selection holder's recent action targets weight parents; null keeps pooled selection. */
    public Artifact createEquipment(UUID initialHolder, EquipmentArchetype archetype, WorldPosition origin, RandomGenerator random,
                                    UUID selectionHolder) {
        Objects.requireNonNull(origin); Objects.requireNonNull(random);
        var settings = RuntimeSettings.get();
        var resolved = new java.util.HashMap<String, Artifact>();
        var selected = pool.choose(origin, selectionHolder, settings.inheritanceRadiusChunks(), settings.inheritanceOutcomeWindowTicks(), random,
                candidate -> isCurrent(candidate, resolved));
        Artifact parent = selected == null ? null : resolved.get(selected.storageKey());
        long seed;
        do { seed = random.nextLong(); } while (seed == 0);
        Artifact child = new Artifact(initialHolder, Objects.requireNonNull(archetype));
        child.setArtifactStorageKey(storageKeys.get());
        new ArtifactSeedFactory().applySeedProfile(child, seed);
        if (parent == null) {
            child.setLatentLineage("lineage-" + ArtifactStorageKeys.itemId(child.getArtifactStorageKey()));
            child.getGenome();
        } else {
            var inherited = new ArtifactGenome(seed, parent.getGenome().traits(), parent.getGenome().latentTraits(), parent.getGenome().activatedLatentTraits());
            // Ordinary small mutation uses the existing minimum active mutation stage, not an extra wild-mutation roll.
            child.setGenome(mutation.mutate(inherited, 2));
            child.setLatentLineage(parent.getLatentLineage());
            child.setParentStorageKey(parent.getArtifactStorageKey());
            child.setParentGenomeRevision(parent.getGenomeRevision());
            child.setParentGenomeSeed(parent.getArtifactSeed());
            child.setInheritanceGeneration(Math.addExact(parent.getInheritanceGeneration(), 1));
            new ArtifactSeedFactory().inheritAffinities(child, parent);
            child.addLoreHistory("Descended from " + parent.getDisplayName());
        }
        child.setNaming(ArtifactNameResolver.initialize(child));
        artifacts.registerItem(child); // do not expose a stamped item until its profile is durable
        return child;
    }
}
