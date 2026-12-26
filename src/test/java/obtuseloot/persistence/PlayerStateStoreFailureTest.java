package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** A failed read or write must be reported, never mistaken for "no record" or silently dropped. */
class PlayerStateStoreFailureTest {

    @TempDir
    Path tempDir;

    @Test
    void jdbcLoadFailureThrowsInsteadOfReportingNoRecord() {
        // No schema: every query fails with "no such table".
        DatabaseManager database = new DatabaseManager("jdbc:sqlite:" + tempDir.resolve("broken.db"), null, null);
        JdbcPlayerStateStore store = new JdbcPlayerStateStore(database, plugin(), JdbcPlayerStateStore.Dialect.SQLITE);
        UUID playerId = UUID.randomUUID();

        PlayerStateLoadException artifactFailure = assertThrows(PlayerStateLoadException.class, () -> store.loadArtifact(playerId));
        assertEquals(playerId, artifactFailure.playerId());
        assertThrows(PlayerStateLoadException.class, () -> store.loadReputation(playerId));
    }

    @Test
    void jdbcSaveFailureThrows() {
        DatabaseManager database = new DatabaseManager("jdbc:sqlite:" + tempDir.resolve("broken.db"), null, null);
        JdbcPlayerStateStore store = new JdbcPlayerStateStore(database, plugin(), JdbcPlayerStateStore.Dialect.SQLITE);
        UUID playerId = UUID.randomUUID();
        Artifact artifact = new Artifact(playerId, "wooden_sword");
        artifact.setArtifactSeed(1L);

        // The store's writer thread does the writing; drain() waits for it and throws what the record failed with.
        assertThrows(PlayerStateSaveException.class, () -> { store.saveArtifact(playerId, artifact); store.drain(); });
        assertThrows(PlayerStateSaveException.class, () -> { store.saveReputation(playerId, new ArtifactReputation()); store.drain(); });
        // What could not be stored is still what the store answers with, so nothing is regenerated over it.
        assertEquals(1L, store.loadArtifact(playerId).getArtifactSeed());
        // And once the writer is stopped, a save that cannot be stored throws where it is made.
        store.flushPendingWrites();
        assertThrows(PlayerStateSaveException.class, () -> store.saveArtifact(playerId, artifact));
    }

    @Test
    void yamlUnreadableFileThrowsAndIsNotOverwritten() throws Exception {
        UUID playerId = UUID.randomUUID();
        Path playerData = tempDir.resolve("playerdata");
        Files.createDirectories(playerData);
        Path file = playerData.resolve(playerId + ".yml");
        String corrupt = "artifact:\n  item-category: [unterminated\n";
        Files.writeString(file, corrupt, StandardCharsets.UTF_8);
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());

        assertThrows(PlayerStateLoadException.class, () -> store.loadArtifact(playerId));
        assertThrows(PlayerStateLoadException.class, () -> store.loadReputation(playerId));
        Artifact replacement = new Artifact(playerId, "wooden_sword");
        replacement.setArtifactSeed(5L);
        assertThrows(PlayerStateLoadException.class, () -> store.saveArtifact(playerId, replacement));
        store.flushPendingWrites();

