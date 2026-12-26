package obtuseloot.lineage;

import obtuseloot.artifacts.Artifact;
import obtuseloot.species.ArtifactPopulationSignature;
import obtuseloot.species.ArtifactSpecies;
import obtuseloot.species.LineageSpeciationEngine;
import obtuseloot.species.SpeciesRegistry;
import obtuseloot.species.SpeciesRegistrySnapshot;
import obtuseloot.species.SpeciesSignatureResolver;

import obtuseloot.telemetry.EcosystemTelemetryEmitter;
import obtuseloot.telemetry.EcosystemTelemetryEventType;
import obtuseloot.text.ArtifactTextChannel;
import obtuseloot.text.ArtifactTextResolver;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import obtuseloot.evolution.UtilityHistoryRollup;

public class LineageRegistry {
    private final Map<String, ArtifactLineage> lineages = new LinkedHashMap<>();
    /** The latest signature seen per species, the baseline its next member is compared with. */
    private final Map<String, ArtifactPopulationSignature> speciesSignatures = new LinkedHashMap<>();
    private final ArtifactTextResolver textResolver = new ArtifactTextResolver();
    private final SpeciesRegistry speciesRegistry = new SpeciesRegistry();
    private final LineageSpeciationEngine speciationEngine = new LineageSpeciationEngine();
    private final SpeciesSignatureResolver signatureResolver = new SpeciesSignatureResolver();
    private final InheritanceBranchingHeuristics branchingHeuristics = new InheritanceBranchingHeuristics();
    private final Map<Long, String> telemetryNicheContextByArtifact = new ConcurrentHashMap<>();
    private LineageStateStore stateStore;
    private Logger logger;
    /** The record last read or written per lineage in memory; a lineage that still encodes to it has not changed. */
    private final Map<String, String> savedStates = new HashMap<>();
    private final Set<String> unreadable = new HashSet<>();
    private volatile int driftWindowDurationTicks = 5;
    private volatile EcosystemTelemetryEmitter telemetryEmitter;

    public void setTelemetryEmitter(EcosystemTelemetryEmitter telemetryEmitter) {
        this.telemetryEmitter = telemetryEmitter;
    }

    /** Lineages are loaded from {@code store} when first needed and written back by {@link #saveChanged}. */
    public void setStateStore(LineageStateStore store, Logger logger) {
        this.stateStore = store;
        this.logger = logger;
    }

    private ArtifactLineage lineage(String lineageId) {
        ArtifactLineage known = lineages.get(lineageId);
        if (known != null) {
            return known;
        }
        ArtifactLineage lineage = load(lineageId);
        lineages.put(lineageId, lineage);
        return lineage;
    }

    private ArtifactLineage load(String lineageId) {
        if (stateStore == null) {
            return new ArtifactLineage(lineageId);
        }
        try {
            String saved = stateStore.loadLineageState(lineageId);
            if (saved == null) {
                return new ArtifactLineage(lineageId);
            }
            ArtifactLineage lineage = ArtifactLineage.decode(lineageId, saved);
            savedStates.put(lineageId, saved);
            return lineage;
        } catch (RuntimeException exception) {
            // Its items keep working, but nothing is written over the record that could not be read.
            unreadable.add(lineageId);
            logger.log(Level.SEVERE, "Cannot read what lineage " + lineageId
                    + " has learned; it starts over in memory and its stored record is left untouched", exception);
            return new ArtifactLineage(lineageId);
        }
    }

