package obtuseloot.significance;

import obtuseloot.artifacts.Artifact;
import obtuseloot.evolution.MechanicUtilitySignal;
import obtuseloot.evolution.UtilityHistoryRollup;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ArtifactSignificanceResolverTest {
    private final ArtifactSignificanceResolver resolver = new ArtifactSignificanceResolver();

    @Test
    void significanceProfileSeparatesLineageStateDistinctnessAndAge() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_sword");
        artifact.setLatentLineage("lineage-ember");
        artifact.setSpeciesId("ember_guard_species");
        artifact.setAwakeningLineageTrace("lineage:ember-vow:pressure=6");
        artifact.setAwakeningExpressionTrace("ember arc");
        artifact.setAwakeningPath("ember");
        artifact.getAwakeningTraits().add("flare");
        artifact.getAwakeningTraits().add("guard");
        artifact.getNotableEvents().add("Held the bridge");
        artifact.setPersistenceOriginTimestamp(System.currentTimeMillis() - (3L * 24L * 60L * 60L * 1000L));
        artifact.setIdentityBirthTimestamp(System.currentTimeMillis() - (3L * 24L * 60L * 60L * 1000L));

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertTrue(profile.lineage().contains("Ember"));
        assertTrue(profile.lineage().endsWith(" line"));
        assertEquals("Ember Arc close blade", profile.functionalIdentity());
        assertEquals("awakened", profile.state());
        assertEquals("open field trait-marked", profile.distinctness());
        assertEquals("carried 3d", profile.age());
        assertTrue(profile.format().contains("— awakened, open field trait-marked, carried 3d"));
    }

    /** Seen on a real server: the same item read "guarding" before a restart and "swift" after it. */
    @Test
    void equalAffinitiesAlwaysGiveTheSameWord() {
        assertEquals("keen close blade", resolver.resolve(new Artifact(UUID.randomUUID(), "diamond_sword")).functionalIdentity());
    }

    /** A hoe that replants crops well is no veteran of battles. */
    @Test
    void usefulWorkIsNotCalledBattle() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_hoe");
        artifact.setLastUtilityHistory(new UtilityHistoryRollup(4.0D, 1.0D, 0.9D, 0.1D, 1.0D, 5,
                Map.of("HARVEST_RELAY@ON_BLOCK_HARVEST", new MechanicUtilitySignal("HARVEST_RELAY@ON_BLOCK_HARVEST", 4.0D, 1.0D, 0.9D, 0, 0, 0, 5, 5, 2))).encode());
        assertEquals("well-used", resolver.resolve(artifact).state());
        for (int i = 0; i < 8; i++) artifact.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.PRECISION_STREAK);
        assertEquals("battle-marked", resolver.resolve(artifact).state());
    }

    @Test
    void aLineageTraceKeepsItsWordsButNotTheGeneratedId() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_sword");
        artifact.setLatentLineage("common");
        artifact.setSpeciesId("species-root-common");
        assertEquals("Keen Blade Line", resolver.resolve(artifact).lineage());
        artifact.setSpeciesId("species-root-lineage-aabbccdd-face-3dad-beef-abcdefabcdef");
        assertEquals("Keen Blade Line", resolver.resolve(artifact).lineage());
        artifact.setAwakeningLineageTrace("lineage:predatory-vow:lineage-aabbccdd-face-3dad-beef-abcdefabcdef:pressure=12");
        assertEquals("Predatory Vow line", resolver.resolve(artifact).lineage());
    }

    @Test
    void distinctnessUsesBehavioralFitInsteadOfSignalCountLadder() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "elytra");
        artifact.setLatentLineage("skyline");
        artifact.setLastUtilityHistory(new UtilityHistoryRollup(
                0.72D,
                0.41D,
                0.78D,
                0.08D,
                0.64D,
                9L,
                Map.of(
                        "ECOLOGICAL_PATHING@ON_CHUNK_ENTER", signal("ECOLOGICAL_PATHING@ON_CHUNK_ENTER", 0.62D, 0.48D, 9L, 7L),
                        "SENSE_PING@ON_WORLD_SCAN", signal("SENSE_PING@ON_WORLD_SCAN", 0.51D, 0.35D, 7L, 4L),
                        "GLIDE_VECTOR@ON_JUMP", signal("GLIDE_VECTOR@ON_JUMP", 0.57D, 0.31D, 8L, 4L),
                        "DASH_BURST@ON_SPRINT", signal("DASH_BURST@ON_SPRINT", 0.46D, 0.28D, 6L, 3L)
                )).encode());

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertEquals("open field broad fit", profile.distinctness());
        assertFalse(profile.distinctness().contains("signal"));
        assertFalse(profile.distinctness().matches(".*\\b[1-9]\\b.*"));
    }

    @Test
    void ageReflectsIdentityReplacementWhilePreservingContinuityAge() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_axe");
        long now = System.currentTimeMillis();
        artifact.setPersistenceOriginTimestamp(now - (5L * 24L * 60L * 60L * 1000L));
        artifact.setIdentityBirthTimestamp(now - 10_000L);
        artifact.setConvergencePath("braid");
        artifact.setConvergenceVariantId("braid-1");
        artifact.setConvergenceIdentityShape("woven cleaver");
        artifact.setConvergenceExpressionTrace("woven breach");

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertEquals("converged", profile.state());
        assertEquals("newly shaped, carried 5d", profile.age());
        assertEquals("open field unproven fit", profile.distinctness());
    }

    @Test
    void distinctnessAndAgeStayStableAcrossPersistenceReloadData() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_boots");
        long now = System.currentTimeMillis();
        artifact.setPersistenceOriginTimestamp(now - (26L * 60L * 60L * 1000L));
        artifact.setIdentityBirthTimestamp(now - (26L * 60L * 60L * 1000L));
        artifact.getNotableEvents().add("Crossed the salt flats");
        artifact.getNotableEvents().add("Returned to camp");
        artifact.setSpeciesId("sand_strider_species");

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertEquals("open field story-marked", profile.distinctness());
        assertEquals("carried 26h", profile.age());
    }

    @Test
    void significanceProfileSanitizesTraceResidueInsteadOfLeakingSystemTokens() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_sword");
        artifact.setAwakeningLineageTrace("lineage:ember-vow:pressure=6");
        artifact.setConvergenceLineageTrace("artifact-convergence:aa44bb:debug-path");
        artifact.setAwakeningExpressionTrace("lore:execution-chain:boss=2");

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);
        String formatted = profile.format().toLowerCase();

        assertTrue(profile.lineage().toLowerCase().contains("ember"));
        assertFalse(formatted.contains("pressure"));
        assertFalse(formatted.contains("debug"));
        assertFalse(formatted.contains("aa44bb"));
        assertFalse(formatted.contains("boss"));
        assertFalse(formatted.contains("chain"));
    }


    @Test
    void significanceFallbacksStayGroundedWhenLineageAndExpressionAreThin() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_sword");
        artifact.setLatentLineage("");
        artifact.setAwakeningLineageTrace("debug:trace=aa44bb");
        artifact.setConvergenceLineageTrace("artifact-path:bb55cc");
        artifact.setAwakeningExpressionTrace("trace=debug");
        artifact.setConvergenceExpressionTrace("boss=2");
        artifact.setAwakeningIdentityShape("none");
        artifact.setConvergenceIdentityShape("none");
        artifact.setSeedPrecisionAffinity(0.82D);

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertEquals("Keen Blade Line", profile.lineage());
        assertEquals("keen close blade", profile.functionalIdentity());
        assertFalse(profile.format().contains("Formed"));
        assertFalse(profile.format().contains("Common line"));
    }

    @Test
    void consistencyDominantFallbackUsesRoleGroundedIdentityWords() {
        Artifact artifact = new Artifact(UUID.randomUUID(), "diamond_boots");
        artifact.setLatentLineage("");
        artifact.setAwakeningLineageTrace("debug:trace=aa44bb");
        artifact.setConvergenceLineageTrace("artifact-path:bb55cc");
        artifact.setAwakeningExpressionTrace("trace=debug");
        artifact.setConvergenceExpressionTrace("boss=2");
        artifact.setAwakeningIdentityShape("none");
        artifact.setConvergenceIdentityShape("none");
        artifact.setSeedPrecisionAffinity(0.12D);
        artifact.setSeedBrutalityAffinity(0.08D);
        artifact.setSeedSurvivalAffinity(0.21D);
        artifact.setSeedMobilityAffinity(0.18D);
        artifact.setSeedChaosAffinity(0.05D);
        artifact.setSeedConsistencyAffinity(0.91D);

        ArtifactSignificanceProfile profile = resolver.resolve(artifact);

        assertEquals("sure-footed path boots", profile.functionalIdentity());
        assertFalse(profile.format().contains("steady path boots"));
    }

    private static MechanicUtilitySignal signal(String key, double validatedUtility, double utilityDensity, long attempts, long meaningful) {
        return new MechanicUtilitySignal(key, validatedUtility, utilityDensity, 0.5D, 0.1D, 0.05D, 0.02D, attempts, meaningful, 0.5D);
    }
}