        assertEquals(corrupt, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void jdbcSpeciesRegistryReadFailureThrowsInsteadOfReportingAnEmptyRegistry() {
        DatabaseManager database = new DatabaseManager("jdbc:sqlite:" + tempDir.resolve("broken.db"), null, null);
        JdbcPlayerStateStore store = new JdbcPlayerStateStore(database, plugin(), JdbcPlayerStateStore.Dialect.SQLITE);

        assertThrows(IllegalStateException.class, store::loadSpeciesSnapshot);
        assertThrows(IllegalStateException.class, () -> {
            store.saveSpeciesSnapshot(new obtuseloot.species.SpeciesRegistrySnapshot(java.util.Map.of(), java.util.Map.of()));
            store.drain();
        });
    }

    @Test
    void yamlUnreadableSpeciesRegistryThrowsAndIsNotOverwrittenByStartup() throws Exception {
        Path file = tempDir.resolve("species-registry.yml");
        String corrupt = "species:\n  s1: [unterminated\n";
        Files.writeString(file, corrupt, StandardCharsets.UTF_8);
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());

        assertThrows(IllegalStateException.class, store::loadSpeciesSnapshot);
        assertEquals(corrupt, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void yamlEmptySpeciesRegistryIsDamagedButASavedRegistryWithoutSpeciesIsNot() throws Exception {
        Path file = tempDir.resolve("species-registry.yml");
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
        store.saveSpeciesSnapshot(new obtuseloot.species.SpeciesRegistrySnapshot(java.util.Map.of(), java.util.Map.of()));
        assertTrue(store.loadSpeciesSnapshot().speciesById().isEmpty());
        store.drain();
        assertTrue(store.loadSpeciesSnapshot().speciesById().isEmpty(), "read back from the file");
        Files.writeString(file, "", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, store::loadSpeciesSnapshot);
        assertEquals("", Files.readString(file, StandardCharsets.UTF_8));
    }

    /** The log said only that some state was unreadable: not which file to restore, nor what is wrong with it. */
    @Test
    void anAbortedStartNamesTheDamagedFileAndLogsTheCause() throws Exception {
        for (String name : java.util.List.of("ecology-state.yml", "marks.txt", "niche-state.yml", "species-registry.yml")) {
            Path file = tempDir.resolve(name);
            Files.writeString(file, "parents: [unterminated\n", StandardCharsets.UTF_8);
            var logged = abortedStart("yaml");
            assertTrue(logged.getMessage().contains(name), logged.getMessage());
            assertEquals(name.endsWith(".txt") ? IllegalArgumentException.class : org.bukkit.configuration.InvalidConfigurationException.class, logged.getThrown().getCause().getClass());
            assertEquals("parents: [unterminated\n", Files.readString(file, StandardCharsets.UTF_8));
            Files.delete(file);
        }
        var sqlite = new SqlitePersistenceProvider(plugin(), tempDir.resolve("data/obtuseloot.db").toFile());
        sqlite.playerStateStore().saveNicheState("parents: [unterminated\n");
        sqlite.close();
        var logged = abortedStart("sqlite");
        assertTrue(logged.getMessage().contains("table ecology_state, record niches"), logged.getMessage());
    }

    private java.util.logging.LogRecord abortedStart(String backend) throws Exception {
        var records = new java.util.ArrayList<java.util.logging.LogRecord>();
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord record) { records.add(record); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        // JavaPlugin's constructor needs the server's class loader; the bootstrap needs only its folder and logger here.
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var plugin = (obtuseloot.ObtuseLoot) ((sun.misc.Unsafe) unsafeField.get(null)).allocateInstance(obtuseloot.ObtuseLoot.class);
        for (var entry : java.util.Map.of("dataFolder", tempDir.toFile(), "logger", logger).entrySet()) {
            var field = org.bukkit.plugin.java.JavaPlugin.class.getDeclaredField(entry.getKey());
            field.setAccessible(true);
            field.set(plugin, entry.getValue());
        }
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        config.set("storage.backend", backend);
        var context = new obtuseloot.bootstrap.BootstrapContext();
        context.register(obtuseloot.ObtuseLoot.class, plugin);
        context.register(org.bukkit.configuration.file.FileConfiguration.class, config);
        assertFalse(obtuseloot.bootstrap.PersistenceBootstrap.initialize(context));
        return records.stream().filter(record -> record.getMessage().contains("Startup aborted")).findFirst().orElseThrow();
    }

    @Test
    void yamlSpeciesRegistryRoundTripsAndMissingFileIsNoRecord() {
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
        assertNull(store.loadSpeciesSnapshot());
        var species = new obtuseloot.species.ArtifactSpecies("s1", "none", "lin-1", 1L, 0,
                java.util.Map.of("precision", 0.5D), java.util.Map.of());
        store.saveSpeciesSnapshot(new obtuseloot.species.SpeciesRegistrySnapshot(java.util.Map.of("s1", species),
                java.util.Map.of("lin-1", "s1")));
        store.drain(); // read it back from the file, not from what waits to be written
        var reloaded = store.loadSpeciesSnapshot();
        assertEquals(java.util.Set.of("s1"), reloaded.speciesById().keySet());
        assertEquals("s1", reloaded.lineageRoots().get("lin-1"));
    }

    @Test
    void yamlMissingFileIsNoRecord() throws Exception {
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());

        assertNull(store.loadArtifact(UUID.randomUUID()));
        assertNull(store.loadReputation(UUID.randomUUID()));
        store.flushPendingWrites();
        try (var files = Files.list(tempDir.resolve("playerdata"))) {
            assertEquals(0L, files.count(), "reading a missing player must not create a file");
        }
    }

    private Plugin plugin() {
        Logger logger = Logger.getLogger("PlayerStateStoreFailureTest");
        File dataFolder = tempDir.toFile();
        return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> dataFolder;
                    case "getLogger" -> logger;
                    case "getName" -> "ObtuseLootFailureTest";
                    case "isEnabled" -> true;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ObtuseLootFailureTestPlugin";
                    default -> method.getReturnType() == boolean.class ? false : null;
                });
    }
}
