package obtuseloot.ecology;

import obtuseloot.abilities.*;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.evolution.*;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import java.util.random.RandomGenerator;

/** Recent measured evidence; spatially filtered before scoring, with no global parent fallback. */
public final class LocalInheritancePool {
    private final Map<Identity, Evidence> evidence = new LinkedHashMap<>();
    /** Per holder, the kinds of thing acted on and when last. */
    private final Map<UUID, Map<String, Long>> doings = new HashMap<>();
    private final TriggerBudgetResolver budgets = new TriggerBudgetResolver();
    private long gameTick;

    public long gameTick() { return gameTick; }
    /** Milliseconds of game time, saved with the pool. It stands still while the server is off or nobody plays, and slows down with it. */
    public long gameTimeMs() { return gameTick * 50L; }
    public void advanceTick(long windowTicks) {
        gameTick = Math.addExact(gameTick, 1);
        if (gameTick % 100 != 0) return;
        prune(windowTicks);
        for (var kinds : doings.values()) kinds.values().removeIf(tick -> tick <= gameTick - windowTicks);
        doings.values().removeIf(Map::isEmpty);
    }
    public void record(AbilityOutcomeObservation observation, long windowTicks) {
        record(observation, ActionTarget.of(observation.context().trigger(), observation.context().liveEvent()), windowTicks);
    }
    /** {@code target} is the kind of block or creature acted on. */
    public void record(AbilityOutcomeObservation observation, String target, long windowTicks) {
        if (!ActionTarget.valid(target)) throw new IllegalArgumentException("Invalid action target");
        if (!observation.liveMeasured() || observation.context().position() == null) return;
        var artifact = observation.context().artifact();
        if (!ArtifactStorageKeys.isItem(artifact.getArtifactStorageKey())) return;
        ArtifactStorageKeys.itemId(artifact.getArtifactStorageKey());
        var budget = budgets.resolve(observation.definition(), observation.context());
        var result = observation.result();
        var outcome = new UtilityOutcomeRecord(result.abilityId(), result.mechanic(), result.trigger(), result.status(),
                result.outcomeType(), result.meaningfulOutcome(), observation.context().runtimeContext() != null
                && observation.context().runtimeContext().intentional(), 1.0, budget.triggerCost() + budget.evaluationCost(),
                observation.context().source(), gameTick, result.observationKey(), result.performance(), observation.context().genomeRevision());
        var identity = new Identity(artifact.getArtifactStorageKey(), observation.context().genomeRevision());
        Evidence current = evidence.computeIfAbsent(identity, ignored -> new Evidence(identity, artifact.getLatentLineage()));
        current.samples.addLast(new Sample(gameTick, observation.context().position(), outcome, result.holderId(),
                target));
        prune(windowTicks);
    }
    /** The source of a use that was counted because the deed had been shown to help. */
    static final String BY_PROOF = "proof";
    /**
     * An item did, unasked, a deed that trials have shown to help ({@link Fortunes}): a measured use like any other, for
     * the kind of thing the occasion was about, worth what an answer has been shown to be worth.
     */
    public void proved(Fortunes.Trial trial, String kind, double worth, long windowTicks) {
        if (!ActionTarget.valid(kind) || !(worth > 0) || !Double.isFinite(worth)) throw new IllegalArgumentException("Invalid proven use");
        var artifact = trial.item();
        if (trial.where() == null || trial.genome() == null || !ArtifactStorageKeys.isItem(artifact.getArtifactStorageKey())) return;
        var outcome = new UtilityOutcomeRecord(trial.ability().id(), trial.ability().mechanic(), trial.occasion(), AbilityExecutionStatus.SUCCESS,
                AbilityOutcomeType.WORLD_INTERACTION, true, false, 1.0, 0, BY_PROOF, gameTick, null,
                new obtuseloot.abilities.AbilityPerformanceMeasurement(worth, 0), trial.genome());
        var identity = new Identity(artifact.getArtifactStorageKey(), trial.genome());
        Evidence current = evidence.computeIfAbsent(identity, ignored -> new Evidence(identity, artifact.getLatentLineage()));
        current.samples.addLast(new Sample(gameTick, trial.where(), outcome, trial.holder(), kind));
        prune(windowTicks);
    }
    /** The source of an outcome that the holder put an end to themselves. */
    static final String BY_REFUSAL = "refused";
    /**
     * The holder ended, of their own will, what an item had begun unasked at {@code began}. What doing it had earned is
     * taken back, and it is kept as a refusal, which lasts as long as a use does. A refusal weighs what one plain use
     * weighs: an item's chance to be a parent is multiplied by the share that its uses have among its uses and refusals
     * together, whatever it was used for. Ten plain uses and one refusal leave ten elevenths of its chance beside the
     * other items; a use by trial is worth less than a plain one, so against those a refusal weighs more. It is a chance
     * beside others: where no other item is of use, that item is the parent still. Nothing is ever below zero. An
     * ability refused as much as it was of use is not in use there ({@link #inUse}).
     */
    public void refused(Fortunes.Trial trial, String kind, long began, long windowTicks) {
        if (!ActionTarget.valid(kind)) throw new IllegalArgumentException("Invalid action target");
        var artifact = trial.item();
        if (trial.where() == null || trial.genome() == null || !ArtifactStorageKeys.isItem(artifact.getArtifactStorageKey())) return;
        var identity = new Identity(artifact.getArtifactStorageKey(), trial.genome());
        Evidence current = evidence.computeIfAbsent(identity, ignored -> new Evidence(identity, artifact.getLatentLineage()));
        current.samples.removeIf(sample -> sample.tick == began && BY_PROOF.equals(sample.outcome.source()) && sample.outcome.abilityId().equals(trial.ability().id()));
        current.samples.addLast(new Sample(gameTick, trial.where(), new UtilityOutcomeRecord(trial.ability().id(), trial.ability().mechanic(), trial.occasion(),
                AbilityExecutionStatus.NO_OP, AbilityOutcomeType.WORLD_INTERACTION, false, false, 1.0, 0, BY_REFUSAL, gameTick, null, null, trial.genome()), trial.holder(), kind));
        prune(windowTicks);
    }
    private static boolean refusal(Sample sample) { return BY_REFUSAL.equals(sample.outcome.source()); }
    /** What trials have shown of every deed, kept here only so that it is saved and read with the rest. */
    private String trials = "";
    public String trials() { return trials; }
    public void trials(String trials) { this.trials = trials == null ? "" : trials; }
    /** Everyone with useful measured activity here, with all of it added up. For reading only: births do not use this sum. */
    public List<ParentCandidate> candidates(WorldPosition origin, int radiusChunks, long windowTicks) {
        prune(windowTicks);
        return competitiveEvidence(origin, radiusChunks, windowTicks, candidate -> true).stream().map(LocalEvidence::individual)
                .filter(candidate -> Double.isFinite(candidate.fitness()) && candidate.fitness() > 0).toList();
    }
    /** {@link #selectionCandidates} without regard to outdated genes. */
    public List<ParentCandidate> candidates(WorldPosition origin, UUID holder, int radiusChunks, long windowTicks) {
        prune(windowTicks);
        return selectionCandidates(origin, holder, radiusChunks, windowTicks, candidate -> true);
    }

