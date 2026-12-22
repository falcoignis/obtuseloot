package obtuseloot.evolution;

import obtuseloot.telemetry.EcosystemTelemetryEmitter;
import obtuseloot.telemetry.EcosystemTelemetryEventType;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public class NichePopulationTracker {
    private static final double COMPETITION_SHARE_WEIGHT = 3.0D;
    private static final double COMPETITION_SATURATION_WEIGHT = 1.0D;
    private static final double COMPETITION_DENSITY_WEIGHT = 0.60D;

    private final EcosystemRoleClassifier classifier;
    private final EcosystemSaturationModel saturationModel;
    private final Map<Long, ArtifactNicheProfile> nicheProfilesByArtifact = new ConcurrentHashMap<>();
    private final EcosystemCarryingCapacityModel carryingCapacityModel = new EcosystemCarryingCapacityModel();
    private final Map<Long, Map<String, MechanicUtilitySignal>> signalsByArtifact = new ConcurrentHashMap<>();
    /** Utility and budget deltas accumulated since the last ecology evaluation. */
    private final Map<Long, Map<String, IntervalEvidence>> intervalEvidenceByArtifact = new TreeMap<>();
    private record IntervalEvidence(double utility, double budget) {
        IntervalEvidence plus(IntervalEvidence other) {
            return new IntervalEvidence(utility + other.utility, budget + other.budget);
        }
    }
    private final Map<Long, Double> specializationScoreByArtifact = new ConcurrentHashMap<>();
    private final Set<Long> activeArtifacts = ConcurrentHashMap.newKeySet();
    /** Active items nobody has equipped any more. Each leaves when an interval closes in which it did nothing. */
    private final Set<Long> outOfPlay = ConcurrentHashMap.newKeySet();
    /** Counts changes to what {@link #rollups()} reads. Raised after each change, inside the lock that made it. */
    private volatile long populationVersion;
    private volatile CountedPopulation countedPopulation;
    private record CountedPopulation(long version, Map<MechanicNicheTag, NicheUtilityRollup> rollups) {
    }
    private volatile EcosystemTelemetryEmitter telemetryEmitter;

    // ---------- bifurcation support ----------
    private final NicheBifurcationRegistry bifurcationRegistry;

    /**
     * Dynamic niche assignment for individual artifacts.
     * When a parent niche has bifurcated, an artifact is assigned to one of its
     * child niches and that assignment is stored here so that telemetry events
     * emitted on its behalf use the child niche name rather than the parent enum name.
     */
    private final Map<Long, String> dynamicNicheByArtifact = new ConcurrentHashMap<>();
    private final Map<Long, String> lineageByArtifact = new ConcurrentHashMap<>();
    private final Map<String, String> parentByChildNiche = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Double>> lineageAffinityByParent = new ConcurrentHashMap<>();

    /**
     * Throttle: bifurcation evaluation is only run when at least this many
     * milliseconds have elapsed since the last check.
     */
    private static final long BIFURCATION_EVAL_INTERVAL_MS = 5_000L;
    private volatile long lastBifurcationEvalMs = 0L;

    // ---------- lineage affinity accumulation ----------

    /** Outcome-quality boost per telemetry update when an artifact succeeds in its child niche. */
    private static final double LINEAGE_AFFINITY_OUTCOME_BOOST = 0.05D;
    /** Per-window decay multiplier applied to all lineage-to-child-niche affinity scores. */
    private static final double LINEAGE_AFFINITY_DECAY_RATE = 0.93D;
    /** Hard cap on how far any lineage affinity score can accumulate. */
    private static final double LINEAGE_AFFINITY_MAX = 0.90D;
    /** Entries below this value are pruned to keep maps compact. */
    private static final double LINEAGE_AFFINITY_PRUNE_THRESHOLD = 0.005D;

    // ---------- evaluation windows ----------

    /** Monotonically-increasing count of evaluation windows (each call to evaluateBifurcations). */
    private volatile int evaluationWindowCount = 0;

    private static final int STATE_VERSION = 1;
    private static final long INTERVAL_NOT_STARTED = -1L;

    public NichePopulationTracker() {
        this(new EcosystemRoleClassifier(), new EcosystemSaturationModel(), new NicheBifurcationRegistry());
    }

    public NichePopulationTracker(EcosystemRoleClassifier classifier, EcosystemSaturationModel saturationModel) {
        this(classifier, saturationModel, new NicheBifurcationRegistry());
    }

    public NichePopulationTracker(EcosystemRoleClassifier classifier,
                                   EcosystemSaturationModel saturationModel,
                                   NicheBifurcationRegistry bifurcationRegistry) {
        this.classifier           = classifier;
        this.saturationModel      = saturationModel;
        this.bifurcationRegistry  = bifurcationRegistry;
    }

    public void setTelemetryEmitter(EcosystemTelemetryEmitter telemetryEmitter) {
        this.telemetryEmitter = telemetryEmitter;
    }

    public synchronized void markCreated(long artifactSeed) {
        activeArtifacts.add(artifactSeed);
        outOfPlay.remove(artifactSeed);
        populationVersion++;
    }

    /**
     * Keeps an unequipped item in the population until an interval closes without any observation of it, so putting an
     * item away ends its niche occupancy but a brief swap, or use earlier in the same interval, does not.
     */
    public synchronized void markOutOfPlay(long artifactSeed) {
        if (activeArtifacts.contains(artifactSeed)) {
            outOfPlay.add(artifactSeed);
        }
    }

    /** Returns false when the item is not tracked and has to be brought back with {@link #restore}. */
    public synchronized boolean markInPlay(long artifactSeed) {
        outOfPlay.remove(artifactSeed);
        return activeArtifacts.contains(artifactSeed);
    }

    /**
     * Brings an item in with the lifetime totals it already has. They are the baseline for its next observation, not
     * work done in the current interval, so they count toward no child niche or lineage affinity.
     */
    public synchronized void restore(long artifactSeed, String lineageId, Map<String, MechanicUtilitySignal> signals) {
        markCreated(artifactSeed);
        if (lineageId != null && !lineageId.isBlank()) {
            lineageByArtifact.put(artifactSeed, lineageId);
        }
        if (signals == null || signals.isEmpty()) {
            return;
        }
        ArtifactNicheProfile profile = classifier.classify(signals);
        signalsByArtifact.put(artifactSeed, java.util.Collections.unmodifiableMap(new TreeMap<>(signals)));
        nicheProfilesByArtifact.put(artifactSeed, profile);
        populationVersion++;
        specializationScoreByArtifact.put(artifactSeed, profile.specialization().specializationScore());
    }

    /** The same item under a new seed: what it did in the current interval stays with it. */
    public synchronized void transferIdentity(long previousSeed, long replacementSeed, String lineageId,
                                              Map<String, MechanicUtilitySignal> signals) {
        Map<String, IntervalEvidence> evidence = intervalEvidenceByArtifact.get(previousSeed);
        markDiscarded(previousSeed);
        restore(replacementSeed, lineageId, signals);
        if (evidence != null) {
            intervalEvidenceByArtifact.put(replacementSeed, evidence);
        }
    }

    /** Lineages with at least one item in the current population. */
    public synchronized Set<String> lineagesInPlay() {
        Set<String> inPlay = new TreeSet<>();
        for (Long seed : activeArtifacts) {
            String lineageId = lineageByArtifact.get(seed);
            if (lineageId != null) {
                inPlay.add(lineageId);
            }
        }
        return inPlay;
    }

    public synchronized void markDiscarded(long artifactSeed) {
        activeArtifacts.remove(artifactSeed);
        outOfPlay.remove(artifactSeed);
        signalsByArtifact.remove(artifactSeed);
        nicheProfilesByArtifact.remove(artifactSeed);
        populationVersion++;
        specializationScoreByArtifact.remove(artifactSeed);
        dynamicNicheByArtifact.remove(artifactSeed);
        lineageByArtifact.remove(artifactSeed);
        intervalEvidenceByArtifact.remove(artifactSeed);
        EcosystemTelemetryEmitter emitter = telemetryEmitter;
        if (emitter != null) {
            emitter.forgetArtifact(artifactSeed);
        }
    }

    public void recordTelemetry(long artifactSeed, Map<String, MechanicUtilitySignal> signals) {
        recordTelemetry(artifactSeed, null, signals);
    }

    public synchronized void recordTelemetry(long artifactSeed, String lineageId, Map<String, MechanicUtilitySignal> signals) {
        if (signals == null || signals.isEmpty()) {
            return;
        }
        // Close the completed interval before ingesting its triggering observation.
        long nowMs = bifurcationRegistry.nowMs();
        if (lastBifurcationEvalMs == INTERVAL_NOT_STARTED) {
            lastBifurcationEvalMs = nowMs;
        } else if (nowMs - lastBifurcationEvalMs >= BIFURCATION_EVAL_INTERVAL_MS) {
            evaluateBifurcations(nowMs);
        }
        if (lineageId != null && !lineageId.isBlank()) {
            lineageByArtifact.put(artifactSeed, lineageId);
        }
        activeArtifacts.add(artifactSeed);
        ArtifactNicheProfile previous = nicheProfilesByArtifact.get(artifactSeed);
        accumulateIntervalEvidence(artifactSeed, signals);
        signalsByArtifact.put(artifactSeed, java.util.Collections.unmodifiableMap(new TreeMap<>(signals)));
        ArtifactNicheProfile next = classifier.classify(signals);
        nicheProfilesByArtifact.put(artifactSeed, next);
        populationVersion++;
        double previousSpecialization = specializationScoreByArtifact.getOrDefault(artifactSeed, next.specialization().specializationScore());
        double specializationTrajectory = next.specialization().specializationScore() - previousSpecialization;
        specializationScoreByArtifact.put(artifactSeed, next.specialization().specializationScore());

        // A changed parent invalidates an old child immediately; new membership waits for interval close.
        String currentChild = dynamicNicheByArtifact.get(artifactSeed);
        if (currentChild != null && !next.dominantNiche().name().equals(parentByChildNiche.get(currentChild))) {
            dynamicNicheByArtifact.remove(artifactSeed);
        }

        // Update lineage-to-child-niche affinity from observed outcomes
        updateLineageAffinityFromSignals(artifactSeed, signals);

        if (previous != null && previous.dominantNiche() != next.dominantNiche() && telemetryEmitter != null) {
            telemetryEmitter.emit(EcosystemTelemetryEventType.NICHE_CLASSIFICATION_CHANGE,
                    artifactSeed,
                    "",
                    next.dominantNiche().name(),
                    Map.of("from", previous.dominantNiche().name(),
                            "to", next.dominantNiche().name(),
                            "subniche", next.specialization().dominantSubniche(),
                            "specialization_pressure", String.valueOf(next.specialization().specializationScore()),
                            "specialization_trajectory", String.valueOf(specializationTrajectory),
                            "context_tags", "niche-reclassification"));
        }

    }

    private void accumulateIntervalEvidence(long seed, Map<String, MechanicUtilitySignal> signals) {
        Map<String, MechanicUtilitySignal> previous = signalsByArtifact.getOrDefault(seed, Map.of());
        Map<String, IntervalEvidence> interval = intervalEvidenceByArtifact.computeIfAbsent(seed, ignored -> new TreeMap<>());
        for (Map.Entry<String, MechanicUtilitySignal> entry : signals.entrySet()) {
            MechanicUtilitySignal next = entry.getValue();
            MechanicUtilitySignal before = previous.get(entry.getKey());
            // The input is a cumulative snapshot; never count an unchanged signal again.
            double utility = next.validatedUtility() - (before == null ? 0.0D : before.validatedUtility());
            double budget = next.budgetConsumed() - (before == null ? 0.0D : before.budgetConsumed());
            interval.merge(entry.getKey(), new IntervalEvidence(utility, budget), IntervalEvidence::plus);
        }
    }

    /**
     * Evaluate all currently-occupied niches for bifurcation conditions and
     * emit {@link EcosystemTelemetryEventType#NICHE_BIFURCATION} events when
     * one is triggered.
     *
     * <p>Two independent signals are combined:</p>
     * <ol>
     *   <li><b>saturationPenalty</b> – niche is overcrowded with below-mean utility.</li>
     *   <li><b>meanSpecialization</b> – the average artifact-level specialization score
     *       inside the niche, indicating that occupants have become differentiated.
     *       This signal is independent of saturationPenalty's utility-density gate,
     *       so both can be simultaneously non-zero.</li>
     * </ol>
     *
     * <p>This method is also exposed publicly so that integration tests can
     * drive bifurcation directly without depending on real-time waits.</p>
     */
    public synchronized void evaluateBifurcations(long nowMs) {
        // Explicit evaluations and throttled evaluations close the same existing interval.
        lastBifurcationEvalMs = nowMs;
        evaluationWindowCount++;
        for (Long seed : List.copyOf(outOfPlay)) {
            if (!intervalEvidenceByArtifact.containsKey(seed)) {
                markDiscarded(seed);
            }
        }

        // An empty population splits nothing, but its child niches still have to go through collapse below.
        Map<MechanicNicheTag, NicheUtilityRollup> allRollups = rollups();
        double totalPopulation = allRollups.values().stream().mapToDouble(NicheUtilityRollup::occupancy).sum();
        boolean bifurcatedThisCycle = false;
        for (Map.Entry<MechanicNicheTag, NicheUtilityRollup> entry : allRollups.entrySet()) {
            if (bifurcatedThisCycle) {
                continue;
            }
            MechanicNicheTag nicheTag = entry.getKey();
            NicheUtilityRollup nicheRollup = entry.getValue();
            String nicheName = nicheTag.name();
            // Members already absorbed into this niche's children relieve the parent's own pressure.
            double residual = Math.max(0.0D, nicheRollup.occupancy() - absorbedOccupancy(nicheTag));
            NicheUtilityRollup parentRollup = new NicheUtilityRollup(nicheTag, nicheRollup.activeArtifacts(), nicheRollup.attempts(),
                    nicheRollup.meaningfulOutcomes(), nicheRollup.validatedUtility(), nicheRollup.budgetConsumed(), residual);
            Map<MechanicNicheTag, NicheUtilityRollup> parentView = new EnumMap<>(allRollups);
            parentView.put(nicheTag, parentRollup);
            double nicheShare = totalPopulation <= 0.0D ? 0.0D : residual / totalPopulation;

            RolePressureMetrics pressure = saturationModel.pressureFor(nicheTag, parentRollup, parentView);
            // Use mean artifact specialization score as the "specialization" dimension.
            // This is independent of saturationPenalty and can be simultaneously high
            // even when the niche has below-mean utility density.
            double meanSpecialization = meanSpecializationFor(nicheTag);

            Optional<NicheBifurcation> maybeBifurcation = bifurcationRegistry.evaluateBifurcation(
                    nicheName,
                    pressure.saturationPenalty(),
                    meanSpecialization,
                    nicheShare,
                    nicheRollup.activeArtifacts(),
                    nowMs,
                    observedSubniches(nicheTag));

            maybeBifurcation.ifPresent(bifurcation -> {
                emitBifurcationEvent(bifurcation);
                registerChildNicheMetadata(bifurcation);
                seedLineageAffinityForBifurcation(nicheTag, bifurcation);
                // Record birth window for grace-period tracking
                bifurcationRegistry.setChildBirthWindow(bifurcation.childNicheA(), evaluationWindowCount);
                bifurcationRegistry.setChildBirthWindow(bifurcation.childNicheB(), evaluationWindowCount);
            });
            if (maybeBifurcation.isPresent()) {
                bifurcatedThisCycle = true;
            }
        }

        // Preserve the existing occupancy bookkeeping before and after membership evaluation.
        Map<String, Long> dynamicPopulation = new LinkedHashMap<>();
        dynamicNicheByArtifact.forEach((seed, childNiche) -> dynamicPopulation.merge(childNiche, 1L, Long::sum));
        refreshOccupancyState(dynamicPopulation);
        // Measure exactly once using only the completed interval, including newly born children.
        for (Long seed : new TreeSet<>(activeArtifacts)) {
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(seed);
            if (profile != null) {
                refreshDynamicNicheAssignment(seed, profile);
            }
        }
        intervalEvidenceByArtifact.clear();
        dynamicPopulation.clear();
        dynamicNicheByArtifact.forEach((seed, childNiche) -> dynamicPopulation.merge(childNiche, 1L, Long::sum));
        refreshOccupancyState(dynamicPopulation);
        // Pass current window so grace-period children are not prematurely collapsed
        bifurcationRegistry.collapseUnderpopulatedChildren(dynamicPopulation, lineageSupportByChild(), evaluationWindowCount);
        dynamicNicheByArtifact.entrySet().removeIf(entry -> !bifurcationRegistry.isDynamicNiche(entry.getValue()));
        parentByChildNiche.keySet().removeIf(child -> !bifurcationRegistry.isDynamicNiche(child));
        EcosystemTelemetryEmitter emitter = telemetryEmitter;
        if (emitter != null) {
            emitter.setDynamicNiches(bifurcationRegistry.dynamicNiches());
        }

        // Decay all lineage affinity scores once per evaluation window
        decayLineageAffinity();

        // Emit a compact lineage-affinity digest for each active child niche
        emitLineageAffinityTelemetry();
    }


    private Map<String, Double> lineageSupportByChild() {
        Map<String, Double> support = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : lineageAffinitySnapshot().entrySet()) {
            Object topAffinity = entry.getValue().get("topAffinity");
            if (topAffinity instanceof Number number) {
                support.put(entry.getKey(), number.doubleValue());
            }
        }
        return support;
    }

    private void refreshOccupancyState(Map<String, Long> dynamicPopulation) {
        Map<String, Double> lineageSupport = lineageSupportByChild();
        for (String child : new TreeSet<>(bifurcationRegistry.dynamicNiches())) {
            long population = dynamicPopulation.getOrDefault(child, 0L);
            bifurcationRegistry.recordChildOccupancy(child, population, lineageSupport.getOrDefault(child, 0.0D), evaluationWindowCount);
        }
    }

    /**
     * Computes the mean specialization score of all active artifacts whose
     * dominant niche is {@code nicheTag}.  Returns 0.0 if no artifacts are found.
     */
    private double meanSpecializationFor(MechanicNicheTag nicheTag) {
        double total = 0.0D;
        int count = 0;
        for (Long seed : activeArtifacts) {
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(seed);
            if (profile != null && profile.dominantNiche() == nicheTag) {
                total += profile.specialization().specializationScore();
                count++;
            }
        }
        return count == 0 ? 0.0D : total / count;
    }

    // ---------- dynamic-niche assignment ----------

    /**
     * If the artifact's parent niche has bifurcated, assign (or re-assign)
     * the artifact using measured advantage in the completed interval.
     */
    private void refreshDynamicNicheAssignment(long artifactSeed, ArtifactNicheProfile profile) {
        String child = measuredChildFor(artifactSeed, profile.dominantNiche());
        if (child == null) {
            dynamicNicheByArtifact.remove(artifactSeed);
        } else {
            dynamicNicheByArtifact.put(artifactSeed, child);
        }
    }

    /** Distinct subniches actually observed on active items within this parent, not just dominant labels. */
    private Set<String> observedSubniches(MechanicNicheTag parent) {
        Set<String> observed = new TreeSet<>();
        for (Long seed : activeArtifacts) {
            for (String key : signalsByArtifact.getOrDefault(seed, Map.of()).keySet()) {
                String subniche = classifier.subnicheForSignal(key, parent);
                if (subniche != null) {
                    observed.add(subniche);
                }
            }
        }
        return observed;
    }

    /**
     * Strict utility/budget advantage over the item's remaining parent work in the completed interval.
     * The latest split's frozen mapping survives sibling retirement; a retired child is ineligible.
     */
    private String measuredChildFor(long artifactSeed, MechanicNicheTag parent) {
        Map<String, IntervalEvidence> signals = intervalEvidenceByArtifact.getOrDefault(artifactSeed, Map.of());
        String best = null;
        double bestAdvantage = 0.0D;
        Set<String> candidates = new TreeSet<>();
        for (String key : signals.keySet()) {
            String subniche = classifier.subnicheForSignal(key, parent);
            String child = bifurcationRegistry.assignChildNiche(parent.name(), subniche);
            if (child != null && bifurcationRegistry.isDynamicNiche(child)) {
                candidates.add(child);
            }
        }
        for (String child : candidates) {
            double childUtility = 0.0D;
            double childBudget = 0.0D;
            double remainingUtility = 0.0D;
            double remainingBudget = 0.0D;
            for (Map.Entry<String, IntervalEvidence> entry : signals.entrySet()) {
                String subniche = classifier.subnicheForSignal(entry.getKey(), parent);
                if (subniche == null) {
                    continue;
                }
                IntervalEvidence evidence = entry.getValue();
                if (child.equals(bifurcationRegistry.assignChildNiche(parent.name(), subniche))) {
                    childUtility += evidence.utility();
                    childBudget += evidence.budget();
                } else {
                    remainingUtility += evidence.utility();
                    remainingBudget += evidence.budget();
                }
            }
            if (childBudget <= 0.0D || remainingBudget <= 0.0D) {
                continue;
            }
            double advantage = childUtility / childBudget - remainingUtility / remainingBudget;
            if (advantage > bestAdvantage) {
                bestAdvantage = advantage;
                best = child;
            }
        }
        return best;
    }

    private void registerChildNicheMetadata(NicheBifurcation bifurcation) {
        parentByChildNiche.put(bifurcation.childNicheA(), bifurcation.parentNiche());
        parentByChildNiche.put(bifurcation.childNicheB(), bifurcation.parentNiche());
    }

    private void seedLineageAffinityForBifurcation(MechanicNicheTag parent, NicheBifurcation bifurcation) {
        String parentName = parent.name();
        Map<String, Integer> lineagePopulation = new LinkedHashMap<>();
        Map<String, Integer> lineageToChildA = new LinkedHashMap<>();
        Map<String, Integer> lineageToChildB = new LinkedHashMap<>();
        for (Long seed : activeArtifacts) {
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(seed);
            if (profile == null || profile.dominantNiche() != parent) {
                continue;
            }
            String lineageId = lineageByArtifact.get(seed);
            if (lineageId == null || lineageId.isBlank()) {
                continue;
            }
            lineagePopulation.merge(lineageId, 1, Integer::sum);
            String candidate = bifurcationRegistry.assignChildNiche(parentName, profile.specialization().dominantSubniche());
            // An item whose main work belongs to neither child counts toward neither.
            if (bifurcation.childNicheA().equals(candidate)) {
                lineageToChildA.merge(lineageId, 1, Integer::sum);
            } else if (bifurcation.childNicheB().equals(candidate)) {
                lineageToChildB.merge(lineageId, 1, Integer::sum);
            }
        }
        if (lineagePopulation.isEmpty()) {
            return;
        }
        Map<String, Double> affinity = lineageAffinityByParent.computeIfAbsent(parentName, ignored -> new ConcurrentHashMap<>());
        for (Map.Entry<String, Integer> entry : lineagePopulation.entrySet()) {
            String lineageId = entry.getKey();
            int total = entry.getValue();
            double aShare = lineageToChildA.getOrDefault(lineageId, 0) / (double) Math.max(1, total);
            double bShare = lineageToChildB.getOrDefault(lineageId, 0) / (double) Math.max(1, total);
            affinity.put(lineageId + "|" + bifurcation.childNicheA(), aShare);
            affinity.put(lineageId + "|" + bifurcation.childNicheB(), bShare);
        }
    }

    private double utilityDensityFor(long artifactSeed) {
        Map<String, MechanicUtilitySignal> signals = signalsByArtifact.get(artifactSeed);
        if (signals == null || signals.isEmpty()) {
            return 0.0D;
        }
        double total = 0.0D;
        for (MechanicUtilitySignal signal : signals.values()) {
            total += signal.utilityDensity();
        }
        return total / signals.size();
    }

    // ---------- lineage affinity: accumulation, decay, snapshot ----------

    /**
     * Updates lineage-to-child-niche affinity based on the outcomes embedded in
     * {@code signals}.  Called every time an artifact's telemetry is recorded.
     *
     * <p>Outcome quality is derived from two signal components:</p>
     * <ul>
     *   <li>Yield ratio (meaningfulOutcomes / attempts) — rewards consistent outcomes.</li>
     *   <li>Normalised utility density — rewards high utility per budget.</li>
     * </ul>
     * <p>Only artifacts currently assigned to a dynamic child niche contribute to
     * affinity accumulation, ensuring the signal is specific to child-niche performance.</p>
     */
    private void updateLineageAffinityFromSignals(long artifactSeed, Map<String, MechanicUtilitySignal> signals) {
        String childNiche = dynamicNicheByArtifact.get(artifactSeed);
        if (childNiche == null || !bifurcationRegistry.isDynamicNiche(childNiche)) {
            return;
        }
        String lineageId = lineageByArtifact.get(artifactSeed);
        if (lineageId == null || lineageId.isBlank()) {
            return;
        }
        String parentNiche = parentByChildNiche.get(childNiche);
        if (parentNiche == null) {
            return;
        }

        // Compute outcome quality [0, 1] from the aggregate signal
        long totalMeaningful = 0L;
        long totalAttempts = 0L;
        double totalDensity = 0.0D;
        for (MechanicUtilitySignal s : signals.values()) {
            totalMeaningful += s.meaningfulOutcomes();
            totalAttempts   += s.attempts();
            totalDensity    += s.utilityDensity();
        }
        if (totalAttempts == 0L) {
            return;
        }
        double yield         = (double) totalMeaningful / totalAttempts;
        double avgDensity    = totalDensity / signals.size();
        // Normalise density into [0, 1] using a soft saturation curve
        double normDensity   = avgDensity / Math.max(1.0D, avgDensity + 60.0D);
        double quality       = clamp(yield * 0.60D + normDensity * 0.40D, 0.0D, 1.0D);

        // Only accumulate for genuinely positive outcome signals
        if (quality < 0.02D) {
            return;
        }

        Map<String, Double> affinity = lineageAffinityByParent
                .computeIfAbsent(parentNiche, ignored -> new ConcurrentHashMap<>());
        String key = lineageId + "|" + childNiche;
        double current = affinity.getOrDefault(key, 0.0D);
        double boost    = LINEAGE_AFFINITY_OUTCOME_BOOST * quality;
        affinity.put(key, clamp(current + boost, 0.0D, LINEAGE_AFFINITY_MAX));
    }

    /**
     * Applies per-window exponential decay to all lineage affinity scores.
     * Also prunes entries that have fallen below {@link #LINEAGE_AFFINITY_PRUNE_THRESHOLD}
     * to prevent indefinite map growth.
     */
    private void decayLineageAffinity() {
        for (Map<String, Double> affinityMap : lineageAffinityByParent.values()) {
            affinityMap.replaceAll((key, value) -> value * LINEAGE_AFFINITY_DECAY_RATE);
            affinityMap.entrySet().removeIf(e -> e.getValue() < LINEAGE_AFFINITY_PRUNE_THRESHOLD);
        }
    }

    /**
     * Returns a compact snapshot of lineage affinity for inspection and telemetry.
     *
     * <p>For each active child niche the snapshot contains:</p>
     * <ul>
     *   <li>{@code topLineage} — lineage ID with the highest affinity score.</li>
     *   <li>{@code topAffinity} — that score [0, 1].</li>
     *   <li>{@code affinityCount} — number of lineages with non-trivial affinity.</li>
     * </ul>
     */
    public Map<String, Map<String, Object>> lineageAffinitySnapshot() {
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        for (String childNiche : bifurcationRegistry.dynamicNiches()) {
            String parentNiche = parentByChildNiche.get(childNiche);
            if (parentNiche == null) {
                continue;
            }
            Map<String, Double> affinityMap = lineageAffinityByParent.getOrDefault(parentNiche, Map.of());

            String topLineage = null;
            double topScore   = -1.0D;
            int    count      = 0;
            for (Map.Entry<String, Double> entry : affinityMap.entrySet()) {
                if (!entry.getKey().endsWith("|" + childNiche)) {
                    continue;
                }
                count++;
                if (entry.getValue() > topScore) {
                    topScore   = entry.getValue();
                    topLineage = entry.getKey().replace("|" + childNiche, "");
                }
            }
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("topLineage",    topLineage != null ? topLineage : "none");
            info.put("topAffinity",   topScore < 0.0D ? 0.0D : topScore);
            info.put("affinityCount", count);
            out.put(childNiche, info);
        }
        return out;
    }

    /**
     * Returns the effective telemetry niche name for an artifact.
     * If the artifact has been assigned to a dynamic child niche, that name is
     * returned; otherwise the canonical enum name is used.
     */
    public String effectiveNicheName(long artifactSeed) {
        String dynamic = dynamicNicheByArtifact.get(artifactSeed);
        if (dynamic != null) {
            return dynamic;
        }
        return nicheProfile(artifactSeed).dominantNiche().name();
    }

    public double nicheAdoptionFitnessMultiplier(long artifactSeed) {
        String childNiche = dynamicNicheByArtifact.get(artifactSeed);
        if (childNiche != null && bifurcationRegistry.isDynamicNiche(childNiche)) {
            NicheVariantProfile variant = bifurcationRegistry.variantFor(childNiche);
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(artifactSeed);
            double variantBoost = (variant != null && profile != null)
                    ? variant.adoptionBoostFor(profile.specialization().dominantSubniche()) : 1.0D;
            return clamp(variantBoost, 1.00D, 1.35D);
        }
        return 1.0D;
    }

    /**
     * Returns the {@link NicheVariantProfile} for the effective child niche of the
     * given artifact, or {@code null} if the artifact is not currently assigned to
     * a dynamic child niche.
     */
    public NicheVariantProfile variantFor(long artifactSeed) {
        String effective = effectiveNicheName(artifactSeed);
        if (!bifurcationRegistry.isDynamicNiche(effective)) {
            return null;
        }
        return bifurcationRegistry.variantFor(effective);
    }

    public double nicheCompetitionFactor(long artifactSeed) {
        ArtifactNicheProfile profile = nicheProfilesByArtifact.get(artifactSeed);
        if (profile == null) {
            return 1.0D;
        }
        Map<MechanicNicheTag, NicheUtilityRollup> allRollups = rollups();
        NicheUtilityRollup nicheRollup = allRollups.get(profile.dominantNiche());
        if (nicheRollup == null) {
            return 1.0D;
        }
        double totalPopulation = Math.max(1.0D, allRollups.values().stream().mapToDouble(NicheUtilityRollup::occupancy).sum());
        double nicheShare = nicheRollup.occupancy() / totalPopulation;
        RolePressureMetrics pressure = saturationModel.pressureFor(profile.dominantNiche(), nicheRollup, allRollups);
        double saturationPressure = clamp(pressure.saturationPenalty(), 0.0D, 1.0D);
        double artifactDensity = clamp(nicheRollup.attempts() / Math.max(1.0D, nicheRollup.activeArtifacts() * 12.0D), 0.0D, 1.0D);
        double competitionFactor = 1.0D
                + (nicheShare * COMPETITION_SHARE_WEIGHT)
                + (saturationPressure * COMPETITION_SATURATION_WEIGHT)
                + (artifactDensity * COMPETITION_DENSITY_WEIGHT);
        return clamp(competitionFactor, 1.0D, 5.0D);
    }

    // ---------- existing API (unchanged) ----------

    public ArtifactNicheProfile nicheProfile(long artifactSeed) {
        return nicheProfilesByArtifact.getOrDefault(artifactSeed,
                new ArtifactNicheProfile(MechanicNicheTag.GENERALIST, Set.of(MechanicNicheTag.GENERALIST), Map.of(MechanicNicheTag.GENERALIST, 1.0D),
                        new NicheSpecializationProfile(MechanicNicheTag.GENERALIST, "unspecialized", 0.0D, 0.0D)));
    }

    /** Occupancy on {@code parent} carried by artifacts currently assigned to one of its child niches. */
    private double absorbedOccupancy(MechanicNicheTag parent) {
        double absorbed = 0.0D;
        for (Long seed : activeArtifacts) {
            String child = dynamicNicheByArtifact.get(seed);
            if (child == null || !parent.name().equals(parentByChildNiche.get(child))) {
                continue;
            }
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(seed);
            if (profile == null || !profile.niches().contains(parent)) {
                continue;
            }
            double totalMass = 0.0D;
            for (MechanicNicheTag niche : profile.niches()) {
                totalMass += Math.max(0.0D, profile.nicheScores().getOrDefault(niche, 0.0D));
            }
            absorbed += totalMass > 0.0D
                    ? Math.max(0.0D, profile.nicheScores().getOrDefault(parent, 0.0D)) / totalMass
                    : 1.0D / profile.niches().size();
        }
        return absorbed;
    }

    /** Read-only. Choosing one item's abilities asks several times per template, so the count is kept until it changes. */
    public Map<MechanicNicheTag, NicheUtilityRollup> rollups() {
        long version = populationVersion;
        CountedPopulation counted = countedPopulation;
        if (counted == null || counted.version() != version) {
            counted = new CountedPopulation(version, java.util.Collections.unmodifiableMap(countPopulation()));
            countedPopulation = counted;
        }
        return counted.rollups();
    }

    private Map<MechanicNicheTag, NicheUtilityRollup> countPopulation() {
        Map<MechanicNicheTag, MutableRollup> mutable = new EnumMap<>(MechanicNicheTag.class);
        for (Long seed : activeArtifacts) {
            ArtifactNicheProfile profile = nicheProfilesByArtifact.get(seed);
            Map<String, MechanicUtilitySignal> signalMap = signalsByArtifact.get(seed);
            if (profile == null || signalMap == null || signalMap.isEmpty()) {
                continue;
            }
            // Members count per niche; occupancy splits one artifact across its niches by utility mass.
            double totalMass = 0.0D;
            for (MechanicNicheTag niche : profile.niches()) {
                totalMass += Math.max(0.0D, profile.nicheScores().getOrDefault(niche, 0.0D));
            }
            for (MechanicNicheTag niche : profile.niches()) {
                MutableRollup rollup = mutable.computeIfAbsent(niche, ignored -> new MutableRollup());
                rollup.activeArtifacts++;
                rollup.occupancy += totalMass > 0.0D
                        ? Math.max(0.0D, profile.nicheScores().getOrDefault(niche, 0.0D)) / totalMass
                        : 1.0D / profile.niches().size();
            }
            // Each signal's outcomes count only toward the niches that signal belongs to.
            for (Map.Entry<String, MechanicUtilitySignal> entry : signalMap.entrySet()) {
                Set<MechanicNicheTag> tags = classifier.nichesForSignal(entry.getKey());
                if (tags.isEmpty() && profile.niches().contains(MechanicNicheTag.GENERALIST)) {
                    tags = Set.of(MechanicNicheTag.GENERALIST);
                }
                MechanicUtilitySignal signal = entry.getValue();
                for (MechanicNicheTag niche : tags) {
                    MutableRollup rollup = mutable.computeIfAbsent(niche, ignored -> new MutableRollup());
                    rollup.attempts += signal.attempts();
                    rollup.meaningful += signal.meaningfulOutcomes();
                    rollup.validated += signal.validatedUtility();
                    rollup.budget += signal.budgetConsumed();
                }
            }
        }
        Map<MechanicNicheTag, NicheUtilityRollup> out = new EnumMap<>(MechanicNicheTag.class);
        mutable.forEach((niche, r) -> out.put(niche, new NicheUtilityRollup(niche, r.activeArtifacts, r.attempts, r.meaningful, r.validated, r.budget, r.occupancy)));
        return out;
    }

    public RolePressureMetrics pressureFor(long artifactSeed) {
        Map<MechanicNicheTag, NicheUtilityRollup> all = rollups();
        if (all.isEmpty()) {
            return new RolePressureMetrics(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D, 1.0D);
        }
        ArtifactNicheProfile profile = nicheProfile(artifactSeed);
        NicheUtilityRollup nicheRollup = all.getOrDefault(profile.dominantNiche(), new NicheUtilityRollup(profile.dominantNiche(), 1, 0L, 0L, 0.0D, 1.0D));
        return saturationModel.pressureFor(profile.dominantNiche(), nicheRollup, all);
    }

    public Map<String, Object> analyticsSnapshot() {
        Map<MechanicNicheTag, NicheUtilityRollup> rollups = rollups();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("nichePopulation", rollups.entrySet().stream().collect(java.util.stream.Collectors.toMap(e -> e.getKey().name(), e -> e.getValue().activeArtifacts(), (a, b) -> a, LinkedHashMap::new)));
        out.put("nicheMeaningfulOutcomeYield", rollups.entrySet().stream().collect(java.util.stream.Collectors.toMap(e -> e.getKey().name(), e -> e.getValue().outcomeYield(), (a, b) -> a, LinkedHashMap::new)));
        out.put("nicheUtilityDensity", rollups.entrySet().stream().collect(java.util.stream.Collectors.toMap(e -> e.getKey().name(), e -> e.getValue().utilityDensity(), (a, b) -> a, LinkedHashMap::new)));
        out.put("saturationPressure", rollups.entrySet().stream().collect(java.util.stream.Collectors.toMap(e -> e.getKey().name(), e -> saturationModel.pressureFor(e.getKey(), e.getValue(), rollups).saturationPenalty(), (a, b) -> a, LinkedHashMap::new)));
        out.put("scarcityBonus", rollups.entrySet().stream().collect(java.util.stream.Collectors.toMap(e -> e.getKey().name(), e -> saturationModel.pressureFor(e.getKey(), e.getValue(), rollups).scarcityBonus(), (a, b) -> a, LinkedHashMap::new)));
        AdaptiveSupportBudget budget = carryingCapacityModel.calculate(rollups);
        out.put("specializationTrends", nicheProfilesByArtifact.values().stream().collect(java.util.stream.Collectors.groupingBy(v -> v.specialization().dominantSubniche(), LinkedHashMap::new, java.util.stream.Collectors.counting())));
        out.put("carryingCapacity", budget.carryingCapacity());
        out.put("capacityUtilization", budget.capacityUtilization());
        out.put("saturationIndex", budget.saturationIndex());
        out.put("turnoverPressure", budget.turnoverPressure());
        // Dynamic-niche summary
        out.put("dynamicNiches", List.copyOf(bifurcationRegistry.dynamicNiches()));
        out.put("bifurcationCount", bifurcationRegistry.bifurcationCount());
        Map<String, Long> dynamicPop = new LinkedHashMap<>();
        dynamicNicheByArtifact.forEach((seed, childNiche) -> dynamicPop.merge(childNiche, 1L, Long::sum));
        out.put("dynamicNichePopulation", dynamicPop);
        out.put("lineageAffinity", Map.copyOf(lineageAffinityByParent));
        return out;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * The niches, their windows and lineage affinities, for the next server start. The population itself is not stored:
     * each item rejoins with its own saved history when someone equips it, and niche membership is measured anew in every
     * interval anyway. The interval the server stopped in is not stored either; the first use after the start opens a new one.
     */
    public synchronized String encodeState() {
        var yaml = new YamlConfiguration();
        yaml.set("version", STATE_VERSION);
        yaml.set("evaluation-windows", evaluationWindowCount);
        bifurcationRegistry.state().forEach(yaml::set);
        List<Map<String, Object>> affinities = new ArrayList<>();
        new TreeMap<>(lineageAffinityByParent).forEach((parent, scores) -> new TreeMap<>(scores).forEach((pair, score) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("parent", parent);
            row.put("lineage-and-child", pair);
            row.put("score", score);
            affinities.add(row);
        }));
        yaml.set("lineage-affinities", affinities);
        return yaml.saveToString();
    }

    /** Continues from {@link #encodeState()}; null means nothing was ever saved. Damaged state throws instead of resetting. */
    public synchronized void restoreState(String encoded) {
        if (encoded == null) {
            return;
        }
        try {
            var yaml = new YamlConfiguration();
            yaml.loadFromString(encoded);
            Map<String, Object> state = yaml.getValues(false);
            if (SavedState.count(state, "version") != STATE_VERSION) {
                throw new IllegalArgumentException("Unknown niche state version");
            }
            bifurcationRegistry.restore(state);
            evaluationWindowCount = SavedState.count(state, "evaluation-windows");
            lastBifurcationEvalMs = INTERVAL_NOT_STARTED;
            for (Map<?, ?> parent : SavedState.rows(state, "parents")) {
                for (Map<?, ?> child : SavedState.rows(parent, "children")) {
                    parentByChildNiche.put(SavedState.text(child, "name"), SavedState.text(parent, "name"));
                }
            }
            for (Map<?, ?> row : SavedState.rows(state, "lineage-affinities")) {
                lineageAffinityByParent.computeIfAbsent(SavedState.text(row, "parent"), ignored -> new ConcurrentHashMap<>())
                        .put(SavedState.text(row, "lineage-and-child"), SavedState.number(row, "score"));
            }
        } catch (InvalidConfigurationException | RuntimeException exception) {
            throw new IllegalStateException("Unreadable niche ecology state; refusing a silent reset", exception);
        }
    }

    /** Exposes the bifurcation registry for inspection (e.g., in tests). */
    public NicheBifurcationRegistry bifurcationRegistry() {
        return bifurcationRegistry;
    }

    /**
     * Emits a compact NICHE_CLASSIFICATION_CHANGE event per active child niche that
     * summarises which lineage currently has the highest affinity and how many lineages
     * are active in that child.  This provides per-window lineage-divergence visibility
     * without requiring an additional event type.
     */
    private void emitLineageAffinityTelemetry() {
        EcosystemTelemetryEmitter emitter = telemetryEmitter;
        if (emitter == null) {
            return;
        }
        for (String childNiche : bifurcationRegistry.dynamicNiches()) {
            String parentNiche = parentByChildNiche.get(childNiche);
            if (parentNiche == null) {
                continue;
            }
            Map<String, Double> affinityMap = lineageAffinityByParent.getOrDefault(parentNiche, Map.of());

            String topLineage = null;
            double topScore   = -1.0D;
            int    count      = 0;
            for (Map.Entry<String, Double> entry : affinityMap.entrySet()) {
                if (!entry.getKey().endsWith("|" + childNiche)) {
                    continue;
                }
                count++;
                if (entry.getValue() > topScore) {
                    topScore   = entry.getValue();
                    topLineage = entry.getKey().replace("|" + childNiche, "");
                }
            }
            if (topLineage == null) {
                continue;
            }
            Map<String, String> attrs = new LinkedHashMap<>();
            attrs.put("event_type",               "lineage_affinity_digest");
            attrs.put("parent_niche",             parentNiche);
            attrs.put("child_niche",              childNiche);
            attrs.put("niche",                    childNiche);
            attrs.put("top_lineage",              topLineage);
            attrs.put("top_affinity",             String.valueOf(topScore));
            attrs.put("affinity_count",           String.valueOf(count));
            attrs.put("specialization_pressure",  String.valueOf(topScore));
            attrs.put("specialization_trajectory", "0.0");
            attrs.put("context_tags",             "lineage-divergence niche-identity");
            emitter.emit(EcosystemTelemetryEventType.NICHE_CLASSIFICATION_CHANGE,
                    0L, topLineage, childNiche, attrs);
        }
    }

    // ---------- internal helpers ----------

    private void emitBifurcationEvent(NicheBifurcation bifurcation) {
        EcosystemTelemetryEmitter emitter = telemetryEmitter;
        if (emitter == null) {
            return;
        }
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("event_type", "niche_bifurcation");
        attrs.put("parent_niche", bifurcation.parentNiche());
        attrs.put("child_niche_a", bifurcation.childNicheA());
        attrs.put("child_niche_b", bifurcation.childNicheB());
        attrs.put("saturation_pressure_at_creation", String.valueOf(bifurcation.saturationPressureAtCreation()));
        attrs.put("specialization_pressure_at_creation", String.valueOf(bifurcation.specializationPressureAtCreation()));
        attrs.put("timestamp_ms", String.valueOf(bifurcation.timestampMs()));
        attrs.put("context_tags", "niche-bifurcation lifecycle");

        // Emit with parent niche as the niche field to register in existing analytics
        emitter.emit(EcosystemTelemetryEventType.NICHE_BIFURCATION,
                0L,
                "",
                bifurcation.parentNiche(),
                attrs);

        // Emit a lightweight registration event for each child so they appear
        // in the buffer's nicheArtifactCounts from the moment of creation.
        // Also include the variant identity profile so it is inspectable in telemetry.
        NicheVariantProfile variantA = bifurcationRegistry.variantFor(bifurcation.childNicheA());
        NicheVariantProfile variantB = bifurcationRegistry.variantFor(bifurcation.childNicheB());

        Map<String, String> childAttrsA = new LinkedHashMap<>();
        childAttrsA.put("event_type", "niche_bifurcation_child");
        childAttrsA.put("parent_niche", bifurcation.parentNiche());
        childAttrsA.put("variant_type", "ALPHA");
        if (variantA != null) {
            childAttrsA.put("variant_mutation_bias", String.valueOf(variantA.mutationBias()));
            childAttrsA.put("variant_retention_bias", String.valueOf(variantA.retentionBias()));
            childAttrsA.put("variant_reinforcement_bias", String.valueOf(variantA.reinforcementBias()));
            childAttrsA.put("variant_subniche_affinity", variantA.subNicheAffinityParity() == 0 ? "EVEN_HASH" : "ODD_HASH");
        }
        childAttrsA.put("context_tags", "niche-bifurcation lifecycle niche-identity");
        emitter.emit(EcosystemTelemetryEventType.NICHE_BIFURCATION,
                0L,
                "",
                bifurcation.childNicheA(),
                childAttrsA);

        Map<String, String> childAttrsB = new LinkedHashMap<>();
        childAttrsB.put("event_type", "niche_bifurcation_child");
        childAttrsB.put("parent_niche", bifurcation.parentNiche());
        childAttrsB.put("variant_type", "BETA");
        if (variantB != null) {
            childAttrsB.put("variant_mutation_bias", String.valueOf(variantB.mutationBias()));
            childAttrsB.put("variant_retention_bias", String.valueOf(variantB.retentionBias()));
            childAttrsB.put("variant_reinforcement_bias", String.valueOf(variantB.reinforcementBias()));
            childAttrsB.put("variant_subniche_affinity", variantB.subNicheAffinityParity() == 0 ? "EVEN_HASH" : "ODD_HASH");
        }
        childAttrsB.put("context_tags", "niche-bifurcation lifecycle niche-identity");
        emitter.emit(EcosystemTelemetryEventType.NICHE_BIFURCATION,
                0L,
                "",
                bifurcation.childNicheB(),
                childAttrsB);
    }

    private static class MutableRollup {
        private int activeArtifacts;
        private double occupancy;
        private long attempts;
        private long meaningful;
        private double validated;
        private double budget;
    }
}