    /**
     * Saves lineages that changed, then drops the ones without an item in play. They are loaded again when needed.
     * The changed ones go to a database as one transaction; if that cannot be kept, or the store is files, they are
     * written one by one, and one that cannot be written is kept for the next attempt. A changed lineage is never
     * dropped before the store has it: either stored, or held by the store's writer, which answers a later load with
     * what it holds.
     */
    public void saveChanged(Set<String> inPlay) {
        if (stateStore == null) {
            return;
        }
        var changed = new java.util.LinkedHashMap<String, String>();
        for (var entry : lineages.entrySet()) {
            if (unreadable.contains(entry.getKey())) continue;
            String state = entry.getValue().encode();
            if (!state.equals(savedStates.get(entry.getKey()))) changed.put(entry.getKey(), state);
        }
        var unsaved = new java.util.HashSet<String>();
        boolean together = false;
        if (changed.size() > 1) {
            try {
                together = stateStore.inOneTransaction(() -> changed.forEach(stateStore::saveLineageState));
            } catch (RuntimeException exception) {
                logger.log(Level.WARNING, "Could not save " + changed.size() + " lineages together; saving them one by one", exception);
            }
        }
        if (!together) {
            for (var entry : changed.entrySet()) {
                try {
                    stateStore.saveLineageState(entry.getKey(), entry.getValue());
                } catch (RuntimeException exception) {
                    logger.log(Level.SEVERE, "Failed saving lineage " + entry.getKey() + "; retaining it for the next save", exception);
                    unsaved.add(entry.getKey());
                }
            }
        }
        changed.forEach((lineageId, state) -> { if (!unsaved.contains(lineageId)) savedStates.put(lineageId, state); });
        for (var entries = lineages.entrySet().iterator(); entries.hasNext(); ) {
            String lineageId = entries.next().getKey();
            if (unsaved.contains(lineageId) || inPlay.contains(lineageId)) continue;
            entries.remove();
            savedStates.remove(lineageId);
            unreadable.remove(lineageId);
        }
    }

    /** The lineages in memory now, for a periodic save that goes through them with {@link #saveOne}. */
    public java.util.List<String> loadedLineageIds() {
        return java.util.List.copyOf(lineages.keySet());
    }

    /**
     * What {@link #saveChanged} does, for one lineage: saves it if it changed, then drops it if no item of it is in
     * play. Encoding a lineage is the only way to tell whether it changed, so a periodic save does this for one
     * lineage at a time and not for all of them in one tick. {@code inPlay} must be current: a lineage is dropped on
     * its word.
     */
    public void saveOne(String lineageId, Set<String> inPlay) {
        ArtifactLineage lineage = lineages.get(lineageId);
        if (stateStore == null || lineage == null) {
            return;
        }
        if (!unreadable.contains(lineageId)) {
            String state = lineage.encode();
            if (!state.equals(savedStates.get(lineageId))) {
                try {
                    stateStore.saveLineageState(lineageId, state);
                } catch (RuntimeException exception) {
                    logger.log(Level.SEVERE, "Failed saving lineage " + lineageId + "; retaining it for the next save", exception);
                    return;
                }
                savedStates.put(lineageId, state);
            }
        }
        if (inPlay.contains(lineageId)) {
            return;
        }
        lineages.remove(lineageId);
        savedStates.remove(lineageId);
        unreadable.remove(lineageId);
    }

    /** Forgets species that only unused loot ever belonged to; see {@link SpeciesRegistry#dropIdleRoots}. */
    public void dropIdleSpecies(Set<String> inPlay) {
        speciesSignatures.keySet().removeAll(speciesRegistry.dropIdleRoots(inPlay));
    }

    public void setDriftWindowDurationTicks(int driftWindowDurationTicks) {
        this.driftWindowDurationTicks = Math.max(1, driftWindowDurationTicks);
    }

    public void updateTelemetryNicheContext(long artifactSeed, String nicheId) {
        if (artifactSeed == 0L) {
            return;
        }
        if (nicheId == null || nicheId.isBlank()) {
            telemetryNicheContextByArtifact.remove(artifactSeed);
            return;
        }
        telemetryNicheContextByArtifact.put(artifactSeed, nicheId);
    }

