package obtuseloot.analytics;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PersistentNovelNicheAnalyzerTest {
    private final PersistentNovelNicheAnalyzer analyzer = new PersistentNovelNicheAnalyzer();

    @Test
    void theNichesARunStartsWithAreNotNovel() {
        var start = Map.of("niche-1", 40, "niche-2", 35, "niche-3", 25);
        var result = analyzer.analyze(List.of(season(1, "old", start), season(2, "old", start), season(3, "old", start), season(4, "old", start)));
        assertEquals(List.of(0, 0, 0, 0), result.trend());
        assertTrue(result.bySeason().stream().allMatch(season -> season.novelCandidates() == 0));
    }

    @Test
    void aNovelNicheCountsOnlyWhileItIsOccupied() {
        var start = Map.of("niche-1", 100);
        var grown = Map.of("niche-1", 60, "niche-2", 40);
        var result = analyzer.analyze(List.of(season(1, "old", start), season(2, "new", grown), season(3, "new", grown), season(4, "new", grown),
                season(5, "new", start), season(6, "new", grown)));
        assertEquals(List.of(0, 0, 0, 1, 0, 1), result.trend());
        assertEquals(List.of(), result.retiredPersistentNiches());

        var extinct = analyzer.analyze(List.of(season(1, "old", start), season(2, "new", grown), season(3, "new", grown), season(4, "new", grown),
                season(5, "new", start)));
        assertEquals(0, extinct.currentPnnc());
        assertEquals(List.of("niche-2"), extinct.retiredPersistentNiches());
    }

    /** One label stands for every dimension of a niche's signature; the two labels used are far apart. */
    private static Map<String, Object> season(int season, String label, Map<String, Integer> occupancy) {
        Map<String, Object> snapshot = new HashMap<>(Map.of("season", season, "nicheOccupancy", occupancy));
        Map<String, Integer> species = new HashMap<>();
        occupancy.keySet().forEach(niche -> species.put(niche, 2));
        snapshot.put("speciesPerNiche", species);
        for (String dimension : List.of("triggers", "mechanics", "openGates", "lineages", "mutations", "branches")) {
            snapshot.put(dimension, Map.of(label, 1));
        }
        return snapshot;
    }
}
