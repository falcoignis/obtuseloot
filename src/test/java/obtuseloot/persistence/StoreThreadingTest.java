package obtuseloot.persistence;

import obtuseloot.abilities.genome.ArtifactGenome;
import obtuseloot.abilities.genome.GenomeTrait;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** Both real stores with their writer and loader threads: what a read sees, what is stored when, and on which thread. */
class StoreThreadingTest {
    @TempDir Path temp;
    private final UUID owner = new UUID(0, 90);
    private DatabaseManager database;

    private JdbcPlayerStateStore sqlite() throws Exception {
        if (database == null) {
            database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("threads.db"), null, null);
            try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        }
        return new JdbcPlayerStateStore(database, plugin(), JdbcPlayerStateStore.Dialect.SQLITE);
    }

    private YamlPlayerStateStore yaml() { return new YamlPlayerStateStore(plugin()); }

    private static void suspend(PlayerStateStore store) { threads(store).writer().suspend(); }
    private static void resume(PlayerStateStore store) { threads(store).writer().resume(); }
    private static StorageThreads threads(PlayerStateStore store) {
        return store instanceof JdbcPlayerStateStore jdbc ? jdbc.threads() : ((YamlPlayerStateStore) store).threads();
    }

    /** A second store over the same files or tables: it answers with what is stored and nothing else. */
    private PlayerStateStore fresh(PlayerStateStore store) throws Exception {
        return store instanceof JdbcPlayerStateStore ? sqlite() : yaml();
    }

    @Test void aLoadReturnsWhatWaitsToBeWrittenInAFileStore() throws Exception { aLoadReturnsWhatWaitsToBeWritten(yaml()); }
    @Test void aLoadReturnsWhatWaitsToBeWrittenInADatabase() throws Exception { aLoadReturnsWhatWaitsToBeWritten(sqlite()); }

    private void aLoadReturnsWhatWaitsToBeWritten(PlayerStateStore store) throws Exception {
        UUID player = new UUID(7, 1);
        var sword = item(1, 11);
        var legacy = new Artifact(player, "wooden_sword");
        legacy.setArtifactSeed(77L);
        legacy.addLoreHistory("kept by the writer");
        var reputation = new ArtifactReputation();
        reputation.setKills(5);
        var species = new obtuseloot.species.SpeciesRegistrySnapshot(java.util.Map.of("s1", new obtuseloot.species.ArtifactSpecies(
                "s1", "none", "line", 1L, 2, java.util.Map.of("a", 0.5D), java.util.Map.of())), java.util.Map.of("line", "s1"));
        suspend(store); // nothing reaches storage from here on
        store.saveArtifactProfile(sword);
        store.saveLineageState("line", "learned");
        store.saveEcologyState("pool");
        store.saveMarks("marks");
        store.saveNicheState("niches");
        store.saveArtifact(player, legacy);
        store.saveReputation(player, reputation);
        store.saveSpeciesSnapshot(species);
        var stored = fresh(store);
        assertNull(stored.loadArtifactProfile(sword.getArtifactStorageKey()), "not in storage yet");
        assertNull(stored.loadLineageState("line"));
        assertNull(stored.loadReputation(player));
        // Every read of the saving store answers with what it was handed.
        assertEquals(11, store.loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        assertEquals("learned", store.loadLineageState("line"));
        assertEquals("pool", store.loadEcologyState());
        assertEquals("marks", store.loadMarks());
        assertEquals("niches", store.loadNicheState());
        assertEquals(77L, store.loadArtifact(player).getArtifactSeed());
        assertTrue(store.loadArtifact(player).getLoreHistory().contains("kept by the writer"));
        assertEquals(5, store.loadReputation(player).getKills());
        assertEquals(Set.of("s1"), store.loadSpeciesSnapshot().speciesById().keySet());
        assertEquals("s1", store.loadSpeciesSnapshot().lineageRoots().get("line"));
        // A newer save replaces the one that waits; the read follows.
        store.saveLineageState("line", "learned more");
        assertEquals("learned more", store.loadLineageState("line"));
        assertFalse(store.awaitWrites(20), "the writer has not stored them");
        resume(store);
        store.drain();
        assertTrue(store.awaitWrites(20));
        stored = fresh(store);
        assertEquals(11, stored.loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        assertEquals("learned more", stored.loadLineageState("line"));
        assertEquals("pool", stored.loadEcologyState());
        assertEquals("marks", stored.loadMarks());
        assertEquals("niches", stored.loadNicheState());
        assertEquals(77L, stored.loadArtifact(player).getArtifactSeed());
        assertEquals(5, stored.loadReputation(player).getKills());
        assertEquals(0.5D, stored.loadSpeciesSnapshot().speciesById().get("s1").divergenceSnapshot().get("a"));
        assertEquals("learned more", store.loadLineageState("line"), "and the saving store reads the same from storage");
        store.flushPendingWrites();
    }

    @Test void aRemovalThatWaitsIsSeenByALoadInAFileStore() throws Exception { aRemovalThatWaitsIsSeenByALoad(yaml()); }
    @Test void aRemovalThatWaitsIsSeenByALoadInADatabase() throws Exception { aRemovalThatWaitsIsSeenByALoad(sqlite()); }

    private void aRemovalThatWaitsIsSeenByALoad(PlayerStateStore store) throws Exception {
        var sword = item(1, 11);
        store.saveArtifactProfile(sword);
        store.saveLineageState("line", "learned");
        store.drain();
        assertEquals("learned", fresh(store).loadLineageState("line"));
        suspend(store);
        threads(store).save(WriteBehind.Write.delete(new RecordKey(RecordKey.Kind.LINEAGE, "line")));
        threads(store).save(WriteBehind.Write.delete(new RecordKey(RecordKey.Kind.ITEM_PROFILE, sword.getArtifactStorageKey())));
        assertNull(store.loadLineageState("line"), "the record is still stored, but its removal is what was said last");
        assertNull(store.loadArtifactProfile(sword.getArtifactStorageKey()));
        assertEquals("learned", fresh(store).loadLineageState("line"));
        resume(store);
        store.drain();
        assertNull(fresh(store).loadLineageState("line"));
        assertNull(fresh(store).loadArtifactProfile(sword.getArtifactStorageKey()));
        // Removed and saved again: the item is written, not skipped as unchanged.
        store.saveArtifactProfile(sword);
        store.drain();
        assertEquals(11, fresh(store).loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        store.flushPendingWrites();
    }

    @Test void stoppingStoresWhatIsLeftInAFileStore() throws Exception { stoppingStoresWhatIsLeft(yaml()); }
    @Test void stoppingStoresWhatIsLeftInADatabase() throws Exception { stoppingStoresWhatIsLeft(sqlite()); }

    private void stoppingStoresWhatIsLeft(PlayerStateStore store) throws Exception {
        suspend(store); // a writer that gets to nothing
        var items = new ArrayList<Artifact>();
        for (int i = 1; i <= 25; i++) { var item = item(i, i); items.add(item); store.saveArtifactProfile(item); }
        store.saveLineageState("line", "first");
        store.saveLineageState("line", "last");
        store.saveReputation(owner, kills(9));
        assertNull(fresh(store).loadLineageState("line"));
        store.flushPendingWrites();
        var stored = fresh(store);
        for (var item : items) assertEquals(item.getArtifactSeed(), stored.loadArtifactProfile(item.getArtifactStorageKey()).getArtifactSeed());
        assertEquals("last", stored.loadLineageState("line"));
        assertEquals(9, stored.loadReputation(owner).getKills());
        assertEquals(27, store.storageCounters().stored());
        assertEquals(0, store.storageCounters().waiting());
        // The store goes on working, without its thread. In play that would be the server thread writing, and is counted.
        store.countStorageOn(Thread.currentThread());
        store.saveLineageState("line", "after the stop");
        assertEquals("after the stop", fresh(store).loadLineageState("line"));
        assertEquals(1L, store.storageCounters().mainThreadCallsByKind().get("write-after-close"));
        store.countStorageOn(null);
        store.flushPendingWrites(); // stopping twice is harmless
    }

    @Test void aFileThatCannotBeWrittenIsKeptAndWrittenOnceItCan() throws Exception {
        var store = yaml();
        Files.createDirectories(temp.resolve("niche-state.yml/in-the-way"));
        var logger = Logger.getLogger("StoreThreadingTest"); var level = logger.getLevel(); logger.setLevel(Level.OFF);
        try {
            store.saveNicheState("niches");
            store.saveMarks("marks");
            assertThrows(IllegalStateException.class, store::drain);
            assertEquals("marks", fresh(store).loadMarks(), "the other file was written");
            assertEquals("niches", store.loadNicheState(), "what could not be written is what the store answers with");
            assertEquals(1, store.storageCounters().failed());
            store.retryFailedWrites();
            assertThrows(IllegalStateException.class, store::drain, "it keeps failing, and keeps being kept");
            assertEquals(2, store.storageCounters().failedAttempts());
        } finally { logger.setLevel(level); }
        Files.delete(temp.resolve("niche-state.yml/in-the-way"));
        Files.delete(temp.resolve("niche-state.yml"));
        store.retryFailedWrites(); // what every periodic save does
        store.drain();
        assertEquals("niches", fresh(store).loadNicheState());
        assertEquals(0, store.storageCounters().failed());
        store.flushPendingWrites();
    }

    @Test void sqliteReadersAndTheWriterDoNotWaitForEachOther() throws Exception {
        var store = sqlite();
        store.saveLineageState("read", "stored");
        store.drain();
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var mode = statement.executeQuery("PRAGMA journal_mode")) {
            assertEquals("wal", mode.getString(1));
        }
        assertEquals("wal", database.journalMode());
        // The writer has written inside its transaction and is slow to commit.
        var writing = new CountDownLatch(1);
        var mayCommit = new CountDownLatch(1);
        store.beforeCommit = () -> {
            writing.countDown();
            try { mayCommit.await(20, TimeUnit.SECONDS); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        };
        store.saveLineageState("slow", "written");
        assertTrue(writing.await(10, TimeUnit.SECONDS));
        store.beforeCommit = () -> { };
        var reader = sqlite(); // reads storage itself, as the server thread does for a record nobody holds
        long start = System.nanoTime();
        for (int i = 0; i < 50; i++) assertEquals("stored", reader.loadLineageState("read"));
        assertNull(reader.loadLineageState("slow"), "not committed, so not there");
        long readMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(readMillis < 2_000, "reads went on while the writer held its transaction: " + readMillis + " ms");
        assertEquals("written", store.loadLineageState("slow"), "the saving store answers with what it holds");
        mayCommit.countDown();
        store.drain();
        assertEquals("written", reader.loadLineageState("slow"));
        // And the other way round: a reader in the middle of a result does not hold up a commit.
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT lineage_id FROM lineage_state")) {
            assertTrue(rows.next());
            start = System.nanoTime();
            store.saveLineageState("during a read", "written");
            store.drain();
            long writeMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertTrue(writeMillis < 2_000, "the commit did not wait for the reader: " + writeMillis + " ms");
            assertTrue(rows.next());
        }
        assertEquals("written", reader.loadLineageState("during a read"));
        store.flushPendingWrites();
    }

    /**
     * A new item's record is looked for before it is written. If that look were only a read, anything committed over
     * another connection before the write would have SQLite refuse the write at once. So the writer holds the write
     * lock from the start of its transaction, and whoever else writes waits for it.
     */
    @Test void theSqliteWriterHoldsTheWriteLockFromTheStartOfItsTransaction() throws Exception {
        var store = sqlite();
        var sword = item(1, 11);
        store.createArtifactProfile(sword);
        store.drain();
        var looking = new CountDownLatch(1);
        var mayGoOn = new CountDownLatch(1);
        store.beforeCommit = () -> {
            looking.countDown();
            try { mayGoOn.await(20, TimeUnit.SECONDS); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        };
        store.createArtifactProfile(sword); // the same birth again: the writer finds it stored and writes nothing
        assertTrue(looking.await(10, TimeUnit.SECONDS));
        store.beforeCommit = () -> { };
        try (var other = java.sql.DriverManager.getConnection("jdbc:sqlite:" + temp.resolve("threads.db"));
             var statement = other.createStatement()) {
            statement.execute("PRAGMA busy_timeout=100");
            var refused = assertThrows(java.sql.SQLException.class,
                    () -> statement.executeUpdate("INSERT INTO lineage_state(lineage_id,payload) VALUES ('elsewhere','x')"));
            assertTrue(refused.getMessage().contains("SQLITE_BUSY"), refused.getMessage());
            assertEquals(11, sqlite().loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed(), "reading goes on all the while");
            mayGoOn.countDown();
            store.drain();
            assertEquals(1, statement.executeUpdate("INSERT INTO lineage_state(lineage_id,payload) VALUES ('elsewhere','x')"));
        }
        // What the failing run of another test showed: births under way while another connection changes the schema.
        try (var connection = database.openConnection(); var statement = connection.createStatement()) {
            for (int i = 2; i <= 40; i++) {
                store.createArtifactProfile(item(i, i));
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS elsewhere_" + i + "(id INTEGER)");
            }
        }
        store.drain();
        for (int i = 2; i <= 40; i++) assertEquals(i, fresh(store).loadArtifactProfile(item(i, i).getArtifactStorageKey()).getArtifactSeed());
        store.flushPendingWrites();
    }

    @Test void whatWasReadAheadIsUsedInsteadOfStorageInAFileStore() throws Exception { whatWasReadAheadIsUsed(yaml()); }
    @Test void whatWasReadAheadIsUsedInsteadOfStorageInADatabase() throws Exception { whatWasReadAheadIsUsed(sqlite()); }

    private void whatWasReadAheadIsUsed(PlayerStateStore store) throws Exception {
        var sword = item(1, 11);
        sword.setLatentLineage("line-of-the-sword");
        var bow = item(2, 22);
        bow.setLatentLineage("line-of-the-bow");
        UUID player = new UUID(7, 2);
        var writer = fresh(store);
        writer.saveArtifactProfile(sword);
        writer.saveArtifactProfile(bow);
        writer.saveLineageState("line-of-the-sword", "learned");
        writer.saveReputation(player, kills(4));
        writer.flushPendingWrites();

        store.countStorageOn(Thread.currentThread()); // this thread stands for the server thread, in play
        String missing = "artifact:" + new UUID(0, 404);
        store.prefetchItems(List.of(sword.getArtifactStorageKey(), bow.getArtifactStorageKey(), missing, "player:not-an-item"))
                .get(10, TimeUnit.SECONDS);
        var login = new Thread(() -> store.prefetchPlayer(player), "test-login");
        login.start();
        login.join(10_000);
        assertEquals(0, store.storageCounters().mainThreadCalls(), "reading ahead is not the server thread's work");
        long fetched = store.storageCounters().fetched();
        assertTrue(fetched >= 6, "two items, a missing item, both lineages and the player: " + fetched);

        assertEquals(11, store.loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        assertEquals("learned", store.loadLineageState("line-of-the-sword"));
        assertNull(store.loadLineageState("line-of-the-bow"), "read ahead, and storage has none");
        assertNull(store.loadArtifactProfile(missing), "that a record is missing was read ahead too");
        assertEquals(4, store.loadReputation(player).getKills());
        assertEquals(0, store.storageCounters().mainThreadCalls(), "none of it touched storage on this thread");
        assertEquals(5, store.storageCounters().warmHits());

        // Used once, then it is the caller's: the next read of the same record is storage again, and is counted.
        assertEquals(11, store.loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        assertEquals(1, store.storageCounters().mainThreadCalls());
        assertEquals(1L, store.storageCounters().mainThreadCallsByKind().get("item-profile"));
        assertTrue(store.storageCounters().mainThreadNanos() > 0);

        // A save after the read ahead wins over it.
        bow.addLoreHistory("changed since it was read ahead");
        store.saveArtifactProfile(bow);
        store.drain();
        assertTrue(store.loadArtifactProfile(bow.getArtifactStorageKey()).getLoreHistory().contains("changed since it was read ahead"));

        // A record that waits to be written is not read ahead at all.
        suspend(store);
        sword.addLoreHistory("waiting");
        store.saveArtifactProfile(sword);
        store.prefetchItems(List.of(sword.getArtifactStorageKey())).get(10, TimeUnit.SECONDS);
        assertEquals(fetched, store.storageCounters().fetched());
        assertTrue(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("waiting"));
        resume(store);
        store.drain();

        // Startup and shutdown are allowed to wait and are not counted.
        long counted = store.storageCounters().mainThreadCalls();
        store.countStorageOn(null);
        store.loadArtifactProfile(sword.getArtifactStorageKey());
        assertEquals(counted, store.storageCounters().mainThreadCalls());
        assertEquals(4, store.storageCounters().lines().size());
        assertTrue(store.storageCounters().lines().get(0).startsWith("mainThreadStorage: calls=" + counted + " totalMs="), store.storageCounters().lines().get(0));
        assertTrue(store.storageCounters().lines().get(2).startsWith("writer: stored="), store.storageCounters().lines().get(2));
        store.flushPendingWrites();
        assertEquals(0, store.storageCounters().warmRecords(), "nothing is kept once the store is stopped");
    }

    @Test void aReadAheadThatFailsLeavesTheFailureToWhoeverUsesTheRecord() throws Exception {
        UUID player = new UUID(7, 3);
        Files.createDirectories(temp.resolve("playerdata"));
        Files.writeString(temp.resolve("playerdata/" + player + ".yml"), "artifact:\n  item-category: [unterminated\n");
        var store = yaml();
        var login = new Thread(() -> store.prefetchPlayer(player), "test-login");
        login.start();
        login.join(10_000);
        assertThrows(PlayerStateLoadException.class, () -> store.loadReputation(player), "read ahead as text; refused when it is parsed");
        // A database that cannot be read: nothing is kept, nothing is thrown on the login thread.
        var broken = new JdbcPlayerStateStore(new DatabaseManager("jdbc:sqlite:" + temp.resolve("no-schema.db"), null, null),
                plugin(), JdbcPlayerStateStore.Dialect.SQLITE);
        var failure = new Throwable[1];
        var second = new Thread(() -> { try { broken.prefetchPlayer(player); } catch (Throwable thrown) { failure[0] = thrown; } }, "test-login");
        second.start();
        second.join(10_000);
        assertNull(failure[0]);
        broken.prefetchItems(List.of("artifact:" + new UUID(0, 1))).get(10, TimeUnit.SECONDS);
        assertEquals(0, broken.storageCounters().fetched());
        assertThrows(PlayerStateLoadException.class, () -> broken.loadReputation(player));
        assertThrows(IllegalStateException.class, () -> broken.loadArtifactProfile("artifact:" + new UUID(0, 1)));
    }

    @Test void aBirthDoesNotReadStorageAndIsRefusedWhileStorageRefusesWrites() throws Exception {
        var store = sqlite();
        var manager = new ArtifactManager(store);
        store.countStorageOn(Thread.currentThread());
        var born = new ArrayList<Artifact>();
        for (int i = 1; i <= 20; i++) { var item = item(i, i); manager.registerItem(item); born.add(item); }
        assertEquals(0, store.storageCounters().mainThreadCalls(), "a birth hands its profile over and reads nothing");
        assertThrows(IllegalStateException.class, () -> manager.registerItem(born.get(0)), "an identity in memory is refused at once");
        assertTrue(store.awaitWrites(10_000));
        assertEquals(0, store.storageCounters().mainThreadCalls(), "waiting for the writer is not storage access, and is counted apart");
        assertEquals(1, store.storageCounters().worldSaveWaits());
        for (var item : born) assertEquals(item.getArtifactSeed(), fresh(store).loadArtifactProfile(item.getArtifactStorageKey()).getArtifactSeed());

        // An identity that is stored but not in memory: the writer refuses to replace it, and the record is untouched.
        var logger = Logger.getLogger("StoreThreadingTest"); var level = logger.getLevel(); logger.setLevel(Level.OFF);
        try {
            var impostor = item(1, 999);
            var otherStore = sqlite();
            new ArtifactManager(otherStore).registerItem(impostor);
            assertThrows(IllegalStateException.class, otherStore::drain);
            assertEquals(1, fresh(store).loadArtifactProfile(impostor.getArtifactStorageKey()).getArtifactSeed());
            impostor.addLoreHistory("saved again");
            otherStore.saveArtifactProfile(impostor);
            assertThrows(IllegalStateException.class, otherStore::drain);
            assertEquals(1, fresh(store).loadArtifactProfile(impostor.getArtifactStorageKey()).getArtifactSeed(), "nor by a later save of it");

            // Storage refuses writes: after the first birth that shows it, no item is born until something is stored again.
            try (var connection = database.openConnection(); var statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TRIGGER refuse BEFORE INSERT ON artifact_profiles BEGIN SELECT RAISE(ABORT,'refused'); END");
            }
            var unlucky = item(50, 50);
            manager.registerItem(unlucky);
            assertThrows(IllegalStateException.class, store::drain);
            assertTrue(store.writesFailing());
            var refused = item(51, 51);
            assertThrows(IllegalStateException.class, () -> manager.registerItem(refused));
            assertEquals(20 + 1, manager.cachedItemProfiles(), "nothing was kept of the birth that was refused");
            assertFalse(store.awaitWrites(10_000), "the attempt that the refused birth asked for has failed too");
            try (var connection = database.openConnection(); var statement = connection.createStatement()) { statement.executeUpdate("DROP TRIGGER refuse"); }
            assertThrows(IllegalStateException.class, () -> manager.registerItem(refused), "refused, but it has the kept record tried again");
            assertTrue(store.awaitWrites(10_000));
            assertFalse(store.writesFailing());
            manager.registerItem(refused);
            store.drain();
            assertEquals(50, fresh(store).loadArtifactProfile(unlucky.getArtifactStorageKey()).getArtifactSeed(), "the birth that showed the failure was kept and stored");
            assertEquals(51, fresh(store).loadArtifactProfile(refused.getArtifactStorageKey()).getArtifactSeed());
        } finally { logger.setLevel(level); }
        store.flushPendingWrites();
    }

    @Test void aSliceOfAPeriodicSaveIsOneBatchAndASaveThatThrowsInItDoesNotLoseTheOthers() throws Exception {
        var store = sqlite();
        long transactions = store.storageCounters().batches();
        assertThrows(IllegalArgumentException.class, () -> store.handOverTogether(() -> {
            store.saveLineageState("a", "1");
            store.saveLineageState("b", "1");
            assertEquals("1", store.loadLineageState("a"), "a read inside the batch sees what the batch saved");
            store.saveNicheState("niches");
            throw new IllegalArgumentException("a step went wrong");
        }));
        store.drain();
        assertEquals(1, store.storageCounters().batches() - transactions, "three records, one transaction");
        assertEquals("1", fresh(store).loadLineageState("b"));
        assertEquals("niches", fresh(store).loadNicheState());
        store.flushPendingWrites();
    }

    private ArtifactReputation kills(int count) {
        var reputation = new ArtifactReputation();
        reputation.setKills(count);
        return reputation;
    }

    private Artifact item(long id, long seed) {
        var artifact = new Artifact(owner, "wooden_sword");
        artifact.setArtifactStorageKey("artifact:" + new UUID(0, id));
        artifact.setArtifactSeed(seed);
        var traits = new EnumMap<GenomeTrait, Double>(GenomeTrait.class);
        for (var trait : GenomeTrait.values()) traits.put(trait, 0.23);
        artifact.setGenome(new ArtifactGenome(seed, traits, traits, Set.of(GenomeTrait.RESONANCE)));
        return artifact;
    }

    private Plugin plugin() {
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[]{Plugin.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getDataFolder" -> temp.toFile();
            case "getLogger" -> Logger.getLogger("StoreThreadingTest");
            default -> null;
        });
    }
}
