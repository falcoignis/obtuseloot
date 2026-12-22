package obtuseloot.species;

import obtuseloot.artifacts.Artifact;
import obtuseloot.lineage.ArtifactLineage;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SpeciesRegistry {
    private final Map<String, ArtifactSpecies> speciesById = new LinkedHashMap<>();
    private final Map<String, String> lineageRoots = new LinkedHashMap<>();
    /** The species in the store. A species never changes once made, so comparing the ids is enough. */
    private Set<String> saved = Set.of();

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
        return !saved.equals(speciesById.keySet());
    }

    public void markSaved() {
        saved = Set.copyOf(speciesById.keySet());
    }

    /**
     * Forgets the root species of lineages that never split and have no item in play, and returns their ids. Every
     * artifact found in a chest starts a lineage, and most are never used, so keeping them all would grow for good.
     * A root's id follows from its lineage: an item used again later gets the same one back.
     */
    public Set<String> dropIdleRoots(Set<String> lineagesInPlay) {
        Set<String> needed = new HashSet<>();
        for (ArtifactSpecies species : speciesById.values()) {
            if (!species.speciesId().equals(lineageRoots.get(species.originLineageId()))) {
                needed.add(species.parentSpeciesId());
                needed.add(lineageRoots.get(species.originLineageId()));
            }
        }
        Set<String> dropped = new HashSet<>();
        lineageRoots.entrySet().removeIf(root -> {
            if (lineagesInPlay.contains(root.getKey()) || needed.contains(root.getValue())) {
                return false;
            }
            speciesById.remove(root.getValue());
            return dropped.add(root.getValue());
        });
        return dropped;
    }

    public void restore(SpeciesRegistrySnapshot snapshot) {
        speciesById.clear();
        lineageRoots.clear();
        if (snapshot != null) {
            speciesById.putAll(snapshot.speciesById());
            lineageRoots.putAll(snapshot.lineageRoots());
        }
        markSaved();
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
        }
    }
}
