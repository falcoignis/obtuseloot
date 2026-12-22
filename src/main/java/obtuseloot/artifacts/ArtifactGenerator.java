package obtuseloot.artifacts;

import obtuseloot.names.ArtifactNameResolver;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ArtifactGenerator {
    private static final List<String> EQUIPMENT_ARCHETYPES = EquipmentArchetype.allIds();
    private static ArtifactSeedFactory seedFactory = new ArtifactSeedFactory();

    private ArtifactGenerator() {
    }

    public static void setSeedFactory(ArtifactSeedFactory factory) {
        seedFactory = factory;
    }

    public static Artifact generateFor(UUID ownerId) {
        long artifactSeed;
        do {
            artifactSeed = ThreadLocalRandom.current().nextLong();
        } while (artifactSeed == 0L); // 0 is the non-artifact sentinel
        Artifact artifact = new Artifact(ownerId, resolveCategory(artifactSeed));
        artifact.setArtifactSeed(artifactSeed);
        artifact.resetMutableState();
        seedFactory.applySeedProfile(artifact, artifactSeed);
        artifact.setNaming(ArtifactNameResolver.initialize(artifact));
        return artifact;
    }

    public static String resolveCategory(long artifactSeed) {
        Random random = new Random(artifactSeed ^ 0xC6BC279692B5C323L);
        return EQUIPMENT_ARCHETYPES.get(random.nextInt(EQUIPMENT_ARCHETYPES.size()));
    }
}