    /**
     * The list {@link #choose} draws from. A new item is meant for one of the kinds of thing its holder deals with, each
     * equally likely, and its parent is one that was of use for that kind. So the fitness here is a probability: the mean,
     * over those kinds, of the parent's share in all measured use for the kind. How much of one thing a holder does counts
     * for nothing: breaking a thousand stones is still one kind of doing, and says little about what an item could add.
     * Moving about and returning to a place are kinds that everybody deals with. When no item was of use for anything this
     * holder acts on, or there is no holder, every kind served here counts.
     */
    public List<ParentCandidate> selectionCandidates(WorldPosition origin, UUID holder, int radiusChunks, long windowTicks,
            java.util.function.Predicate<ParentCandidate> currentGenome) {
        var competition = competitiveEvidence(origin, radiusChunks, windowTicks, currentGenome);
        var used = new TreeMap<String, Double>();
        for (var local : competition) local.targetFitness().forEach((kind, fitness) -> { if (fitness > 0 && Double.isFinite(fitness)) used.merge(kind, fitness, Double::sum); });
        var kinds = new TreeSet<>(used.keySet());
        kinds.retainAll(kindsOf(holder, windowTicks));
        if (kinds.isEmpty()) kinds.addAll(used.keySet());
        else for (String kind : ActionTarget.EVERYONES) if (used.containsKey(kind)) kinds.add(kind);
        var result = new ArrayList<ParentCandidate>();
        for (var local : competition) {
            var individual = local.individual();
            double chance = 0;
            for (String kind : kinds) {
                double fitness = local.targetFitness().getOrDefault(kind, 0.0);
                if (Double.isFinite(fitness)) chance += fitness / used.get(kind) / kinds.size();
            }
            // After the shares are taken, or the only item of use for a kind would lose nothing by being refused.
            chance *= local.stands();
            if (chance > 0) result.add(new ParentCandidate(individual.storageKey(), individual.seed(), individual.genomeRevision(),
                    individual.lineageId(), chance, individual.attempts()));
        }
        return result;
    }

