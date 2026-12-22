package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactSeedFactory;
import obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine;
import obtuseloot.evolution.AdaptiveSupportAllocation;
import obtuseloot.evolution.ArtifactFitnessEvaluator;
import obtuseloot.evolution.ArtifactUsageTracker;
import obtuseloot.evolution.ExperienceEvolutionEngine;
import obtuseloot.lineage.LineageInfluenceResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.memory.ArtifactMemoryEngine;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AbilityChoiceRecordingTest {
    /** Every allocation is written to telemetry, so one choice must not ask again for each ability it scores. */
    @Test
    void choosingAbilitiesAllocatesSupportOnce() {
        AtomicInteger allocations = new AtomicInteger();
        var ecosystem = new ArtifactEcosystemSelfBalancingEngine();
        var experience = new ExperienceEvolutionEngine(new ArtifactUsageTracker(), new ArtifactFitnessEvaluator(), ecosystem.pressureEngine()) {
            @Override
            public AdaptiveSupportAllocation adaptiveSupportFor(long seed, String lineageId, LineageRegistry lineages) {
                allocations.incrementAndGet();
                return super.adaptiveSupportFor(seed, lineageId, lineages);
            }
        };
        var generator = new ProceduralAbilityGenerator(new AbilityRegistry(), ecosystem, new LineageRegistry(),
                new LineageInfluenceResolver(), experience, true, ScoringMode.PROJECTION_WITH_CACHE, new AbilityDiversityIndex());
        Artifact artifact = new Artifact(new UUID(0, 1), "wooden_sword");
        artifact.setArtifactSeed(42L);
        new ArtifactSeedFactory().applySeedProfile(artifact, 42L);

        assertFalse(generator.generate(artifact, 3, new ArtifactMemoryEngine().profile(artifact)).abilities().isEmpty());

        assertEquals(1, allocations.get());
    }
}