    public ArtifactLineage assignLineage(Artifact artifact) {
        Random random = new Random(artifact.getArtifactSeed() ^ artifact.getOwnerId().getMostSignificantBits());
        String lineageId = artifact.getLatentLineage();
        if (lineageId == null || lineageId.isBlank() || "unassigned".equalsIgnoreCase(lineageId)) {
            lineageId = random.nextDouble() < 0.65D
                    ? "lineage-" + UUID.nameUUIDFromBytes((artifact.getOwnerId().toString() + artifact.getArtifactSeed()).getBytes())
                    : "wild-" + Long.toUnsignedString(artifact.getArtifactSeed());
            artifact.setLatentLineage(lineageId);
            artifact.addLoreHistory(textResolver.compose(artifact, ArtifactTextChannel.LINEAGE, lineageId));
        }
        ArtifactLineage lineage = lineage(lineageId);
        if (!lineage.hasAncestor(artifact.getArtifactSeed())) {
            lineage.addAncestor(new ArtifactAncestor(artifact.getArtifactSeed(), lineage.generationIndex() + 1));
            lineage.observeGenome(artifact.getGenome());
            emit(EcosystemTelemetryEventType.LINEAGE_UPDATE, artifact, lineageId, Map.of("event", "ancestor-added", "context_tags", "lineage-update"));
        }
        return lineage;
    }

    public void recordDescendantBias(Artifact artifact,
                                     EvolutionaryBiasGenome observedBias,
                                     double ecologicalPressure,
                                     double mutationInfluence) {
        ArtifactLineage lineage = assignLineage(artifact);
        int beforeBranches = lineage.branches().size();
        double driftWindow = new LineageInfluenceResolver().resolveDriftWindow(lineage, driftWindowDurationTicks);
        double utilityDensity = UtilityHistoryRollup.parse(artifact.getLastUtilityHistory()).utilityDensity();
        lineage.registerDescendantBias(
                artifact.getArtifactSeed(),
                observedBias,
                ecologicalPressure,
                mutationInfluence,
                driftWindow,
                utilityDensity,
                branchingHeuristics);
        emit(EcosystemTelemetryEventType.MUTATION_EVENT, artifact, lineage.lineageId(), Map.of(
                "driftWindow", String.valueOf(driftWindow),
                "drift_window_remaining", String.valueOf(driftWindow),
                "utilityDensity", String.valueOf(utilityDensity),
                "utility_density", String.valueOf(utilityDensity),
                "ecologicalPressure", String.valueOf(ecologicalPressure),
                "ecology_pressure", String.valueOf(ecologicalPressure),
                "mutationInfluence", String.valueOf(mutationInfluence),
                "mutation_influence", String.valueOf(mutationInfluence)
        ));
        if (lineage.branches().size() > beforeBranches) {
            String branchId = lineage.dominantBranchId();
            artifact.addLoreHistory(textResolver.compose(artifact, ArtifactTextChannel.LINEAGE, lineage.lineageId() + " [" + branchId + "]"));
            emit(EcosystemTelemetryEventType.BRANCH_FORMATION, artifact, lineage.lineageId(), Map.of("branchId", branchId, "branch_id", branchId));
        }
        for (BranchLifecycleTransition transition : lineage.consumeRecentBranchTransitions()) {
            Map<String, String> attrs = new LinkedHashMap<>();
            attrs.put("event", transition.collapsed() ? "branch-collapsed" : "branch-lifecycle-transition");
            attrs.put("branch_id", transition.branchId());
            attrs.put("lifecycle_from", transition.from().name());
            attrs.put("lifecycle_state", transition.to().name());
            attrs.put("grace_window_remaining", String.valueOf(transition.graceWindowRemaining()));
            attrs.put("survival_score", String.valueOf(transition.survivalScore()));
            attrs.put("maintenance_cost", String.valueOf(transition.maintenanceCost()));
            attrs.put("collapse_reason", transition.reason());
            attrs.put("context_tags", transition.collapsed() ? "branch-collapse" : "branch-lifecycle");
            emit(EcosystemTelemetryEventType.LINEAGE_UPDATE, artifact, lineage.lineageId(), attrs);
        }
    }

    public ArtifactLineage lineageFor(String lineageId) {
        return lineages.get(lineageId);
    }