    /**
     * The abilities that were of measured use around there within the window, by the item that has them. It goes by reach,
     * window, present genes and the nearest kind of place, as {@link #competitiveEvidence} does for parents, and not by
     * what the holder deals with, which decides among those who the parent is. One that its holders there refused as much
     * as it was of use to them is not among them ({@link #refused}).
     */
    public Map<ParentCandidate, Set<String>> inUse(WorldPosition origin, int radiusChunks, long windowTicks, java.util.function.Predicate<ParentCandidate> currentGenome) {
        var found = new LinkedHashMap<ParentCandidate, Map<String, Double>>();
        double nearest = Double.POSITIVE_INFINITY;
        for (Evidence parent : evidence.values()) {
            var candidate = new ParentCandidate(parent.identity.key(), parent.identity.genome().seed(), parent.identity.genome().revision(), parent.lineage, 0, 0);
            Boolean current = null;
            for (Sample sample : parent.samples) {
                if (sample.tick <= gameTick - windowTicks || !sample.position.within(origin, radiusChunks) || !(use(sample.outcome) > 0)) continue;
                double distance = habitatDistance(origin.habitat(), sample.position.habitat());
                if (!(distance <= nearest) || !Double.isFinite(distance)) continue;
                if (current == null) current = currentGenome.test(candidate);
                if (!current) break;
                if (distance < nearest) { nearest = distance; found.clear(); }
                found.computeIfAbsent(candidate, ignored -> new TreeMap<>()).merge(sample.outcome.abilityId(), use(sample.outcome), Double::sum);
            }
        }
        // Only now is it known which kind of place is the nearest one with a use in it: what was refused there is taken off.
        for (Evidence parent : evidence.values()) {
            var uses = found.get(new ParentCandidate(parent.identity.key(), parent.identity.genome().seed(), parent.identity.genome().revision(), parent.lineage, 0, 0));
            if (uses != null) for (Sample sample : parent.samples)
                if (refusal(sample) && sample.tick > gameTick - windowTicks && sample.position.within(origin, radiusChunks)
                        && habitatDistance(origin.habitat(), sample.position.habitat()) == nearest) uses.computeIfPresent(sample.outcome.abilityId(), (ability, use) -> use - 1);
        }
        var inUse = new LinkedHashMap<ParentCandidate, Set<String>>();
        found.forEach((item, uses) -> { uses.values().removeIf(use -> !(use > 0)); if (!uses.isEmpty()) inUse.put(item, new TreeSet<>(uses.keySet())); });
        return inUse;
    }

    /** The holder acted on this kind of thing. Forgotten after the evidence window and when the server stops. */
    void did(UUID holder, String kind) { doings.computeIfAbsent(holder, ignored -> new HashMap<>()).put(kind, gameTick); }
    /** The kinds of thing the holder acted on lately, or that an item measurably did something for in their hands. */
    public Set<String> kindsOf(UUID holder, long windowTicks) {
        var kinds = new TreeSet<String>();
        if (holder == null) return kinds;
        long cutoff = gameTick - windowTicks;
        doings.getOrDefault(holder, Map.of()).forEach((kind, tick) -> { if (tick > cutoff) kinds.add(kind); });
        for (Evidence parent : evidence.values()) for (Sample sample : parent.samples)
            if (sample.tick > cutoff && holder.equals(sample.holder) && !FollowThrough.BY_MARK.equals(sample.outcome.source()) && !refusal(sample)) kinds.add(sample.target);
        return kinds;
    }
    /** A read-only census, including failures; it never advances time or prunes persisted evidence. */
    public List<LocalEvidence> recentEvidence(WorldPosition origin, int radiusChunks, long windowTicks) {
        return summarize(origin, radiusChunks, windowTicks, sample -> true, identity -> true);
    }

