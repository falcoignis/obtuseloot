package obtuseloot.names;

import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NamePoolNamingTest {
    private static final List<String> STATE = List.of("prefixes", "suffixes", "namesDirectory");
    private final List<Object> saved = new java.util.ArrayList<>();
    @TempDir Path folder;

    @BeforeEach void rememberPools() throws Exception {
        for (String name : STATE) saved.add(field(name).get(null));
    }

    @AfterEach void restorePools() throws Exception {
        for (int i = 0; i < STATE.size(); i++) field(STATE.get(i)).set(null, saved.get(i));
    }

    private static java.lang.reflect.Field field(String name) throws Exception {
        var field = NamePoolManager.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** The add command used to write the built-in list over a file the operator had saved in another encoding. */
    @Test void aPoolFileThatCannotBeReadKeepsTheNamesInUseAndIsNeverWrittenOver() throws Exception {
        Path file = Files.createDirectories(folder.resolve("names")).resolve("prefixes.txt");
        Files.writeString(file, "Gilded\nAmber\n");
        NamePoolManager.initialize(plugin());
        assertEquals(List.of("Gilded", "Amber"), NamePoolManager.prefixes());

        byte[] windowsText = "Gilded\nAmber\nDor\u00e9\n".getBytes(StandardCharsets.ISO_8859_1);
        Files.write(file, windowsText);
        NamePoolManager.initialize(plugin());
        assertEquals(List.of("Gilded", "Amber"), NamePoolManager.prefixes());
        for (var edit : List.<org.junit.jupiter.api.function.Executable>of(
                () -> NamePoolManager.addName("prefixes", "Frost"), () -> NamePoolManager.removeName("prefixes", "Gilded"))) {
            var refusal = assertThrows(IOException.class, edit);
            assertTrue(refusal.getMessage().contains("names/prefixes.txt"), refusal.getMessage());
        }
        assertArrayEquals(windowsText, Files.readAllBytes(file));
        assertEquals(List.of("Gilded", "Amber"), NamePoolManager.prefixes());
        assertTrue(NamePoolManager.addName("suffixes", "of the Test Bench"), "the other pool still works");
    }

    @Test void nameEditsKeepWhatTheOperatorWroteAndLastUntilTheNextStart() throws Exception {
        NamePoolManager.initialize(plugin());
        Path file = folder.resolve("names").resolve("suffixes.txt");
        Files.writeString(file, "of Dawn\nof Dusk\n"); // edited by hand, without a reload
        assertTrue(NamePoolManager.addName("suffixes", "of Noon"));
        assertFalse(NamePoolManager.addName("suffixes", "OF NOON"));
        assertTrue(NamePoolManager.removeName("suffixes", "of dawn"));
        assertEquals(List.of("of Dusk", "of Noon"), Files.readAllLines(file));
        restorePools();
        NamePoolManager.initialize(plugin());
        assertEquals(List.of("of Dusk", "of Noon"), NamePoolManager.suffixes());
        try (var files = Files.list(folder.resolve("names"))) {
            assertEquals(java.util.Set.of("prefixes.txt", "suffixes.txt"),
                    files.map(path -> path.getFileName().toString()).collect(java.util.stream.Collectors.toSet()));
        }
    }

    private Plugin plugin() {
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> folder.toFile();
                    case "getLogger" -> Logger.getLogger("NamePoolNamingTest");
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test void operatorPoolReplacementInvalidatesCachedNameParts() throws Exception {
        var prefixes = NamePoolManager.class.getDeclaredField("prefixes");
        var suffixes = NamePoolManager.class.getDeclaredField("suffixes");
        prefixes.setAccessible(true);
        suffixes.setAccessible(true);
        Object oldPrefixes = prefixes.get(null), oldSuffixes = suffixes.get(null);
        try {
            prefixes.set(null, List.of("Amber"));
            suffixes.set(null, List.of("of Dawn"));
            assertEquals("Amber Blade of Dawn", ArtifactNameGenerator.generateFromSeed(-19L, "iron_sword"));
            prefixes.set(null, List.of("Frost"));
            suffixes.set(null, List.of("of Dusk"));
            assertEquals("Frost Blade of Dusk", ArtifactNameGenerator.generateFromSeed(-19L, "iron_sword"));
        } finally {
            prefixes.set(null, oldPrefixes);
            suffixes.set(null, oldSuffixes);
        }
    }

    @Test void longPoolEntriesAreOmittedWholeInsteadOfTruncatedIntoAnotherName() throws Exception {
        var prefixes = NamePoolManager.class.getDeclaredField("prefixes");
        var suffixes = NamePoolManager.class.getDeclaredField("suffixes");
        prefixes.setAccessible(true);
        suffixes.setAccessible(true);
        Object oldPrefixes = prefixes.get(null), oldSuffixes = suffixes.get(null);
        try {
            prefixes.set(null, List.of("A".repeat(49), "Amber"));
            suffixes.set(null, List.of("of the Very Long Unfinished Phrase", "of Dawn"));
            assertEquals("Amber Blade of Dawn", ArtifactNameGenerator.generateFromSeed(-19L, "iron_sword"));
        } finally {
            prefixes.set(null, oldPrefixes);
            suffixes.set(null, oldSuffixes);
        }
    }

    @Test
    void thePoolsHoldNoEntryTwiceAndNoneTheOwnerDropped() {
        for (java.util.List<String> pool : java.util.List.of(Prefixes.get(), Suffixes.get())) {
            var seen = new java.util.HashSet<String>();
            for (String entry : pool) {
                assertTrue(seen.add(entry.toLowerCase(java.util.Locale.ROOT)), entry + " is listed twice");
                assertFalse(entry.matches("(?i).*(xenophob|xenocide|genocide|killing fields).*"), entry + " was dropped by the owner");
            }
        }
    }

    /** Names were saved but composed again on every load, so adding one pool entry renamed every artifact on a server. */
    @Test
    void anArtifactKeepsItsNameWhenThePoolsChange() {
        var artifact = new obtuseloot.artifacts.Artifact(java.util.UUID.randomUUID(), "diamond_boots");
        artifact.setArtifactStorageKey(obtuseloot.artifacts.ArtifactStorageKeys.create());
        new obtuseloot.artifacts.ArtifactSeedFactory().applySeedProfile(artifact, 7919L);
        artifact.setNaming(ArtifactNameResolver.initialize(artifact));
        artifact.setDisplayName("Kelpie Boots of an Older Pool");
        ArtifactNameResolver.refresh(artifact, artifact.getNaming());
        assertEquals("Kelpie Boots of an Older Pool", artifact.getDisplayName());
        var loaded = obtuseloot.persistence.ArtifactProfileCodec.decode(artifact.getArtifactStorageKey(),
                obtuseloot.persistence.ArtifactProfileCodec.encode(artifact));
        assertEquals("Kelpie Boots of an Older Pool", loaded.getDisplayName());
        // A new identity still gets a new name.
        loaded.setNaming(ArtifactNameResolver.initialize(loaded));
        assertNotEquals("Kelpie Boots of an Older Pool", loaded.getDisplayName());
    }
}
