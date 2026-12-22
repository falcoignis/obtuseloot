package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class YamlArtifactPersistenceValidationTest {

    @TempDir
    Path tempDir;

    @Test
    void loadArtifactRejectsInvalidPersistedCategoryBeforeReturningArtifact() throws IOException {
        UUID playerId = UUID.randomUUID();
        writePlayerFile(playerId, "generic");
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> store.loadArtifact(playerId));

        assertTrue(exception.getMessage().contains("artifact.item-category"));
    }

    @Test
    void loadArtifactRestoresValidPersistedElytra() throws IOException {
        UUID playerId = UUID.randomUUID();
        writePlayerFile(playerId, "elytra");
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());

        Artifact artifact = store.loadArtifact(playerId);

        assertNotNull(artifact);
        assertEquals("elytra", artifact.getItemCategory());
    }

    /** A player's file is written from one reused document, which kept the memories of the artifact that was reset. */
    @Test
    void anArtifactThatReplacesAnotherDoesNotInheritItsMemories() {
        UUID playerId = UUID.randomUUID();
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
        Artifact old = new Artifact(playerId, "diamond_sword");
        old.setArtifactSeed(12345L);
        old.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.FIRST_BOSS_KILL);
        store.saveArtifact(playerId, old);
        Artifact fresh = new Artifact(playerId, "diamond_sword");
        fresh.setArtifactSeed(54321L);
        fresh.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.FIRST_KILL);
        store.saveArtifact(playerId, fresh);
        store.flushPendingWrites();
        assertEquals(java.util.Map.of(obtuseloot.memory.ArtifactMemoryEvent.FIRST_KILL, 1),
                new YamlPlayerStateStore(plugin()).loadArtifact(playerId).getMemory().snapshot());
    }

    /** Turkish turns the i of first_kill into a dotted capital, which names no event. */
    @Test
    void memoriesAreReadBackWhateverLanguageTheServerRunsIn() {
        java.util.Locale before = java.util.Locale.getDefault();
        UUID playerId = UUID.randomUUID();
        try {
            for (String[] languages : new String[][]{{"en", "tr"}, {"tr", "en"}}) {
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(languages[0]));
                YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
                Artifact artifact = new Artifact(playerId, "diamond_sword");
                artifact.setArtifactSeed(12345L);
                artifact.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.FIRST_KILL);
                store.saveArtifact(playerId, artifact);
                store.flushPendingWrites();
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(languages[1]));
                assertEquals(java.util.Map.of(obtuseloot.memory.ArtifactMemoryEvent.FIRST_KILL, 1),
                        new YamlPlayerStateStore(plugin()).loadArtifact(playerId).getMemory().snapshot(), String.join(" to ", languages));
            }
        } finally {
            java.util.Locale.setDefault(before);
        }
    }

    @Test
    void reloadPreservesNameForSameArtifactIdentityDespiteMutableState() {
        UUID playerId = UUID.randomUUID();
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
        Artifact artifact = new Artifact(playerId, "diamond_sword");
        artifact.setArtifactSeed(12345L);
        artifact.setSeedPrecisionAffinity(0.9D);
        artifact.setSeedBrutalityAffinity(0.8D);
        artifact.setSeedChaosAffinity(0.1D);
        artifact.setSeedSurvivalAffinity(0.2D);
        artifact.setSeedMobilityAffinity(0.2D);
        artifact.setSeedConsistencyAffinity(0.7D);
        artifact.refreshNamingProjection();
        String originalName = artifact.getDisplayName();
        long originalNamingSeed = artifact.getNaming().getNamingSeed();

        artifact.setEvolutionPath("advanced");
        artifact.setAwakeningPath("storm");
        artifact.setConvergencePath("vanguard");
        artifact.setDriftAlignment("volatile");
        artifact.setTotalDrifts(6);
        artifact.addLoreHistory("history.1");
        artifact.addNotableEvent("event.1");
        artifact.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.FIRST_BOSS_KILL);
        store.saveArtifact(playerId, artifact);
        store.flushPendingWrites();

        YamlPlayerStateStore reloadedStore = new YamlPlayerStateStore(plugin());
        Artifact reloaded = reloadedStore.loadArtifact(playerId);

        assertNotNull(reloaded);
        assertEquals(originalName, reloaded.getDisplayName());
        assertEquals(originalNamingSeed, reloaded.getNaming().getNamingSeed());
    }


    @Test
    void yamlReloadPreservesAwakeningIdentityMetadataAndNamingForReplacementIdentity() {
        UUID playerId = UUID.randomUUID();
        YamlPlayerStateStore store = new YamlPlayerStateStore(plugin());
        Artifact artifact = new Artifact(playerId, "diamond_sword");
        artifact.setArtifactSeed(45678L);
        artifact.setSeedPrecisionAffinity(0.82D);
        artifact.setSeedBrutalityAffinity(0.91D);
        artifact.setSeedSurvivalAffinity(0.28D);
        artifact.setSeedMobilityAffinity(0.22D);
        artifact.setSeedChaosAffinity(0.31D);
        artifact.setSeedConsistencyAffinity(0.24D);
        artifact.setAwakeningPath("Executioner's Oath");
        artifact.setAwakeningVariantId("executioners-oath::reaper-edge::abcd1234");
        artifact.setAwakeningIdentityShape("reaper-edge");
        artifact.setAwakeningLineageTrace("lineage:predatory-vow:lineage-alpha:pressure=18");
        artifact.setAwakeningLoreTrace("lore:execution-chain:boss=2");
        artifact.setAwakeningContinuityTrace("owner-storage|memory-imprint|lineage-thread|bounded-history");
        artifact.setAwakeningExpressionTrace("execution|brutality|aggression");
        artifact.setAwakeningMemorySignature("pressure=7|agg=65|surv=10|disc=5|chaos=8|events=4");
        artifact.getAwakeningTraits().add("execution");
        artifact.getAwakeningBiasAdjustments().put("brutality", 1.6D);
        artifact.getAwakeningGainMultipliers().put("brutality", 2.0D);
        artifact.refreshNamingProjection();
        String originalName = artifact.getDisplayName();
        long originalNamingSeed = artifact.getNaming().getNamingSeed();

        store.saveArtifact(playerId, artifact);
        store.flushPendingWrites();

        YamlPlayerStateStore reloadedStore = new YamlPlayerStateStore(plugin());
        Artifact reloaded = reloadedStore.loadArtifact(playerId);

        assertNotNull(reloaded);
        assertEquals("Executioner's Oath", reloaded.getAwakeningPath());
        assertEquals("executioners-oath::reaper-edge::abcd1234", reloaded.getAwakeningVariantId());
        assertEquals("reaper-edge", reloaded.getAwakeningIdentityShape());
        assertEquals("lineage:predatory-vow:lineage-alpha:pressure=18", reloaded.getAwakeningLineageTrace());
        assertEquals("lore:execution-chain:boss=2", reloaded.getAwakeningLoreTrace());
        assertEquals("owner-storage|memory-imprint|lineage-thread|bounded-history", reloaded.getAwakeningContinuityTrace());
        assertEquals("execution|brutality|aggression", reloaded.getAwakeningExpressionTrace());
        assertEquals("pressure=7|agg=65|surv=10|disc=5|chaos=8|events=4", reloaded.getAwakeningMemorySignature());
        assertEquals(Set.of("execution"), reloaded.getAwakeningTraits());
        assertEquals(1.6D, reloaded.getAwakeningBiasAdjustments().get("brutality"));
        assertEquals(2.0D, reloaded.getAwakeningGainMultipliers().get("brutality"));
        assertEquals(originalName, reloaded.getDisplayName());
        assertEquals(originalNamingSeed, reloaded.getNaming().getNamingSeed());
    }

    private void writePlayerFile(UUID playerId, String itemCategory) throws IOException {
        Path playerDataDir = tempDir.resolve("playerdata");
        Files.createDirectories(playerDataDir);
        String yaml = """
                dataVersion: 3
                artifact:
                  owner-id: %s
                  item-category: %s
                  artifact-seed: 99
                  naming:
                    naming-seed: 99
                """.formatted(playerId, itemCategory);
        Files.writeString(playerDataDir.resolve(playerId + ".yml"), yaml);
    }

    private Plugin plugin() {
        Logger logger = Logger.getLogger("YamlArtifactPersistenceValidationTest");
        File dataFolder = tempDir.toFile();
        return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> dataFolder;
                    case "getLogger" -> logger;
                    case "getName" -> "ObtuseLootTest";
                    case "isEnabled" -> true;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ObtuseLootTestPlugin";
                    default -> defaultValue(method.getReturnType());
                });
    }

    private Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return '\0';
        }
        if (type == byte.class || type == short.class || type == int.class || type == long.class) {
            return 0;
        }
        if (type == float.class) {
            return 0F;
        }
        if (type == double.class) {
            return 0D;
        }
        return null;
    }
}
