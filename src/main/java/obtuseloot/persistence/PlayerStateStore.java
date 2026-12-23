package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.lineage.LineageStateStore;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.species.SpeciesRegistrySnapshot;

import java.util.Map;
import java.util.UUID;

public interface PlayerStateStore extends ArtifactStore, ReputationStore, LineageStateStore {
    default void saveEcologyState(String state) {
        throw new UnsupportedOperationException("Ecology persistence is not implemented");
    }

    default String loadEcologyState() {
        throw new UnsupportedOperationException("Ecology persistence is not implemented");
    }

    /** The marks items left in the world. A store that keeps nothing starts without any. */
    default void saveMarks(String state) {
    }

    default String loadMarks() {
        return null;
    }

    default void saveNicheState(String state) {
        throw new UnsupportedOperationException("Niche persistence is not implemented");
    }

    default String loadNicheState() {
        throw new UnsupportedOperationException("Niche persistence is not implemented");
    }

    @Override
    default void saveLineageState(String lineageId, String state) {
        throw new UnsupportedOperationException("Lineage persistence is not implemented");
    }

    @Override
    default String loadLineageState(String lineageId) {
        throw new UnsupportedOperationException("Lineage persistence is not implemented");
    }

    default void saveAll(Map<UUID, Artifact> artifacts, Map<UUID, ArtifactReputation> reputations) {
        artifacts.forEach(this::saveArtifact);
        reputations.forEach(this::saveReputation);
    }

    default void flushPendingWrites() {
    }

    /** Re-attempts writes that failed asynchronously. Synchronous stores report failures by throwing instead. */
    default void retryFailedWrites() {
    }

    default void saveSpeciesSnapshot(SpeciesRegistrySnapshot snapshot) {
    }

    /**
     * Returns null only when no registry has ever been stored. A registry that exists but cannot be read throws,
     * because an empty substitute would be saved over the real one.
     */
    default SpeciesRegistrySnapshot loadSpeciesSnapshot() {
        return null;
    }
}
