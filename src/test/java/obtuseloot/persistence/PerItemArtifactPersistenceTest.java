package obtuseloot.persistence;

import obtuseloot.abilities.AbilityFamily;
import obtuseloot.abilities.genome.*;
import obtuseloot.artifacts.*;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class PerItemArtifactPersistenceTest {
    @TempDir Path temp;
    private final UUID owner = new UUID(0, 90);

    @Test void sqliteKeepsTwoItemsAndTradeHistoryIndependent() throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("items.db"), null, null);
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        roundTrip(new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE));
    }

    @Test void yamlKeepsTwoItemsAndTradeHistoryIndependent() {
        var store = new YamlPlayerStateStore(plugin());
        roundTrip(store);
        store.flushPendingWrites();
    }

    @Test void corruptProfileIsRefusedWithoutGeneratingASubstitute() {
        var artifact = item(1, -12);
        String encoded = ArtifactProfileCodec.encode(artifact);
        assertThrows(PlayerStateLoadException.class, () -> ArtifactProfileCodec.decode(artifact.getArtifactStorageKey(),
                encoded.replace("profile-version: 6", "profile-version: 90")));
        assertThrows(PlayerStateLoadException.class, () -> ArtifactProfileCodec.decode(artifact.getArtifactStorageKey(),
                encoded.replace("SURVIVAL_INSTINCT: 0.23", "SURVIVAL_INSTINCT: .NaN")));
        assertThrows(IllegalArgumentException.class, () -> ArtifactStorageKeys.itemId("artifact:../../unsafe"));
        assertThrows(IllegalArgumentException.class, () -> ArtifactStorageKeys.itemId("artifact:00000000000000000000000000000001"));
    }

    @Test void inactiveCacheIsBoundedAndFailedSavesCannotEvictUnsavedHistory() throws Exception {
        var previous = obtuseloot.config.RuntimeSettings.get();
        try {
            var config = new org.bukkit.configuration.file.YamlConfiguration();
            config.set("runtime.activeArtifactCacheMaxEntries", 16);
            obtuseloot.config.RuntimeSettings.load(config);
            var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("cache.db"), null, null);
            try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
            var delegate = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
            var refuseFirst = new java.util.concurrent.atomic.AtomicBoolean();
            String firstKey = item(1, 1).getArtifactStorageKey();
            var store = new PlayerStateStore() {
                public void saveArtifact(UUID id, Artifact artifact) { delegate.saveArtifact(id, artifact); }
                public Artifact loadArtifact(UUID id) { return delegate.loadArtifact(id); }
                public void saveReputation(UUID id, obtuseloot.reputation.ArtifactReputation rep) { delegate.saveReputation(id, rep); }
                public obtuseloot.reputation.ArtifactReputation loadReputation(UUID id) { return delegate.loadReputation(id); }
                public Artifact loadArtifactProfile(String key) { return delegate.loadArtifactProfile(key); }
                public void saveArtifactProfile(Artifact artifact) {
                    if (firstKey.equals(artifact.getArtifactStorageKey()) && refuseFirst.get()) throw new IllegalStateException("test write failure");
                    delegate.saveArtifactProfile(artifact);
                }
            };
            var manager = new ArtifactManager(store);
            var first = item(1, 1);
            manager.registerItem(first);
            first.setLastUtilityHistory("unsaved-observed-history");
            first.setEvolutionPath("strider-formed");
            new obtuseloot.evolution.GenomeEvolutionEngine().advance(first);
            refuseFirst.set(true);
            assertThrows(IllegalStateException.class, () -> manager.saveItem(first));
            for (int i = 2; i < 40; i++) manager.registerItem(item(i, i));
            assertTrue(manager.cachedItemProfiles() <= 16);
            assertSame(first, manager.resolveByStorageKey(firstKey), "Dirty state must remain in the retry buffer");
            refuseFirst.set(false); manager.saveAll();
            assertEquals("unsaved-observed-history", delegate.loadArtifactProfile(firstKey).getLastUtilityHistory());
            var saved = delegate.loadArtifactProfile(firstKey);
            assertEquals(first.getGenome().traits(), saved.getGenome().traits());
            assertEquals(first.getGenomeRevision(), saved.getGenomeRevision());
            assertFalse(new obtuseloot.evolution.GenomeEvolutionEngine().advance(saved));
            delegate.drain();
            assertEquals(39, countProfiles(database), "Memory eviction must never delete persisted items");
        } finally {
            var field = obtuseloot.config.RuntimeSettings.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, previous);
        }
    }

    @Test void puttingAnUnchangedItemAwayIsNotAnotherWriteButEveryChangeIs() throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("writes.db"), null, null);
        try (var connection = database.openConnection(); var statement = connection.createStatement()) {
            new SqlSchemaManager().ensureSchema(connection);
            statement.executeUpdate("CREATE TABLE writes(storage_key TEXT)");
            for (String event : new String[]{"INSERT", "UPDATE"}) statement.executeUpdate("CREATE TRIGGER count_" + event + " AFTER "
                    + event + " ON artifact_profiles BEGIN INSERT INTO writes VALUES (NEW.storage_key); END");
        }
        var store = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        var manager = new ArtifactManager(store);
        var sword = item(1, 1);
        manager.registerItem(sword);
        manager.activateItem(owner, sword);
        store.drain(); // the store's writer thread does the writing; the table is counted once it is done
        assertEquals(1, writes(database));
        sword.getItemReputation().recordKill();
        // What one hotbar switch does: the equipment check saves the item, then unbinding the hand saves it again.
        manager.saveItem(sword); store.drain(); manager.unload(owner); manager.saveAll();
        store.drain();
        assertEquals(2, writes(database));
        assertEquals(1, store.loadArtifactProfile(sword.getArtifactStorageKey()).getItemReputation().getKills());
        sword.addLoreHistory("one more change"); manager.saveItem(sword);
        store.drain();
        assertEquals(3, writes(database));
        try (var connection = database.openConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TRIGGER refuse BEFORE UPDATE ON artifact_profiles BEGIN SELECT RAISE(ABORT,'refused'); END");
        }
        sword.addLoreHistory("refused once");
        assertThrows(IllegalStateException.class, () -> { manager.saveItem(sword); store.drain(); });
        assertFalse(stored(database, sword.getArtifactStorageKey()).getLoreHistory().contains("refused once"));
        assertTrue(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("refused once"),
                "what could not be written is still what the store answers with");
        try (var connection = database.openConnection(); var statement = connection.createStatement()) { statement.executeUpdate("DROP TRIGGER refuse"); }
        manager.saveItem(sword);
        store.drain();
        assertTrue(stored(database, sword.getArtifactStorageKey()).getLoreHistory().contains("refused once"), "a failed write is retried");
        assertEquals(4, writes(database));
    }

    /** What the table holds, read by a store that knows nothing of what another store's writer still has. */
    private Artifact stored(DatabaseManager database, String storageKey) {
        return new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE).loadArtifactProfile(storageKey);
    }

    @Test void aPeriodicSaveWritesAllChangedItemsAsOneTransaction() throws Exception {
        var borrowed = new java.util.concurrent.atomic.AtomicInteger();
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("together.db"), null, null) {
            @Override public java.sql.Connection openConnection() throws java.sql.SQLException { borrowed.incrementAndGet(); return super.openConnection(); }
            // The store's writer thread writes over a connection of its own.
            @Override public java.sql.Connection openWriterConnection() throws java.sql.SQLException { borrowed.incrementAndGet(); return super.openWriterConnection(); }
        };
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        var store = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        var manager = new ArtifactManager(store);
        var items = new ArrayList<Artifact>();
        for (int i = 1; i <= 30; i++) { var item = item(i, i); manager.registerItem(item); items.add(item); }
        for (var item : items) { item.addLoreHistory("changed"); manager.markDirty(item); }
        store.drain();
        borrowed.set(0);
        long transactions = store.storageCounters().batches();
        manager.saveAll();
        store.drain();
        assertTrue(borrowed.get() <= 3, "thirty changed items are one transaction, not thirty: " + borrowed.get());
        assertEquals(1, store.storageCounters().batches() - transactions, "thirty changed items are one transaction");
        for (var item : items) assertTrue(stored(database, item.getArtifactStorageKey()).getLoreHistory().contains("changed"));
        // Nothing is left to write: the next save does not touch the database for them.
        borrowed.set(0);
        manager.saveAll();
        store.drain();
        assertEquals(0, borrowed.get());
    }

    @Test void anItemThatCannotBeWrittenHoldsUpOnlyItselfWhenManyAreSavedTogether() throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("refused.db"), null, null);
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        var store = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        var manager = new ArtifactManager(store);
        var items = new ArrayList<Artifact>();
        for (int i = 1; i <= 12; i++) { var item = item(i, i); manager.registerItem(item); items.add(item); }
        String refused = items.get(7).getArtifactStorageKey();
        try (var connection = database.openConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TRIGGER refuse BEFORE UPDATE ON artifact_profiles WHEN NEW.storage_key = '" + refused
                    + "' BEGIN SELECT RAISE(ABORT,'refused'); END");
        }
        for (var item : items) { item.addLoreHistory("changed"); manager.markDirty(item); }
        var logger = Logger.getLogger("ObtuseLoot"); var level = logger.getLevel(); logger.setLevel(java.util.logging.Level.OFF);
        try {
            store.drain(); // the twelve births
            manager.saveAll();
            assertThrows(IllegalStateException.class, store::drain, "the refused item is reported");
        } finally { logger.setLevel(level); }
        // The transaction was given up as a whole, so every other item had to be written again, and was.
        for (var item : items) assertEquals(!item.getArtifactStorageKey().equals(refused),
                stored(database, item.getArtifactStorageKey()).getLoreHistory().contains("changed"), item.getArtifactStorageKey());
        assertTrue(store.loadArtifactProfile(refused).getLoreHistory().contains("changed"), "the store answers with what it still has to write");
        try (var connection = database.openConnection(); var statement = connection.createStatement()) { statement.executeUpdate("DROP TRIGGER refuse"); }
        manager.saveAll();
        store.drain();
        assertTrue(stored(database, refused).getLoreHistory().contains("changed"), "the refused item was kept and is written at the next save");
    }

    @Test void recordsSavedTogetherAreAllStoredOrNoneIs() throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("atomic.db"), null, null);
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        var store = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        var sword = item(1, 1);
        long transactions = store.storageCounters().batches();
        assertTrue(store.inOneTransaction(() -> { store.saveArtifactProfile(sword); store.saveLineageState("a", "first"); store.saveLineageState("b", "second"); }));
        store.drain();
        assertEquals(1, store.storageCounters().batches() - transactions, "three records, one transaction");
        assertNotNull(store.loadArtifactProfile(sword.getArtifactStorageKey()));
        assertEquals("first", store.loadLineageState("a"));
        assertEquals("second", store.loadLineageState("b"));
        sword.addLoreHistory("never stored");
        assertThrows(IllegalStateException.class, () -> store.inOneTransaction(() -> {
            store.saveArtifactProfile(sword); store.saveLineageState("a", "changed"); throw new IllegalStateException("test failure");
        }));
        assertFalse(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("never stored"));
        assertEquals("first", store.loadLineageState("a"));
        // What was given up does not count as written: the same record is written when it is saved again.
        store.saveArtifactProfile(sword);
        assertTrue(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("never stored"));
        // The same when what ended the transaction was not an exception but an Error.
        sword.addLoreHistory("lost to an error");
        assertThrows(StackOverflowError.class, () -> store.inOneTransaction(() -> { store.saveArtifactProfile(sword); throw new StackOverflowError("test"); }));
        assertFalse(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("lost to an error"));
        store.saveArtifactProfile(sword);
        assertTrue(store.loadArtifactProfile(sword.getArtifactStorageKey()).getLoreHistory().contains("lost to an error"));
        // And the store is back to one transaction for each record.
        store.saveLineageState("a", "alone");
        assertEquals("alone", store.loadLineageState("a"));
        store.drain();
        assertEquals("alone", new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE).loadLineageState("a"));
        assertTrue(stored(database, sword.getArtifactStorageKey()).getLoreHistory().contains("lost to an error"));
    }

    private int writes(DatabaseManager database) throws Exception {
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM writes")) { return result.getInt(1); }
    }

    @Test void aYamlItemFileThatDisappearedIsWrittenAgain() throws Exception {
        var store = new YamlPlayerStateStore(plugin());
        var sword = item(1, 1);
        store.saveArtifactProfile(sword);
        store.drain();
        java.nio.file.Files.delete(temp.resolve("artifacts/" + new UUID(0, 1) + ".yml"));
        store.saveArtifactProfile(sword);
        store.drain();
        assertTrue(java.nio.file.Files.exists(temp.resolve("artifacts/" + new UUID(0, 1) + ".yml")));
        assertEquals(1, store.loadArtifactProfile(sword.getArtifactStorageKey()).getArtifactSeed());
        long written = store.storageCounters().stored();
        store.saveArtifactProfile(sword);
        store.drain();
        assertEquals(written, store.storageCounters().stored(), "an unchanged item whose file is there is not written again");
        store.flushPendingWrites();
    }

    @Test void yamlForgetsOldPlayersInMemoryButNeverUnsavedOnes() throws Exception {
        var store = new YamlPlayerStateStore(plugin());
        UUID stuck = new UUID(1, 0);
        assertNull(store.loadReputation(stuck));
        java.nio.file.Files.createDirectories(temp.resolve("playerdata/" + stuck + ".yml/in-the-way"));
        store.saveReputation(stuck, kills(7)); // its file cannot be written: a folder has that name
        for (int i = 1; i <= 600; i++) store.saveReputation(new UUID(1, i), kills(i));
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        while (!java.nio.file.Files.exists(temp.resolve("playerdata/" + new UUID(1, 600) + ".yml")) && System.nanoTime() < deadline) Thread.sleep(5);
        Thread.sleep(50);
        for (int i = 1; i <= 600; i++) assertEquals(i, store.loadReputation(new UUID(1, i)).getKills());
        assertTrue(store.cachedPlayers() <= YamlPlayerStateStore.CACHED_PLAYERS + 1, "cached: " + store.cachedPlayers());
        java.nio.file.Files.delete(temp.resolve("playerdata/" + stuck + ".yml/in-the-way"));
        java.nio.file.Files.delete(temp.resolve("playerdata/" + stuck + ".yml"));
        store.flushPendingWrites();
        assertEquals(7, new YamlPlayerStateStore(plugin()).loadReputation(stuck).getKills());
    }

    private obtuseloot.reputation.ArtifactReputation kills(int count) {
        var reputation = new obtuseloot.reputation.ArtifactReputation();
        reputation.setKills(count);
        return reputation;
    }

    private int countProfiles(DatabaseManager database) throws Exception {
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM artifact_profiles")) {
            assertTrue(result.next()); return result.getInt(1);
        }
    }

    private void roundTrip(PlayerStateStore store) {
        assertNull(store.loadNicheState(), "nothing saved yet");
        assertNull(store.loadLineageState("line/../a"));
        store.saveNicheState("niches: \u00e9"); store.saveNicheState("niches: 2 \u00e9");
        store.saveLineageState("line/../a", "first"); store.saveLineageState("line/../b", "second");
        store.saveLineageState("line/../a", "first again");
        assertEquals("niches: 2 \u00e9", store.loadNicheState());
        assertEquals("first again", store.loadLineageState("line/../a"));
        assertEquals("second", store.loadLineageState("line/../b"));
        assertNull(store.loadMarks(), "nothing saved yet");
        store.saveMarks("marks 1 0\n"); store.saveMarks("marks 1 1\nwheat");
        assertEquals("marks 1 1\nwheat", store.loadMarks());
        assertEquals("niches: 2 \u00e9", store.loadNicheState());
        assertNull(store.loadEcologyState(), "niches and the inheritance pool are separate records");
        var first = item(1, -12);
        var second = item(2, Long.MIN_VALUE);
        first.getItemReputation().recordUtilityExperience(AbilityFamily.SURVIVAL, 1.75);
        first.addLoreHistory("A paid harvest");
        first.setParentStorageKey("artifact:" + new UUID(0, 8));
        first.setParentGenomeRevision(2);
        first.setParentGenomeSeed(-123L);
        first.setInheritanceGeneration(4);
        first.setEvolutionPath("strider-formed");
        new obtuseloot.evolution.GenomeEvolutionEngine().advance(first);
        var manager = new ArtifactManager(store);
        manager.registerItem(first);
        manager.registerItem(second);
        var reloaded = store.loadArtifactProfile(first.getArtifactStorageKey());
        assertEquals(-12, reloaded.getArtifactSeed());
        assertEquals(first.getGenome().traits(), reloaded.getGenome().traits());
        assertEquals(first.getItemReputation().encodeUtilityExperience(), reloaded.getItemReputation().encodeUtilityExperience());
        assertEquals(1, reloaded.getItemReputation().getSurvival());
        assertEquals(0, store.loadArtifactProfile(second.getArtifactStorageKey()).getItemReputation().getTotalScore());
        UUID buyer = new UUID(0, 91);
        var freshManager = new ArtifactManager(store);
        var traded = freshManager.resolveByStorageKey(first.getArtifactStorageKey());
        freshManager.activateItem(buyer, traded);
        freshManager.saveAll();
        traded = store.loadArtifactProfile(first.getArtifactStorageKey());
        assertEquals(buyer, traded.getOwnerId());
        assertEquals(first.getArtifactSeed(), traded.getArtifactSeed());
        assertEquals(first.getParentStorageKey(), traded.getParentStorageKey());
        assertEquals(4, traded.getInheritanceGeneration());
        assertTrue(traded.getLoreHistory().contains("A paid harvest"));
        assertEquals(first.getGenome().traits(), traded.getGenome().traits());
        assertEquals(first.getGenome().latentTraits(), traded.getGenome().latentTraits());
        assertEquals(first.getGenome().activatedLatentTraits(), traded.getGenome().activatedLatentTraits());
        assertEquals(first.getGenomeRevision(), traded.getGenomeRevision());
        assertEquals(first.getGenomeEvolutionState(), traded.getGenomeEvolutionState());
        assertFalse(new obtuseloot.evolution.GenomeEvolutionEngine().advance(traded), "A trade/restart cannot replay evolution");
        freshManager.activateItem(buyer, traded);
        traded.setArchetypePath("strider");
        var transition = new obtuseloot.awakening.AwakeningEngine().forceAwakening(null, traded, traded.getItemReputation());
        assertNotNull(transition);
        var transitionedGenome = transition.replacement().getGenome();
        var replacement = freshManager.replaceIdentity(buyer, transition);
        assertSame(transitionedGenome, replacement.getGenome(), "Manager must not overwrite the newly evolved genome");
        freshManager.saveAll();
        var persistedReplacement = store.loadArtifactProfile(replacement.getArtifactStorageKey());
        assertEquals(transitionedGenome.traits(), persistedReplacement.getGenome().traits());
        assertEquals(replacement.getGenomeRevision(), persistedReplacement.getGenomeRevision());
        assertThrows(IllegalStateException.class, () -> freshManager.replaceIdentity(buyer, transition));
        assertSame(replacement, freshManager.getLoadedArtifacts().get(buyer), "Rejected identity replay cannot change loaded state");
        assertEquals(owner, store.loadArtifactProfile(second.getArtifactStorageKey()).getOwnerId());
        assertThrows(PlayerStateLoadException.class, () -> freshManager.resolveByStorageKey("artifact:" + new UUID(0, 99)));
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
            case "getLogger" -> Logger.getLogger("PerItemArtifactPersistenceTest");
            default -> null;
        });
    }
}