    /** Find the nearest supported measured column before scoring. Failures participate; old genes do not. */
    public List<LocalEvidence> competitiveEvidence(WorldPosition origin, int radiusChunks, long windowTicks,
            java.util.function.Predicate<ParentCandidate> currentGenome) {
        var current = new HashSet<Identity>();
        for (var local : recentEvidence(origin, radiusChunks, windowTicks)) {
            var candidate = local.individual();
            if (currentGenome.test(candidate)) current.add(new Identity(candidate.storageKey(),
                    new GenomeRevision(candidate.seed(), candidate.genomeRevision())));
        }
        double nearest = Double.POSITIVE_INFINITY;
        long cutoff = gameTick - windowTicks;
        for (Evidence parent : evidence.values()) {
            if (!current.contains(parent.identity)) continue;
            for (Sample sample : parent.samples) {
                // Where something was refused is no place that anything was tried for: it shuts out nobody else's uses.
                if (sample.tick <= cutoff || !sample.position.within(origin, radiusChunks) || refusal(sample)) continue;
                nearest = Math.min(nearest, habitatDistance(origin.habitat(), sample.position.habitat()));
            }
        }
        if (!Double.isFinite(nearest)) return List.of();
        double distance = nearest;
        return summarize(origin, radiusChunks, windowTicks,
                sample -> habitatDistance(origin.habitat(), sample.position.habitat()) == distance, current::contains);
    }
    private static double habitatDistance(HabitatContext target, HabitatContext sample) {
        if (target == null || sample == null) return target == sample ? 0 : Double.POSITIVE_INFINITY;
        return target.distanceTo(sample);
    }
    private List<LocalEvidence> summarize(WorldPosition origin, int radiusChunks, long windowTicks,
            java.util.function.Predicate<Sample> relevant, java.util.function.Predicate<Identity> current) {
        Objects.requireNonNull(origin);
        if (radiusChunks <= 0 || windowTicks <= 0) throw new IllegalArgumentException("Positive radius/window required");
        var result = new ArrayList<LocalEvidence>();
        long cutoff = gameTick - windowTicks;
        for (Evidence parent : evidence.values()) {
            if (!current.test(parent.identity)) continue;
            var profiles = new LinkedHashMap<String, OutcomeUtilityProfile>();
            var performance = new LinkedHashMap<String, PerformanceAccumulator>();
            var targetFitness = new TreeMap<String, Double>();
            var counted = new HashSet<String>();
            int attempts = 0, refused = 0;
            for (Sample sample : parent.samples) {
                if (sample.tick <= cutoff || !sample.position.within(origin, radiusChunks) || !relevant.test(sample)) continue;
                String key = sample.outcome.mechanic() + "@" + sample.outcome.trigger();
                profiles.computeIfAbsent(key, OutcomeUtilityProfile::new).ingest(sample.outcome, new ValidatedOutcomeClassifier());
                // Being of use for one thing many times is one use: going back and forth to a chest serves nobody better.
                String what = sample.outcome.observationKey();
                boolean again = what != null && sample.outcome.meaningfulOutcome() && !counted.add(sample.target + " " + what);
                targetFitness.merge(sample.target, again ? 0 : use(sample.outcome), Double::sum);
                if (sample.outcome.performance() != null)
                    performance.computeIfAbsent(key, ignored -> new PerformanceAccumulator()).add(sample.outcome.performance());
                attempts++;
                if (refusal(sample)) refused++;
            }
            if (attempts == 0) continue;
            var activities = new LinkedHashMap<String, MechanicUtilitySignal>();
            profiles.forEach((key, profile) -> activities.put(key, profile.snapshot()));
            // Fitness is all measured use in the window; an attempt divisor would turn recovery into a benefit.
            double used = targetFitness.values().stream().mapToDouble(Double::doubleValue).sum();
            double stands = refused > 0 && used > 0 ? used / (used + refused) : 1, fitness = used * stands;
            var measured = new LinkedHashMap<String, PerformanceSummary>();
            performance.forEach((key, value) -> measured.put(key, value.snapshot()));
            result.add(new LocalEvidence(new ParentCandidate(parent.identity.key(), parent.identity.genome().seed(),
                    parent.identity.genome().revision(), parent.lineage, fitness, attempts), activities, measured, targetFitness, stands));
        }
        return List.copyOf(result);
    }

