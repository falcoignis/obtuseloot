package obtuseloot.lineage;

import obtuseloot.artifacts.Artifact;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** The periodic save goes through lineages one at a time; each step must do for its lineage what saveChanged does for all. */
class LineageStepSaveTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }

    private final Map<String, String> records = new HashMap<>();
    private int writes;
    private boolean refuseWrites;
    private final LineageStateStore store = new LineageStateStore() {
        @Override public String loadLineageState(String lineageId) {
            if ("unreadable".equals(records.get(lineageId))) throw new IllegalStateException("test read failure");
            return records.get(lineageId);
        }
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

    @Test void oneStepSavesAChangedLineageAndDropsItOnlyWhenNoItemOfItIsInPlay() {
        var registry = registry();
        registry.assignLineage(item(1, "worn"));
        registry.assignLineage(item(2, "put-away"));
        assertEquals(Set.of("worn", "put-away"), Set.copyOf(registry.loadedLineageIds()));
        for (String lineageId : registry.loadedLineageIds()) registry.saveOne(lineageId, Set.of("worn"));
        assertEquals(2, writes);
        assertEquals(registry.lineageFor("worn").encode(), records.get("worn"));
        assertNull(registry.lineageFor("put-away"), "stored, and no item of it is in play");
        // Unchanged: encoded to compare, but not written again.
        registry.saveOne("worn", Set.of("worn"));
        assertEquals(2, writes);
        // Changed again, then put away: written, then dropped; it comes back as it was.
        registry.assignLineage(item(3, "worn"));
        String changed = registry.lineageFor("worn").encode();
        registry.saveOne("worn", Set.of());
        assertEquals(3, writes);
        assertNull(registry.lineageFor("worn"));
        assertEquals(changed, registry.assignLineage(item(3, "worn")).encode());
        // A lineage that was dropped between the plan and its step is simply not there any more.
        registry.saveOne("put-away", Set.of());
        assertEquals(3, writes);
    }

    @Test void aLineageThatCannotBeWrittenStaysInMemoryAndOneThatCouldNotBeReadIsNeverWrittenOver() {
        var registry = registry();
        registry.assignLineage(item(1, "stuck"));
        refuseWrites = true;
        registry.saveOne("stuck", Set.of());
        assertNotNull(registry.lineageFor("stuck"), "not stored, so not dropped, although nothing of it is in play");
        refuseWrites = false;
        registry.saveOne("stuck", Set.of());
        assertNull(registry.lineageFor("stuck"));
        assertNotNull(records.get("stuck"));

        records.put("damaged", "unreadable");
        registry.assignLineage(item(2, "damaged")); // starts over in memory
        registry.saveOne("damaged", Set.of("damaged"));
        assertEquals("unreadable", records.get("damaged"), "the record that could not be read is left as it is");
        assertNotNull(registry.lineageFor("damaged"));
        registry.saveOne("damaged", Set.of());
        assertNull(registry.lineageFor("damaged"));
        assertEquals("unreadable", records.get("damaged"));
    }
}
