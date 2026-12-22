package obtuseloot.analytics;

import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.SeededAbilityResolver;
import obtuseloot.artifacts.Artifact;
import obtuseloot.dashboard.DashboardService;
import obtuseloot.lineage.LineageInfluenceResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.memory.ArtifactMemoryEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The dashboard shows counts of real items, and writing it touches none of them. */
class EcosystemBalanceDataTest {
    private final AbilityRegistry catalog = new AbilityRegistry().implementedOnly();

    @TempDir
    Path folder;

    @Test
    void countsTheAbilitiesItemsCarry() throws Exception {
        var resolver = new SeededAbilityResolver(catalog, new ArtifactMemoryEngine(), null, new LineageRegistry(),
                new LineageInfluenceResolver(), null);
        List<Artifact> items = new ArrayList<>();
        int abilities = 0;
        for (long seed = 1; seed <= 12; seed++) {
            var item = new Artifact(new UUID(7L, seed), "diamond_sword");
            item.setArtifactSeed(seed);
            item.setLatentLineage(seed <= 9 ? "line" : "other-line");
            abilities += resolver.resolve(item, item.getItemReputation()).abilities().size();
            items.add(item);
        }
        var unseen = new Artifact(new UUID(7L, 99L), "diamond_sword");
        unseen.setArtifactSeed(99L);
        items.add(unseen);

        var data = EcosystemBalanceData.of(items, catalog);
        assertTrue(abilities >= 12);
        for (Map<String, Integer> counts : List.of(data.families(), data.branches(), data.triggers(), data.mechanics())) {
            assertEquals(abilities, counts.values().stream().mapToInt(Integer::intValue).sum(), counts.toString());
        }
        assertEquals(Map.of("line", 9, "other-line", 3), data.lineages());
        assertNull(unseen.getAbilities(), "a report never chooses abilities for an item");

        Path file = folder.resolve("ecosystem-balance-data.json");
        data.write(file);
        var service = new DashboardService(folder);
        var metrics = service.calculateMetrics();
        int top = data.families().values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        assertEquals(top / (double) abilities, metrics.dominanceIndex(), 1.0E-9);
        assertEquals(0.75D * 0.75D + 0.25D * 0.25D, metrics.lineageConcentration(), 1.0E-9);
        assertTrue(Files.exists(service.regenerateDashboard()));
    }

    @Test
    void anEmptyServerStillGetsADashboard() throws Exception {
        EcosystemBalanceData.of(List.of(), catalog).write(folder.resolve("ecosystem-balance-data.json"));
        var service = new DashboardService(folder);
        String page = Files.readString(service.regenerateDashboard());
        assertFalse(page.contains("0.0000"), "nothing was counted, so there are no zeros to report");
    }
}