    /**
     * What one outcome was worth: the benefit measured in the game, one if it has no size, nothing if it did not work.
     * No weight for the type of ability or for how it was started, and no bonus or penalty; what a holder's own refusal
     * takes off is taken off the item's uses together ({@link #refused}).
     */
    private static double use(UtilityOutcomeRecord outcome) {
        if (!outcome.meaningfulOutcome()) return 0;
        return outcome.performance() == null ? 1 : outcome.performance().benefit();
    }

    public ParentCandidate choose(WorldPosition origin, int radiusChunks, long windowTicks, RandomGenerator random) {
        return choose(origin, radiusChunks, windowTicks, random, candidate -> true);
    }
    public ParentCandidate choose(WorldPosition origin, int radiusChunks, long windowTicks, RandomGenerator random,
                                  java.util.function.Predicate<ParentCandidate> eligible) {
        return choose(origin, null, radiusChunks, windowTicks, random, eligible);
    }
    public ParentCandidate choose(WorldPosition origin, UUID holder, int radiusChunks, long windowTicks, RandomGenerator random,
                                  java.util.function.Predicate<ParentCandidate> eligible) {
        prune(windowTicks);
        List<ParentCandidate> candidates = selectionCandidates(origin, holder, radiusChunks, windowTicks, eligible);
        double total = candidates.stream().mapToDouble(ParentCandidate::fitness).sum();
        if (candidates.isEmpty()) return null;
        double roll = random.nextDouble() * total;
        for (ParentCandidate candidate : candidates) {
            roll -= candidate.fitness;
            if (roll < 0) return candidate;
        }
        return candidates.getLast();
    }
    public void forget(String key) { evidence.keySet().removeIf(identity -> identity.key().equals(key)); }
    /** The tick and the window of the last pruning. Within one tick the same window has nothing more to remove. */
    private long prunedTick = Long.MIN_VALUE, prunedWindow;
    private void prune(long windowTicks) {
        if (windowTicks <= 0) throw new IllegalArgumentException("Outcome window must be positive game ticks");
        // Every outcome comes through here, and this walks everything the place remembers.
        if (prunedTick == gameTick && prunedWindow == windowTicks) return;
        prunedTick = gameTick; prunedWindow = windowTicks;
        long cutoff = gameTick - windowTicks;
        for (Evidence parent : evidence.values()) {
            while (!parent.samples.isEmpty() && parent.samples.getFirst().tick <= cutoff) parent.samples.removeFirst();
        }
        evidence.values().removeIf(parent -> parent.samples.isEmpty());
    }
    private Makes makes = new Makes();
    /** How much the items made lately tell or do, for ranking a new one. Kept with the rest of what the place remembers. */
    public Makes makes() { return makes; }
    public String encode() {
        var yaml = new YamlConfiguration();
        yaml.set("version", 6); yaml.set("game-tick", gameTick); yaml.set("parent-count", evidence.size());
        if (!trials.isEmpty()) yaml.set("trials", trials);
        // Written only when there is any, so a place that made nothing is stored as it always was.
        if (!makes.snapshot().isEmpty()) yaml.set("made", makes.snapshot());
        int index = 0;
        for (Evidence parent : evidence.values()) {
            String base = "parents." + index++ + ".";
            yaml.set(base + "key", parent.identity.key()); yaml.set(base + "seed", parent.identity.genome().seed());
            yaml.set(base + "genome-revision", parent.identity.genome().revision()); yaml.set(base + "lineage", parent.lineage);
            yaml.set(base + "sample-count", parent.samples.size());
            int attempt = 0;
            for (Sample sample : parent.samples) {
                String path = base + "samples." + attempt++ + ".";
                yaml.set(path + "tick", sample.tick); yaml.set(path + "world", sample.position.worldId().toString());
                yaml.set(path + "x", sample.position.x()); yaml.set(path + "z", sample.position.z());
                yaml.set(path + "holder", sample.holder.toString()); yaml.set(path + "target", sample.target);
                var habitat = sample.position.habitat();
                yaml.set(path + "habitat.kind", habitat == null ? "unknown" : habitat.columnHeightBlocks() == null ? "sky" : "roofed");
                if (habitat != null && habitat.columnHeightBlocks() != null) yaml.set(path + "habitat.column-height-blocks", habitat.columnHeightBlocks());
                var outcome = sample.outcome;
                yaml.set(path + "ability", outcome.abilityId()); yaml.set(path + "mechanic", outcome.mechanic().name());
                yaml.set(path + "trigger", outcome.trigger().name()); yaml.set(path + "status", outcome.status().name());
                yaml.set(path + "type", outcome.outcomeType().name()); yaml.set(path + "meaningful", outcome.meaningfulOutcome());
                yaml.set(path + "intentional", outcome.intentional()); yaml.set(path + "budget", outcome.budgetCost());
                yaml.set(path + "source", outcome.source()); yaml.set(path + "observation-key", outcome.observationKey());
                if (outcome.performance() != null) {
                    yaml.set(path + "performance.benefit", outcome.performance().benefit());
                    yaml.set(path + "performance.recovery-ticks", outcome.performance().recoveryTicks());
                }
            }
        }
        return yaml.saveToString();
    }
    public static LocalInheritancePool decode(String encoded) {
        var pool = new LocalInheritancePool();
        if (encoded == null) return pool;
        try {
            var yaml = new YamlConfiguration(); yaml.loadFromString(encoded);
            if (yaml.getInt("version", 0) != 6 || !yaml.isLong("game-tick") && !yaml.isInt("game-tick")) throw new IllegalArgumentException("Invalid ecology version/clock");
            pool.gameTick = yaml.getLong("game-tick");
            if (pool.gameTick < 0) throw new IllegalArgumentException("Negative game tick");
            pool.makes = Makes.of(yaml.getIntegerList("made"));
            pool.trials = yaml.getString("trials", "");
            var parents = yaml.getConfigurationSection("parents");
            int parentCount = parents == null ? 0 : parents.getKeys(false).size();
            if (!yaml.isInt("parent-count") || yaml.getInt("parent-count") != parentCount) throw new IllegalArgumentException("Incomplete ecology parent state");
            for (String name : parents == null ? Set.<String>of() : parents.getKeys(false)) {
                String base = "parents." + name + ".";
                String key = Objects.requireNonNull(yaml.getString(base + "key"));
                ArtifactStorageKeys.itemId(key);
                if (!yaml.isLong(base + "seed") && !yaml.isInt(base + "seed"))
                    throw new IllegalArgumentException("Missing reproductive genome seed");
                long seed = yaml.getLong(base + "seed");
                if (!yaml.isLong(base + "genome-revision") && !yaml.isInt(base + "genome-revision"))
                    throw new IllegalArgumentException("Missing reproductive genome revision");
                var identity = new Identity(key, new GenomeRevision(seed, yaml.getLong(base + "genome-revision")));
                if (pool.evidence.containsKey(identity)) throw new IllegalArgumentException("Duplicate ecology identity");
                var parent = new Evidence(identity, Objects.requireNonNull(yaml.getString(base + "lineage")));
                var samples = Objects.requireNonNull(yaml.getConfigurationSection(base + "samples"));
                if (parent.lineage.isBlank() || !yaml.isInt(base + "sample-count") || yaml.getInt(base + "sample-count") != samples.getKeys(false).size()) throw new IllegalArgumentException("Incomplete ecology evidence");
                long previous = -1;
                for (String item : samples.getKeys(false)) {
                    String path = base + "samples." + item + ".";
                    if (!yaml.isInt(path + "tick") && !yaml.isLong(path + "tick")) throw new IllegalArgumentException("Invalid evidence clock");
                    long tick = yaml.getLong(path + "tick", -1);
                    if (tick < 0 || tick < previous || tick > pool.gameTick) throw new IllegalArgumentException("Invalid evidence time");
                    previous = tick;
                    if (!yaml.isDouble(path + "x") && !yaml.isInt(path + "x") || !yaml.isDouble(path + "z") && !yaml.isInt(path + "z")) throw new IllegalArgumentException("Missing evidence position");
                    String kind = Objects.requireNonNull(yaml.getString(path + "habitat.kind"));
                    HabitatContext habitat = switch (kind) {
                        case "unknown", "sky" -> {
                            if (yaml.contains(path + "habitat.column-height-blocks")) throw new IllegalArgumentException("Unexpected column-height evidence");
                            yield kind.equals("sky") ? new HabitatContext(null) : null;
                        }
                        case "roofed" -> {
                            if (!yaml.isInt(path + "habitat.column-height-blocks")) throw new IllegalArgumentException("Missing column-height evidence");
                            yield new HabitatContext(yaml.getInt(path + "habitat.column-height-blocks"));
                        }
                        default -> throw new IllegalArgumentException("Unknown habitat kind");
                    };
                    var position = new WorldPosition(UUID.fromString(yaml.getString(path + "world")), yaml.getDouble(path + "x"), yaml.getDouble(path + "z"), habitat);
                    var status = AbilityExecutionStatus.valueOf(yaml.getString(path + "status"));
                    if (!yaml.isBoolean(path + "meaningful") || !yaml.isBoolean(path + "intentional")) throw new IllegalArgumentException("Missing outcome flags");
                    boolean meaningful = yaml.getBoolean(path + "meaningful");
                    double budget = yaml.getDouble(path + "budget", Double.NaN);
                    if (!Double.isFinite(budget) || budget < 0 || status != AbilityExecutionStatus.SUCCESS && status != AbilityExecutionStatus.NO_OP
                            || meaningful != (status == AbilityExecutionStatus.SUCCESS)) throw new IllegalArgumentException("Invalid measured evidence");
                    AbilityPerformanceMeasurement performance = null;
                    if (yaml.contains(path + "performance")) {
                        if (!(yaml.get(path + "performance.benefit") instanceof Number benefit)
                                || !(yaml.get(path + "performance.recovery-ticks") instanceof Long
                                || yaml.get(path + "performance.recovery-ticks") instanceof Integer))
                            throw new IllegalArgumentException("Incomplete performance evidence");
                        performance = new AbilityPerformanceMeasurement(benefit.doubleValue(), yaml.getLong(path + "performance.recovery-ticks"));
                        if ((performance.benefit() > 0) != meaningful) throw new IllegalArgumentException("Inconsistent performance evidence");
                    }
                    var outcome = new UtilityOutcomeRecord(Objects.requireNonNull(yaml.getString(path + "ability")),
                            AbilityMechanic.valueOf(yaml.getString(path + "mechanic")), AbilityTrigger.valueOf(yaml.getString(path + "trigger")),
                            status, AbilityOutcomeType.valueOf(yaml.getString(path + "type")), meaningful, yaml.getBoolean(path + "intentional"),
                            1.0, budget, Objects.requireNonNull(yaml.getString(path + "source")), tick, yaml.getString(path + "observation-key"), performance, identity.genome());
                    var holder = UUID.fromString(Objects.requireNonNull(yaml.getString(path + "holder"), "Missing evidence holder"));
                    String target = Objects.requireNonNull(yaml.getString(path + "target"), "Missing action target");
                    if (!ActionTarget.valid(target)) throw new IllegalArgumentException("Invalid action target");
                    parent.samples.addLast(new Sample(tick, position, outcome, holder, target));
                }
                pool.evidence.put(identity, parent);
            }
            return pool;
        } catch (Exception exception) { throw new IllegalStateException("Unreadable local ecology state; refusing a silent reset", exception); }
    }
    public record ParentCandidate(String storageKey, long seed, long genomeRevision, String lineageId, double fitness, int attempts) { }
    public record PerformanceSummary(long samples, double meanBenefit, double meanRecoveryTicks) { }
    /**
     * Target fitness uses the pooled formula restricted to samples measured on each action target, before what was
     * refused is taken off: {@code stands} is the share that is left, 1 when nothing was refused.
     */
    public record LocalEvidence(ParentCandidate individual, Map<String, MechanicUtilitySignal> activities,
                                Map<String, PerformanceSummary> performance, Map<String, Double> targetFitness, double stands) {
        public LocalEvidence {
            activities = Collections.unmodifiableMap(new LinkedHashMap<>(activities));
            performance = Collections.unmodifiableMap(new LinkedHashMap<>(performance));
            targetFitness = Collections.unmodifiableMap(new LinkedHashMap<>(targetFitness));
        }
    }
    private static final class PerformanceAccumulator {
        long count; double benefit, recovery;
        void add(AbilityPerformanceMeasurement sample) {
            count++;
            benefit += (sample.benefit() - benefit) / count;
            recovery += (sample.recoveryTicks() - recovery) / count;
        }
        PerformanceSummary snapshot() { return new PerformanceSummary(count, benefit, recovery); }
    }
    private record Identity(String key, GenomeRevision genome) { }
    private record Sample(long tick, WorldPosition position, UtilityOutcomeRecord outcome, UUID holder, String target) {
        Sample { Objects.requireNonNull(holder); Objects.requireNonNull(target); }
    }
    private static final class Evidence {
        final Identity identity; final String lineage; final Deque<Sample> samples = new ArrayDeque<>();
        Evidence(Identity identity, String lineage) { this.identity = identity; this.lineage = lineage; }
    }
}