    public ArtifactLineage recordIdentityTransition(Artifact previous,
                                                    Artifact replacement,
                                                    String reason,
                                                    String convergencePath) {
        if (previous == null || replacement == null) {
            return null;
        }
        String lineageId = previous.getLatentLineage();
        if (lineageId == null || lineageId.isBlank()) {
            lineageId = replacement.getLatentLineage();
        }
        replacement.setLatentLineage(lineageId);
        ArtifactLineage lineage = assignLineage(replacement);
        if (!lineage.hasAncestor(previous.getArtifactSeed())) {
            lineage.addAncestor(new ArtifactAncestor(previous.getArtifactSeed(), Math.max(1, lineage.generationIndex())));
        }
        if (!lineage.hasAncestor(replacement.getArtifactSeed())) {
            lineage.addAncestor(new ArtifactAncestor(replacement.getArtifactSeed(), lineage.generationIndex() + 1));
        }
        emit(EcosystemTelemetryEventType.LINEAGE_UPDATE, replacement, lineage.lineageId(), Map.of(
                "event", "identity-transition",
                "context_tags", "identity-transition|convergence",
                "transition_reason", reason == null ? "artifact-identity-transition" : reason,
                "previous_artifact_seed", String.valueOf(previous.getArtifactSeed()),
                "replacement_artifact_seed", String.valueOf(replacement.getArtifactSeed()),
                "convergence_path", convergencePath == null ? "none" : convergencePath
        ));
        return lineage;
    }

    public ArtifactSpecies resolveSpecies(Artifact artifact) {
        ArtifactLineage lineage = assignLineage(artifact);
        return speciesRegistry.resolveSpecies(artifact, lineage);
    }

    public ArtifactSpecies evaluateSpeciation(Artifact artifact) {
        ArtifactLineage lineage = assignLineage(artifact);
        ArtifactSpecies currentSpecies = speciesRegistry.resolveSpecies(artifact, lineage);
        ArtifactPopulationSignature currentSignature = signatureResolver.fromArtifact(artifact);
        ArtifactPopulationSignature baseline = speciesSignatures.getOrDefault(currentSpecies.speciesId(), currentSignature);
        ArtifactSpecies resolved = speciationEngine.evaluate(artifact, lineage, speciesRegistry, currentSignature, baseline);
        speciesSignatures.put(resolved.speciesId(), currentSignature);
        return resolved;
    }

    /** The lineages in memory. With a state store those are the ones used lately, not every one there ever was. */
    public Map<String, ArtifactLineage> lineages() {
        return lineages;
    }

    public SpeciesRegistry speciesRegistry() {
        return speciesRegistry;
    }

    public SpeciesRegistrySnapshot speciesSnapshot() {
        return speciesRegistry.snapshot();
    }

    public void restoreSpeciesSnapshot(SpeciesRegistrySnapshot snapshot) {
        speciesRegistry.restore(snapshot);
    }

    private void emit(EcosystemTelemetryEventType type, Artifact artifact, String lineageId, Map<String, String> attrs) {
        EcosystemTelemetryEmitter emitter = telemetryEmitter;
        if (emitter != null && artifact != null) {
            Map<String, String> enriched = new LinkedHashMap<>(attrs);
            ArtifactLineage lineage = lineages.get(lineageId);
            if (lineage != null) {
                enriched.put("generation", String.valueOf(lineage.generationIndex()));
                if (type == EcosystemTelemetryEventType.LINEAGE_UPDATE
                        || type == EcosystemTelemetryEventType.MUTATION_EVENT
                        || type == EcosystemTelemetryEventType.BRANCH_FORMATION) {
                    enriched.put("branch_divergence", String.valueOf(lineage.currentBranchDivergence()));
                }
                if (type == EcosystemTelemetryEventType.LINEAGE_UPDATE
                        || type == EcosystemTelemetryEventType.MUTATION_EVENT) {
                    enriched.put("specialization_trajectory", String.valueOf(lineage.specializationTrajectoryDelta()));
                }
            }
            String niche = enriched.getOrDefault("niche", telemetryNicheContextByArtifact.getOrDefault(artifact.getArtifactSeed(), ""));
            emitter.emit(type, artifact.getArtifactSeed(), lineageId, niche, enriched);
        }
    }
}
