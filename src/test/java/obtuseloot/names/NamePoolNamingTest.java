package obtuseloot.names;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NamePoolNamingTest {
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
