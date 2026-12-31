package obtuseloot.ecology;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityOutcomeObservation;
import obtuseloot.abilities.genome.ArtifactGenome;
import obtuseloot.abilities.genome.GenomeMutationEngine;
import obtuseloot.abilities.sense.Thing;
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
public class LocalEcosystem {
    private final PlayerStateStore store;
    private final ArtifactManager artifacts;
    private final LocalInheritancePool pool;
    private final Supplier<String> storageKeys;
    private final GenomeMutationEngine mutation = new GenomeMutationEngine();
    private final obtuseloot.abilities.AbilityInheritance abilities;
    private final obtuseloot.abilities.AbilityRegistry catalog;
    private final Marks marks;
    private final FollowThrough followThrough = new FollowThrough();
    private final java.util.Set<String> unreadableParents = new java.util.HashSet<>();
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts) {
        this(store, artifacts, LocalInheritancePool.decode(store.loadEcologyState()), Marks.decode(store.loadMarks()),
                new obtuseloot.abilities.AbilityRegistry().implementedOnly(), ArtifactStorageKeys::create);
    }
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool) {
        this(store, artifacts, pool, ArtifactStorageKeys::create);
    }
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool,
                          obtuseloot.abilities.AbilityRegistry catalog) {
        this(store, artifacts, pool, new Marks(), catalog, ArtifactStorageKeys::create);
    }
    public LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool, Marks marks,
                          obtuseloot.abilities.AbilityRegistry catalog) {
        this(store, artifacts, pool, marks, catalog, ArtifactStorageKeys::create);
    }
    LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool, Supplier<String> storageKeys) {
        this(store, artifacts, pool, new obtuseloot.abilities.AbilityRegistry().implementedOnly(), storageKeys);
    }
    /** Tests can replay item identities independently of the birth/parent-choice RNG. */
    LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool,
                   obtuseloot.abilities.AbilityRegistry catalog, Supplier<String> storageKeys) {
        this(store, artifacts, pool, new Marks(), catalog, storageKeys);
    }
    private LocalEcosystem(PlayerStateStore store, ArtifactManager artifacts, LocalInheritancePool pool, Marks marks,
                           obtuseloot.abilities.AbilityRegistry catalog, Supplier<String> storageKeys) {
        this.catalog = Objects.requireNonNull(catalog); this.marks = Objects.requireNonNull(marks);
        this.abilities = new obtuseloot.abilities.AbilityInheritance(catalog);
        this.store = Objects.requireNonNull(store); this.artifacts = Objects.requireNonNull(artifacts);
        this.pool = Objects.requireNonNull(pool);
        this.storageKeys = Objects.requireNonNull(storageKeys);
    }
    public LocalInheritancePool pool() { return pool; }
    public LocalEcosystemHealth healthSnapshot(WorldPosition origin) { return healthSnapshot(origin, null); }
    /** With the parent chances of the next item this holder would find here. */
    public LocalEcosystemHealth healthSnapshot(WorldPosition origin, UUID holder) {
        var settings = RuntimeSettings.get();
        var resolved = new java.util.HashMap<String, Artifact>();
        var competition = pool.competitiveEvidence(origin, settings.inheritanceRadiusChunks(),
                settings.inheritanceOutcomeWindowTicks(), candidate -> isCurrent(candidate, resolved));
        return LocalEcosystemHealth.capture(pool.gameTick(), settings.inheritanceRadiusChunks(),
                settings.inheritanceOutcomeWindowTicks(), pool.recentEvidence(origin, settings.inheritanceRadiusChunks(),
                        settings.inheritanceOutcomeWindowTicks()), competition,
                pool.selectionCandidates(origin, holder, settings.inheritanceRadiusChunks(),
                        settings.inheritanceOutcomeWindowTicks(), candidate -> isCurrent(candidate, resolved)),
                key -> resolved.computeIfAbsent(key, artifacts::resolveByStorageKey));
    }
    /** The abilities that were of measured use around there lately, each once. {@code resolved}: the items looked up already. */
    java.util.List<obtuseloot.abilities.StoredAbilities.Entry> inUse(WorldPosition origin, java.util.Map<String, Artifact> resolved) {
        var settings = RuntimeSettings.get();
        var entries = new java.util.LinkedHashMap<String, obtuseloot.abilities.StoredAbilities.Entry>();
        pool.inUse(origin, settings.inheritanceRadiusChunks(), settings.inheritanceOutcomeWindowTicks(), candidate -> isCurrent(candidate, resolved)).forEach((item, by) -> {
            var held = resolved.get(item.storageKey()).getAbilities();
            if (held != null) for (var entry : held.entries()) if (by.contains(entry.id())) entries.putIfAbsent(entry.id(), entry);
        });
        return java.util.List.copyOf(entries.values());
    }
    /** Looked up when it is first asked for, and once for a birth however many abilities that draws. */
    private static <T> Supplier<T> once(Supplier<T> source) {
        var found = new java.util.ArrayList<T>(1);
        return () -> { if (found.isEmpty()) found.add(source.get()); return found.getFirst(); };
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
    public void advanceTick() {
        pool.advanceTick(RuntimeSettings.get().inheritanceOutcomeWindowTicks());
        marks.settled();
        fortunes().settle(pool.gameTick(), standings, elsewhere);
    }
    /** Whether what items do unasked helps their holders, as trials show it ({@link Fortunes}). Read from what was saved. */
    private Fortunes fortunes;
    private Fortunes fortunes() { return fortunes == null ? fortunes = Fortunes.decode(pool.trials()) : fortunes; }
    /** How a holder stands right now, or null when they are not there. Without it nothing is tried. */
    private java.util.function.Function<UUID, Fortunes.Standing> standings;
    public void standings(java.util.function.Function<UUID, Fortunes.Standing> standings) { this.standings = standings; }
    /** Whether a holder is a spectator right now: that time is no part of how anything went for them. */
    private java.util.function.Predicate<UUID> elsewhere = holder -> false;
    public void elsewhere(java.util.function.Predicate<UUID> elsewhere) { this.elsewhere = elsewhere; }
    /**
     * One occasion in so many that an ability would answer unasked passes unanswered, at random, so that the answered
     * ones can be compared with them. Nothing else shows whether such an ability does its holder any good. Below 2
     * none passes, and then what items do unasked earns nothing beyond what the holder goes on to do with it.
     */
    private int passOneIn = 10;
    public void passOneIn(int passOneIn) { this.passOneIn = Math.max(0, passOneIn); }
    public int passOneIn() { return passOneIn; }
    /**
     * An ability is about to do {@code trial.deed()} unasked, about this kind of thing. True when it is held back for
     * comparison. When it is not and the deed has been shown to help, doing it is a measured use of the item, worth
     * what trials have shown an answer to be worth.
     */
    public boolean holdsBack(Fortunes.Trial trial, String kind) { return holdsBack(trial, kind, pool.gameTick(), java.util.concurrent.ThreadLocalRandom.current()); }
    /** {@code tick} is when in the game it happens, for a world that does several things in one step. */
    public boolean holdsBack(Fortunes.Trial trial, String kind, long tick, java.util.random.RandomGenerator random) {
        if (standings == null || !ActionTarget.valid(kind)) return false;
        var told = fortunes().held(trial, kind, tick, standings.apply(trial.holder()), passOneIn, random);
        if (told == Fortunes.Answer.PASSED) return true;
        // Asked a second time in one tick it has its answer, and what it did is counted once.
        if (told == Fortunes.Answer.ANSWERED_BEFORE) return false;
        double worth = fortunes().worth(trial.deed());
        if (worth > 0) pool.proved(trial, kind, worth, RuntimeSettings.get().inheritanceOutcomeWindowTicks());
        return false;
    }
    /**
     * The holder put an end to something an item had begun unasked, of their own will: they crouched out of a view (owner,
     * 2026-12-31). What it earned for that is taken back, and it counts against the ability ({@link LocalInheritancePool#refused}).
     */
    public void refused(Unasked what) {
        if (ActionTarget.valid(what.kind())) pool.refused(what.trial(), what.kind(), what.tick(), RuntimeSettings.get().inheritanceOutcomeWindowTicks());
    }
    /** A holder who looked on as a spectator is back in the game, before anything else happens to them. */
    public void back(UUID holder) { if (standings != null) fortunes().back(holder, pool.gameTick(), standings.apply(holder)); }
    /** The holder died: whatever was being watched for them ended there. */
    public void died(UUID holder) { fortunes().died(holder); }
    /** The holder left the server. */
    public void left(UUID holder) { fortunes().forget(holder); }
    /** What one unasked answer with this deed is worth just now; 0 when it is not shown to help. For looking at. */
    public double worth(String deed) { return fortunes().worth(deed); }
    /** What trials have shown so far, for looking at. */
    public java.util.List<Fortunes.Tried> tried() { return fortunes().tried(); }
    public Marks marks() { return marks; }
    /**
     * What an ability did counts at once when its holder asked for it by a click. Anything else counts when the holder
     * goes on to deal with what it named or was done to, as a report does. An effect that came by itself is no sign that
     * anyone wanted it, however real it is: counted each time it happened, such effects took all parenthood from the
     * abilities whose use can be seen, and items led their holders to a third as much. What is done unasked counts
     * besides when trials have shown that doing it helps ({@link #holdsBack}).
     */
    public void observe(AbilityOutcomeObservation observation) {
        if (FollowThrough.isReport(observation) || !observation.context().trigger().asked()) observe(observation, asked(observation.context().liveEvent()));
        else pool.record(observation, RuntimeSettings.get().inheritanceOutcomeWindowTicks());
    }
    /** A report asked for on that thing, or on nothing when null. */
    public void observe(AbilityOutcomeObservation report, String asked) {
        var makers = new java.util.HashMap<String, Marks.Maker>();
        for (String subject : report.result().subjects()) if (subject.startsWith(Thing.MARKED)) {
            var maker = marks.read(subject.substring(Thing.MARKED.length()), report.context().artifact().getArtifactStorageKey(), report.definition().id());
            if (maker != null) makers.put(subject, maker);
        }
        followThrough.told(report, asked, pool.gameTick(), makers);
    }
    private static String asked(org.bukkit.event.Event event) {
        if (event instanceof org.bukkit.event.player.PlayerInteractEntityEvent click) return obtuseloot.abilities.effects.ServerSurroundings.subject(click.getRightClicked());
        if (event instanceof org.bukkit.event.player.PlayerInteractEvent click && click.getClickedBlock() != null) return obtuseloot.abilities.effects.ServerSurroundings.subject(click.getClickedBlock());
        if (event instanceof org.bukkit.event.block.BlockEvent block) return obtuseloot.abilities.effects.ServerSurroundings.subject(block.getBlock());
        return null;
    }

    /** Something a holder did or met that is no click and no broken block: a jump, a meal, a blow taken. */
    public void did(UUID holder, String kind) { if (ActionTarget.valid(kind) && !kind.equals(ActionTarget.NONE)) pool.did(holder, kind); }

    /** A holder acted on something, by a click or by breaking or hitting it; returns the outcomes this settled. */
    public java.util.List<AbilityOutcomeObservation> acted(UUID holder, Thing thing, boolean click, WorldPosition where) {
        lately.addLast(new Act(where, thing.words()));
        pool.did(holder, thing.kind());
        if (lately.size() > ACTS_REMEMBERED) lately.removeFirst();
        var outcomes = new java.util.ArrayList<>(settle(holder, thing.id(), thing.kind(), click, where));
        String mark = Thing.MARKED + thing.id();
        var leader = followThrough.leader(holder, mark, click, pool.gameTick());
        outcomes.addAll(settle(holder, mark, thing.kind(), click, where));
        var thanks = leader == null ? null : thanks(leader, mark, where);
        if (thanks != null) {
            pool.record(thanks, thing.kind(), RuntimeSettings.get().inheritanceOutcomeWindowTicks());
            outcomes.add(thanks);
        }
        if (!click) marks.remove(thing.id()); // broken
        return outcomes;
    }
    /** What the item that left a mark did for whoever found the thing by it; null when that item's genes or abilities have changed since. */
    private AbilityOutcomeObservation thanks(Marks.Maker maker, String mark, WorldPosition where) {
        Artifact item;
        try { item = artifacts.resolveByStorageKey(maker.item()); }
        catch (PlayerStateLoadException exception) { return null; } // reported there, and the finder keeps their own credit
        if (!maker.genome().matches(item) || item.getAbilities() == null) return null;
        var ability = item.getAbilities().ability(maker.ability(), catalog);
        return ability == null ? null : FollowThrough.outcome(item, ability, mark, where);
    }
    /** A holder reached a remembered place. */
    public void arrived(UUID holder, String place, WorldPosition where) { settle(holder, place, ActionTarget.PLACE, false, where); }
    private java.util.List<AbilityOutcomeObservation> settle(UUID holder, String subject, String kind, boolean click, WorldPosition where) {
        var outcomes = followThrough.acted(holder, subject, click, where, pool.gameTick());
        for (var outcome : outcomes) pool.record(outcome, kind, RuntimeSettings.get().inheritanceOutcomeWindowTicks());
        return outcomes;
    }
    private record Act(WorldPosition where, String words) { }
    private static final int ACTS_REMEMBERED = 1024;
    /** What holders everywhere did lately. A founder has no parent to learn from, so it learns from those near its birthplace. */
    private final java.util.ArrayDeque<Act> lately = new java.util.ArrayDeque<>();
    public FollowThrough followThrough() { return followThrough; }
    /** What {@link #save()} does as two steps, for a periodic save that spreads the encoding over ticks. */
    public java.util.List<Runnable> saveSteps() {
        return java.util.List.of(
                // With the trials as they stand now, as save() writes them: without this a periodic save wrote the trials of
                // the last full save, and a crash took the counts and what was learned back to it.
                () -> { if (fortunes != null) pool.trials(fortunes.encode()); store.saveEcologyState(pool.encode()); },
                () -> { if (marks.changed()) { store.saveMarks(marks.encode()); marks.saved(); } });
    }
    public void save() {
        if (fortunes != null) pool.trials(fortunes.encode());
        try { store.saveEcologyState(pool.encode()); }
        finally { // one that cannot be written does not hold up the other
            if (marks.changed()) { store.saveMarks(marks.encode()); marks.saved(); }
        }
    }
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
            for (var act : lately) if (act.where().within(origin, settings.inheritanceRadiusChunks())) child.addExperience(act.words());
        } else {
            var inherited = new ArtifactGenome(seed, parent.getGenome().traits(), parent.getGenome().latentTraits(), parent.getGenome().activatedLatentTraits());
            // Ordinary small mutation uses the existing minimum active mutation stage, not an extra wild-mutation roll.
            child.setGenome(mutation.mutate(inherited, 2));
            child.setAbilities(abilities.inherit(parent, child, once(() -> inUse(origin, resolved)), random));
            parent.getExperience().forEach(child::addExperience);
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
