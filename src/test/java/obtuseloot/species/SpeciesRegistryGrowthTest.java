package obtuseloot.species;

import obtuseloot.artifacts.Artifact;
import obtuseloot.lineage.ArtifactLineage;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Every artifact in a chest starts a lineage with a root species; most of them are never used. */
class SpeciesRegistryGrowthTest {
    private final SpeciesRegistry registry = new SpeciesRegistry();

    private Artifact inLineage(String lineageId, long seed) {
        Artifact artifact = new Artifact(UUID.randomUUID(), "wooden_sword");
        artifact.setArtifactSeed(seed);
        registry.resolveSpecies(artifact, new ArtifactLineage(lineageId));
        return artifact;
    }

    @Test
    void unusedLootLeavesNothingToSave() {
        inLineage("used", 1L);
        registry.markSaved();
        for (int i = 0; i < 500; i++) inLineage("chest-" + i, 100L + i);
        assertTrue(registry.hasUnsavedChanges());

        assertEquals(500, registry.dropIdleRoots(Set.of("used")).size());
        assertEquals(Set.of("species-root-used"), registry.allSpecies().keySet());
        assertEquals(Set.of("used"), registry.snapshot().lineageRoots().keySet());
        assertFalse(registry.hasUnsavedChanges(), "the store already holds exactly this");
    }

    @Test
    void anItemUsedAgainLaterGetsTheSameSpeciesBack() {
        Artifact item = inLineage("stored-in-a-chest", 7L);
        String species = item.getSpeciesId();
        registry.dropIdleRoots(Set.of());
        assertNull(registry.byId(species));
        assertEquals(species, registry.resolveSpecies(item, new ArtifactLineage("stored-in-a-chest")).speciesId());
        assertEquals(species, item.getSpeciesId());
    }

    @Test
    void aLineageThatSplitKeepsItsWholeTree() {
        ArtifactLineage lineage = new ArtifactLineage("split");
        Artifact item = inLineage("split", 3L);
        ArtifactSpecies root = registry.byId(item.getSpeciesId());
        ArtifactSpecies child = registry.registerSplit(item, lineage, root, Map.of(), Map.of());
        registry.markSaved();

        assertEquals(Set.of(), registry.dropIdleRoots(Set.of()), "its item may only be out of play for now");
        assertEquals(Set.of(root.speciesId(), child.speciesId()), registry.allSpecies().keySet());
        assertFalse(registry.hasUnsavedChanges());
        assertSame(child, registry.resolveSpecies(item, lineage));
    }

    @Test
    void aRestoredRegistryIsAlreadySaved() {
        inLineage("one", 1L);
        SpeciesRegistry next = new SpeciesRegistry();
        next.restore(registry.snapshot());
        assertFalse(next.hasUnsavedChanges());
        next.dropIdleRoots(Set.of());
        assertTrue(next.hasUnsavedChanges(), "the store still holds what was dropped");
    }
}
