package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.lineage.LineageStateStore;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.species.SpeciesRegistrySnapshot;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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

    /**
     * Stores everything that was handed over and stops the store's writer thread. It waits for that thread for a
     * limited time and then stores what is left on the calling thread, so it must only be called where waiting for
     * storage is acceptable: at shutdown. Afterwards the store still works; every save is then stored before it
     * returns, and throws if it cannot be.
     */
    default void flushPendingWrites() {
    }

    /** Re-attempts writes that failed asynchronously. Synchronous stores report failures by throwing instead. */
    default void retryFailedWrites() {
    }

    /**
     * Waits until the store has stored everything handed over to it, for at most {@code millis}. Returns false when
     * that time was not enough or when records that cannot be stored are being kept. A store that writes before
     * {@code save} returns has nothing to wait for.
     */
    default boolean awaitWrites(long millis) {
        return true;
    }

    /**
     * For tests that save and then look at the file or the table itself: returns once everything handed over is
     * stored, and throws what a record failed with if one could not be stored.
     */
    default void drain() {
    }

    /**
     * True while the store's most recent attempt to store anything failed, and while its writer has been at one batch
     * for seconds without an answer. Nothing new is made while this is true, so that no item is stamped whose profile
     * may never be stored.
     */
    default boolean writesFailing() {
        return false;
    }
    /** Why {@link #writesFailing()} is true, for the log: a refusal seen once on a server could not be explained without it. */
    default String writeTrouble() {
        return "no reason known";
    }

    /**
     * Reads the player's own records into the store's memory, so that their first use does not wait for storage.
     * Runs on the calling thread, which must not be the server thread, and never throws: a record that cannot be read
     * here is read, and reported, when it is used.
     */
    default void prefetchPlayer(UUID playerId) {
    }

    /**
     * Reads item profiles, and what their lineages have learned, on a thread of the store's own. The result
     * completes when all of them were tried. A profile used before then is read by whoever uses it, as before.
     */
    default CompletableFuture<Void> prefetchItems(Collection<String> storageKeys) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Saves made inside {@code saves} are handed to the writer as one batch, which a database stores as a single
     * transaction. Unlike {@link #inOneTransaction} this is only a grouping: a save that throws is the caller's to
     * handle, and the others are stored all the same.
     */
    default void handOverTogether(Runnable saves) {
        saves.run();
    }

    /**
     * From now on storage access on {@code serverThread} is counted as time the server could not tick; null stops
     * counting. Startup and shutdown are allowed to wait and are not counted.
     */
    default void countStorageOn(Thread serverThread) {
    }

    /** What storage cost the server thread and how the writer kept up; null for a store that does not count. */
    default StorageCounters.Snapshot storageCounters() {
        return null;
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
