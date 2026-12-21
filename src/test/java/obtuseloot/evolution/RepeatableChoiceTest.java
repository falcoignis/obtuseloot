package obtuseloot.evolution;

import obtuseloot.artifacts.Artifact;
import obtuseloot.drift.DriftEngine;
import obtuseloot.drift.DriftProfile;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.reputation.ArtifactReputation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Choices that used to follow the iteration order of immutable collections, which changes with every JVM start. */
class RepeatableChoiceTest {
    private final UUID owner = new UUID(7L, 9L);

    @Test
    void theHighestScoreWinsAndTiesFollowTheItemSeed() {
        Map<String, Double> scores = new LinkedHashMap<>();
        scores.put("a", 1.0D);
        scores.put("b", 3.0D);
        scores.put("c", 3.0D);
        assertEquals("b", HighestScore.of(scores, 4L));
        assertEquals("c", HighestScore.of(scores, 5L));
        assertEquals("c", HighestScore.of(scores, -1L));
        scores.put("a", 9.0D);
        assertEquals("a", HighestScore.of(scores, 5L));
    }

    @Test
    void tiedReputationDoesNotSendEveryItemToOneDriftProfile() {
        var engine = new DriftEngine(null);
        Set<DriftProfile> profiles = new HashSet<>();
        for (long seed = 1; seed <= 10; seed++) {
            var profile = engine.resolveProfile(item(seed), new ArtifactReputation());
            assertEquals(profile, engine.resolveProfile(item(seed), new ArtifactReputation()));
            profiles.add(profile);
        }
        assertEquals(5, profiles.size());
    }

    @Test
    void decodedUtilityHistoryKeepsASortedOrder() {
        String signal = ",1.0,0.5,0.1,0.0,0.0,4,2.0,3,0.7";
        var rollup = UtilityHistoryRollup.parse("v1|vu=3.0|ud=0.5|mr=0.7|nr=0.1|be=0.5|at=12|signals="
                + "TRAIL_SENSE@ON_WORLD_SCAN" + signal + ";" + "FORAGER_MEMORY@ON_BLOCK_HARVEST" + signal + ";"
                + "PULSE@ON_HIT" + signal);
        assertEquals(List.of("FORAGER_MEMORY@ON_BLOCK_HARVEST", "PULSE@ON_HIT", "TRAIL_SENSE@ON_WORLD_SCAN"),
                List.copyOf(rollup.signalByMechanicTrigger().keySet()));
    }

    @Test
    void wildLineagesOfDifferentItemsNeverShareAnId() {
        var registry = new LineageRegistry();
        int wild = 0;
        for (long low = 1; low <= 40; low++) {
            // Equal in the low sixteen bits, which used to be the whole id.
            var first = registry.assignLineage(item(low));
            var second = registry.assignLineage(item(low | 1L << 40));
            assertNotEquals(first.lineageId(), second.lineageId());
            if (first.lineageId().startsWith("wild-")) wild++;
        }
        assertTrue(wild > 0, "The seeds must cover the wild branch");
    }

    private Artifact item(long seed) {
        var item = new Artifact(owner, "diamond_sword");
        item.setArtifactSeed(seed);
        item.setLatentLineage("unassigned");
        return item;
    }
}
