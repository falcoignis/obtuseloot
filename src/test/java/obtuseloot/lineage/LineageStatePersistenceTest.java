package obtuseloot.lineage;

import obtuseloot.artifacts.Artifact;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class LineageStatePersistenceTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }

    private final Map<String, String> records = new HashMap<>();
    private int writes;
    private boolean refuseWrites;
    private final LineageStateStore store = new LineageStateStore() {
        @Override public String loadLineageState(String lineageId) { return records.get(lineageId); }
        @Override public void saveLineageState(String lineageId, String state) {
            if (refuseWrites) throw new IllegalStateException("test write failure");
            writes++;
            records.put(lineageId, state);
        }
    };

    private LineageRegistry registry() {
        var registry = new LineageRegistry();
        registry.setStateStore(store, QUIET);
        return registry;
    }

    private static Artifact item(long seed, String lineage) {
        var item = new Artifact(new UUID(3L, 4L), "diamond_sword");
        item.setArtifactSeed(seed);
        item.setLatentLineage(lineage);
        return item;
    }

    private static ArtifactLineage experienced(LineageRegistry registry, String lineageId) {
        for (int i = 0; i < 60; i++) {
            registry.recordDescendantBias(item(-5L + i % 6, lineageId), EvolutionaryBiasGenome.seeded(i % 4 * 77L),
                    1.0D + i % 5 * 0.1D, 1.1D);
        }
        return registry.lineageFor(lineageId);
    }

    @Test
    void aLineageComesBackExactlyAsItWas() {
        var registry = registry();
        var lineage = experienced(registry, "old-line");
        assertFalse(lineage.branches().isEmpty(), "the test must cover branches");
        registry.saveChanged(Set.of("old-line"));
        String saved = records.get("old-line");
        assertEquals(lineage.encode(), saved);

        var restarted = registry();
        var reloaded = restarted.assignLineage(item(-5L, "old-line"));
        assertEquals(saved, reloaded.encode(), "a known item adds nothing when its lineage is loaded");
        assertEquals(lineage.branches().keySet(), reloaded.branches().keySet());

        // The next generation learns the same with and without the restart.
        experienced(registry, "old-line");
        experienced(restarted, "old-line");
        assertEquals(lineage.encode(), reloaded.encode());
    }

    @Test
    void onlyChangedLineagesAreWrittenAndOnlyThoseInPlayStayInMemory() {
        var registry = registry();
        experienced(registry, "in-play");
        experienced(registry, "put-away");
        registry.saveChanged(Set.of("in-play"));
        assertEquals(2, writes);
        assertEquals(Set.of("in-play"), registry.lineages().keySet());

        registry.saveChanged(Set.of("in-play"));
        assertEquals(2, writes, "nothing changed");

        registry.assignLineage(item(-5L, "put-away"));
        registry.saveChanged(Set.of("in-play", "put-away"));
        assertEquals(2, writes, "loading is not a change");
        registry.assignLineage(item(900L, "put-away"));
        registry.saveChanged(Set.of("in-play", "put-away"));
        assertEquals(3, writes);
    }

    @Test
    void aFailedWriteKeepsTheLineageForTheNextAttempt() {
        var registry = registry();
        String state = experienced(registry, "line").encode();
        refuseWrites = true;
        registry.saveChanged(Set.of());
        assertEquals(Set.of("line"), registry.lineages().keySet());
        refuseWrites = false;
        registry.saveChanged(Set.of());
        assertEquals(state, records.get("line"));
        assertTrue(registry.lineages().isEmpty());
    }

    /** A store that keeps what is saved together only if all of it could be saved, as a database does. */
    private final class Transactional implements LineageStateStore {
        final Map<String, String> stored = new HashMap<>();
        private Map<String, String> pending;
        String refused;
        /** Refused only when written by itself, so that a transaction holding it fails at its end and not at this record. */
        String refusedAlone;
        boolean refuseTogether;
        int transactions;
        @Override public String loadLineageState(String lineageId) { return stored.get(lineageId); }
        @Override public void saveLineageState(String lineageId, String state) {
            if (lineageId.equals(refused) || pending == null && lineageId.equals(refusedAlone)) throw new IllegalStateException("test write failure");
            (pending != null ? pending : stored).put(lineageId, state);
        }
        @Override public boolean inOneTransaction(Runnable writes) {
            transactions++;
            pending = new HashMap<>();
            try {
                writes.run();
                if (refuseTogether) throw new IllegalStateException("test commit failure");
                stored.putAll(pending);
                return true;
            } finally { pending = null; }
        }
    }

    @Test
    void changedLineagesAreSavedTogetherAndDroppedOnlyOnceTheyAreStored() {
        var together = new Transactional();
        var registry = new LineageRegistry();
        registry.setStateStore(together, QUIET);
        for (String line : List.of("a", "b", "c")) experienced(registry, line);
        registry.saveChanged(Set.of());
        assertEquals(1, together.transactions);
        assertEquals(Set.of("a", "b", "c"), together.stored.keySet());
        assertTrue(registry.lineages().isEmpty());
    }

    @Test
    void aLineageThatCannotBeWrittenHoldsUpOnlyItself() {
        var together = new Transactional();
        var registry = new LineageRegistry();
        registry.setStateStore(together, QUIET);
        for (String line : List.of("a", "b", "c")) experienced(registry, line);
        together.refused = "b";
        registry.saveChanged(Set.of());
        assertEquals(Set.of("a", "c"), together.stored.keySet(), "the others were written one by one");
        assertEquals(Set.of("b"), registry.lineages().keySet(), "the one that could not be written stays in memory");
        together.refused = null;
        registry.saveChanged(Set.of());
        assertEquals(Set.of("a", "b", "c"), together.stored.keySet());
        assertTrue(registry.lineages().isEmpty());
    }

    @Test
    void aTransactionThatIsNotKeptCountsNothingAsStored() {
        var together = new Transactional();
        var registry = new LineageRegistry();
        registry.setStateStore(together, QUIET);
        for (String line : List.of("a", "b")) experienced(registry, line);
        together.refuseTogether = true;
        together.refusedAlone = "a";
        registry.saveChanged(Set.of());
        assertEquals(Set.of("b"), together.stored.keySet(), "what the transaction held is not stored; b was written by itself");
        assertEquals(Set.of("a"), registry.lineages().keySet(), "a was in a transaction that was given up, so it stays in memory");
        together.refusedAlone = null;
        registry.saveChanged(Set.of());
        assertEquals(Set.of("a", "b"), together.stored.keySet());
        assertTrue(registry.lineages().isEmpty());
    }

    @Test
    void aStoreOfFilesIsWrittenOneByOneAndOnce() {
        var registry = registry();
        for (String line : List.of("a", "b", "c")) experienced(registry, line);
        registry.saveChanged(Set.of());
        assertEquals(3, writes, "each lineage once: a store without transactions is not tried together first");
        assertEquals(Set.of("a", "b", "c"), records.keySet());
    }

    @Test
    void aRecordThatCannotBeReadIsNeverOverwritten() {
        records.put("line", "version: 1\nid: line\n");
        records.put("other", registry().assignLineage(item(1L, "line-of-someone-else")).encode());
        var damaged = Map.copyOf(records);
        var registry = registry();
        for (int round = 0; round < 2; round++) {
            experienced(registry, "line");
            experienced(registry, "other");
            registry.saveChanged(Set.of("line"));
            registry.saveChanged(Set.of());
            assertEquals(damaged, records);
        }
    }

    @Test
    void withoutAStoreEveryLineageStaysInMemory() {
        var registry = new LineageRegistry();
        experienced(registry, "line");
        registry.saveChanged(Set.of());
        assertEquals(Set.of("line"), registry.lineages().keySet());
    }
}
