package obtuseloot.species;

import obtuseloot.artifacts.Artifact;
import obtuseloot.lineage.ArtifactLineage;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SpeciesRegistry {
    private final Map<String, ArtifactSpecies> speciesById = new LinkedHashMap<>();
    private final Map<String, String> lineageRoots = new LinkedHashMap<>();
    private boolean changed;

    public ArtifactSpecies resolveSpecies(Artifact artifact, ArtifactLineage lineage) {
        String speciesId = artifact.getSpeciesId();
        if (speciesId != null && !speciesId.isBlank() && speciesById.containsKey(speciesId)) {
            return speciesById.get(speciesId);
        }

        String lineageId = lineage.lineageId();
        String rootId = lineageRoots.computeIfAbsent(lineageId, l -> "species-root-" + lineageId);
        ArtifactSpecies root = speciesById.computeIfAbsent(rootId, id -> new ArtifactSpecies(
                id,
                "none",
                lineageId,
                System.currentTimeMillis(),
                lineage.generationIndex(),
                Map.of("compatibility", 0.0D),
                Map.of("gateAffinity", 0.5D, "branchBias", 0.5D, "environmentBias", 0.5D)
        ));
        changed = true;
        artifact.setSpeciesId(root.speciesId());
        artifact.setParentSpeciesId(root.parentSpeciesId());
        return root;
    }

    public ArtifactSpecies registerSplit(Artifact artifact,
                                         ArtifactLineage lineage,
                                         ArtifactSpecies parent,
                                         Map<String, Double> divergenceSnapshot,
                                         Map<String, Double> tendencyProfile) {
        String speciesId = "species-" + UUID.nameUUIDFromBytes((lineage.lineageId() + ":" + artifact.getArtifactSeed() + ":" + lineage.generationIndex()).getBytes());
        ArtifactSpecies species = new ArtifactSpecies(
                speciesId,
                parent.speciesId(),
                lineage.lineageId(),
                System.currentTimeMillis(),
                lineage.generationIndex(),
                divergenceSnapshot,
                tendencyProfile);
        speciesById.put(speciesId, species);
        changed = true;
        artifact.setSpeciesId(speciesId);
        artifact.setParentSpeciesId(parent.speciesId());
        return species;
    }

    public ArtifactSpecies byId(String speciesId) {
        return speciesById.get(speciesId);
    }

    public Map<String, ArtifactSpecies> allSpecies() {
        return Map.copyOf(speciesById);
    }

    public SpeciesRegistrySnapshot snapshot() {
        return new SpeciesRegistrySnapshot(speciesById, lineageRoots);
    }

    /** Whether species were added or retired since the last {@link #markSaved()} or {@link #restore}. */
    public boolean hasUnsavedChanges() {
        return changed;
    }

    public void markSaved() {
        changed = false;
    }

    public void restore(SpeciesRegistrySnapshot snapshot) {
        changed = false;
        speciesById.clear();
        lineageRoots.clear();
        if (snapshot == null) {
            return;
        }
        speciesById.putAll(snapshot.speciesById());
        lineageRoots.putAll(snapshot.lineageRoots());
    }

    public void retireSpecies(Set<String> retiredSpeciesIds) {
        if (retiredSpeciesIds == null || retiredSpeciesIds.isEmpty()) {
            return;
        }
        Set<String> protectedRoots = new LinkedHashSet<>(lineageRoots.values());
        for (String speciesId : retiredSpeciesIds) {
            if (speciesId == null || speciesId.isBlank() || protectedRoots.contains(speciesId)) {
                continue;
            }
            speciesById.remove(speciesId);
            changed = true;
        }
    }
}
