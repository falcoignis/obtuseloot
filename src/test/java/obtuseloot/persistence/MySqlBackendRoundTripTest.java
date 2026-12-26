package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.species.ArtifactSpecies;
import obtuseloot.species.SpeciesRegistrySnapshot;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.File;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Runs the real schema and store against a MySQL server. Opt-in, because CI has no database:
 * {@code -Dobtuseloot.mysql.url=jdbc:mysql://127.0.0.1:3306/db -Dobtuseloot.mysql.user=... -Dobtuseloot.mysql.password=...}.
 * Use a throwaway database; the test writes rows into it.
 */
@EnabledIfSystemProperty(named = "obtuseloot.mysql.url", matches = "jdbc:mysql:.+")
class MySqlBackendRoundTripTest {

    @Test
    void schemaIsIdempotentAndEveryStoreRoundTrips() throws Exception {
        DatabaseManager database = new DatabaseManager(System.getProperty("obtuseloot.mysql.url"),
                System.getProperty("obtuseloot.mysql.user"), System.getProperty("obtuseloot.mysql.password"));
        for (int run = 0; run < 2; run++) { // the second run is a restart against an existing schema
            try (Connection connection = database.openConnection()) {
                new MySqlSchemaManager().ensureSchema(connection);
            }
        }
        MySqlPlayerStateStore store = new MySqlPlayerStateStore(database, plugin());

        UUID playerId = UUID.randomUUID();
        Artifact artifact = new Artifact(playerId, "elytra");
        artifact.setArtifactSeed(-7_000_000_000L); // signed seeds are valid
        store.saveArtifact(playerId, artifact);
        store.drain();
        Artifact loaded = store.loadArtifact(playerId);
        assertNotNull(loaded);
        assertEquals(-7_000_000_000L, loaded.getArtifactSeed());

        ArtifactReputation reputation = new ArtifactReputation();
        reputation.setPrecision(17);
        store.saveReputation(playerId, reputation);
        store.saveReputation(playerId, reputation); // upsert path
        store.drain();
        assertEquals(17, store.loadReputation(playerId).getPrecision());

        store.saveEcologyState("ecology-payload");
        store.drain();
        assertEquals("ecology-payload", store.loadEcologyState());

        store.saveMarks("marks 1 0\n");
        store.drain();
        assertEquals("marks 1 0\n", store.loadMarks());
        store.saveNicheState("first");
        store.saveNicheState("niche-payload");
        store.drain();
        assertEquals("niche-payload", store.loadNicheState());
        assertEquals("ecology-payload", store.loadEcologyState());

        assertNull(store.loadLineageState("line-" + playerId));
        store.saveLineageState("line-" + playerId, "lineage-payload");
        store.drain();
        assertEquals("lineage-payload", store.loadLineageState("line-" + playerId));

        ArtifactSpecies species = new ArtifactSpecies("species-" + playerId, null, "lineage-" + playerId,
                1L, 1, Map.of("precision", 0.5D), Map.of("chaos", 0.25D));
        store.saveSpeciesSnapshot(new SpeciesRegistrySnapshot(Map.of(species.speciesId(), species),
                Map.of("lineage-" + playerId, species.speciesId())));
        store.drain();
        SpeciesRegistrySnapshot reloaded = store.loadSpeciesSnapshot();
        assertNotNull(reloaded);
        assertEquals(species.speciesId(), reloaded.lineageRoots().get("lineage-" + playerId));
    }

    private static Plugin plugin() {
        Logger logger = Logger.getLogger("MySqlBackendRoundTripTest");
        File dataFolder = new File("target/mysql-test");
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> dataFolder;
                    case "getLogger" -> logger;
                    case "getName" -> "ObtuseLootMySqlTest";
                    case "isEnabled" -> true;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ObtuseLootMySqlTestPlugin";
                    default -> method.getReturnType() == boolean.class ? false
                            : method.getReturnType().isPrimitive() ? 0 : null;
                });
    }
}
