package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;

import java.util.UUID;

public interface ArtifactStore {
    void saveArtifact(UUID playerId, Artifact artifact);
    Artifact loadArtifact(UUID playerId);

    default void saveArtifactProfile(Artifact artifact) {
        throw new UnsupportedOperationException("Per-item artifact persistence is not implemented");
    }

    /**
     * Saves the profile of an item that was just made. A record that already exists under its key is never replaced:
     * that is refused, here or when the record is written.
     */
    default void createArtifactProfile(Artifact artifact) {
        if (loadArtifactProfile(artifact.getArtifactStorageKey()) != null) {
            throw new IllegalStateException("Artifact identity already exists: " + artifact.getArtifactStorageKey());
        }
        saveArtifactProfile(artifact);
    }

    default Artifact loadArtifactProfile(String storageKey) {
        throw new UnsupportedOperationException("Per-item artifact persistence is not implemented");
    }
}
