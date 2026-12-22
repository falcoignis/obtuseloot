package obtuseloot.dashboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import obtuseloot.analytics.EcosystemBalanceData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class DashboardReportingTruthTest {

    @TempDir
    Path temp;

    @Test
    void metricsExposeLabeledDataSources() throws Exception {
        seedAnalytics(temp);
        DashboardService service = new DashboardService(temp);

        DashboardMetrics metrics = service.calculateMetrics();

        assertFalse(metrics.dataSources().isEmpty());
        assertTrue(metrics.dataSources().stream().anyMatch(d -> d.id().equals("ecosystem-balance")
                && d.sourceKind() == DashboardDataSourceDescriptor.DashboardSourceKind.ITEM_COUNTS
                && d.authoritative()));
        assertTrue(metrics.dataSources().stream().anyMatch(d -> d.id().equals("ecology-diagnostic")
                && d.authoritative()));
    }

    @Test
    void regenerateDashboardWritesSourceMetadataCompanion() throws Exception {
        seedAnalytics(temp);
        DashboardService service = new DashboardService(temp);

        Path dashboard = service.regenerateDashboard();
        Path metadataPath = dashboard.resolveSibling(dashboard.getFileName() + ".meta.json");

        assertTrue(Files.exists(dashboard));
        assertTrue(Files.exists(metadataPath));
        String meta = Files.readString(metadataPath);
        assertTrue(meta.contains("\"reportType\": \"runtime-dashboard\""));
        assertTrue(meta.contains("\"id\":\"ecosystem-balance\""));
        assertTrue(meta.contains("\"sourceKind\":\"ITEM_COUNTS\""));
        assertTrue(meta.contains("\"authoritative\":true"));
    }

    /** A tile was missing once, and every value after it stood under its neighbor's heading. */
    @Test
    void everyHeadingHoldsItsOwnValue() throws Exception {
        seedAnalytics(temp);
        String html = Files.readString(new DashboardService(temp).regenerateDashboard());

        assertEquals(new LinkedHashMap<>(Map.ofEntries(
                Map.entry("Dominance Index", "0.6667"),
                Map.entry("Branch Entropy", "0.6730"),
                Map.entry("Trait Variance", "1.0000"),
                Map.entry("Lineage Concentration", "0.6250"),
                Map.entry("Effective Niches (END)", "5.0000"),
                Map.entry("Temporal Niche Turnover (TNT)", "0.3000"),
                Map.entry("Novel Strategy Emergence Rate (NSER)", "0.2000"),
                Map.entry("Persistent Novel Niches (PNNC)", "2"),
                Map.entry("Diagnostic Status Light", "<span class=\"badge green\">HEALTHY_MULTI_ATTRACTOR</span>"),
                Map.entry("Ecosystem Status", "<span class=\"badge green\">HEALTHY_ECOSYSTEM</span>"))), tiles(html));

        Map<String, String> panels = panels(html);
        assertEquals(8, panels.size(), panels.keySet().toString());
        assertEquals("vanguard: 4\nharbinger: 2\n", panels.get("Ability Families, Most Common First"));
        assertEquals("../visualizations/trait-interaction-heatmap.png", panels.get("Trait Interaction Heatmap"));
        assertEquals("ON_HIT: 5\nPULSE: 3\n", panels.get("Ability Triggers and Mechanics"));
        assertEquals("line-a: 3\nline-b: 1\n", panels.get("Items per Lineage"));
        assertTrue(panels.get("Ecosystem Health Gauge").contains("END_artifacts=5.0000"));
        assertTrue(panels.get("Ecology Diagnostic (END+TNT+NSER+PNNC)").contains("state=HEALTHY_MULTI_ATTRACTOR"));
        assertFalse(html.contains("%s"));

        String season = Files.readString(new DashboardService(temp).generateSeasonDashboard(2));
        assertEquals("../visualizations/seasons/season-2/trait-interaction-heatmap.png", panels(season).get("Trait Interaction Heatmap"));
    }

    /** Only the offline simulator writes the gauge files, so a server showed zeros and a red STAGNANT_ATTRACTOR. */
    @Test
    void aServerSaysWhatItDoesNotMeasure() throws Exception {
        report(Map.of("mobility", 4, "survival", 2), 6, 4);
        DashboardService service = new DashboardService(temp);
        String html = Files.readString(service.regenerateDashboard());

        Map<String, String> tiles = tiles(html);
        for (String heading : List.of("Effective Niches (END)", "Temporal Niche Turnover (TNT)", "Novel Strategy Emergence Rate (NSER)",
                "Persistent Novel Niches (PNNC)", "Diagnostic Status Light", "Ecosystem Status")) {
            assertEquals("Not measured", tiles.get(heading), heading);
        }
        Map<String, String> panels = panels(html);
        for (String heading : List.of("Species & Niche Health", "Co-Evolution Context", "Ecosystem Health Gauge",
                "Ecology Diagnostic (END+TNT+NSER+PNNC)")) {
            assertEquals("Not measured on a live server. Only a finished offline simulation writes these values.", panels.get(heading), heading);
        }
        assertEquals("0.6667", tiles.get("Dominance Index"));
        assertFalse(html.contains("STAGNANT") || html.contains("stagnation") || html.contains("class=\"badge"), html);
        assertEquals(List.of("ecosystem-balance"), service.calculateMetrics().dataSources().stream()
                .map(DashboardDataSourceDescriptor::id).toList(), "only files that were read are named as sources");
    }

    /** The share came from ability id prefixes, of which there are five, so it could never be below 0.20. */
    @Test
    void lineageConcentrationComesFromLineages() throws Exception {
        report(Map.of("mobility", 15), 1, 15);
        assertEquals(1.0D / 15, new DashboardService(temp).calculateMetrics().lineageConcentration(), 1.0E-9);
        report(Map.of("mobility", 15), 15, 1);
        assertEquals(1.0D, new DashboardService(temp).calculateMetrics().lineageConcentration(), 1.0E-9);

        // A report without lineages says so instead of making some up from the branches.
        EcosystemBalanceData.ofCounts(Map.of("mobility", 1), Map.of("[mobility.fleetfoot->mobility.relay]", 1), Map.of(), Map.of())
                .write(temp.resolve("ecosystem-balance-data.json"));
        String html = Files.readString(new DashboardService(temp).regenerateDashboard());
        assertEquals("No data", tiles(html).get("Lineage Concentration"));
        assertEquals("No data", panels(html).get("Items per Lineage"));
    }

    /** Fifteen items with one ability each, spread evenly over the given numbers of branches and lineages. */
    private void report(Map<String, Integer> families, int branches, int lineages) throws Exception {
        Map<String, Integer> branchCounts = new LinkedHashMap<>(), lineageCounts = new LinkedHashMap<>();
        for (int item = 0; item < 15; item++) {
            branchCounts.merge("[mobility.fleetfoot->branch-" + item % branches + "]", 1, Integer::sum);
            lineageCounts.merge("lineage-" + item % lineages, 1, Integer::sum);
        }
        EcosystemBalanceData.ofCounts(families, branchCounts, Map.of("on_hit", 15), Map.of("pulse", 15), lineageCounts)
                .write(temp.resolve("ecosystem-balance-data.json"));
    }

    private static Map<String, String> tiles(String html) {
        return find(html, "<div class=\"metric\"><div class=\"small\">(.*?)</div><b>(.*?)</b></div>");
    }

    private static Map<String, String> panels(String html) {
        Map<String, String> panels = find(html, "<div class=\"panel\"><h3>([^<]*)</h3><pre>(.*?)</pre></div>");
        panels.putAll(find(html, "<div class=\"panel\"><h3>([^<]*)</h3><img src=\"([^\"]*)\""));
        return panels;
    }

    private static Map<String, String> find(String html, String pattern) {
        Map<String, String> found = new LinkedHashMap<>();
        Matcher matcher = Pattern.compile(pattern, Pattern.DOTALL).matcher(html);
        while (matcher.find()) {
            found.put(matcher.group(1), matcher.group(2));
        }
        return found;
    }

    private void seedAnalytics(Path root) throws Exception {
        Files.createDirectories(root.resolve("world-lab"));
        Files.createDirectories(root.resolve("dashboard"));

        Files.writeString(root.resolve("ecosystem-balance-data.json"), """
                {
                  "familyDistribution": {"vanguard": 4, "harbinger": 2},
                  "branchDistribution": {"vanguard.alpha": 3, "harbinger.beta": 2},
                  "triggerDiversity": {"ON_HIT": 5},
                  "mechanicDiversity": {"PULSE": 3},
                  "lineageDistribution": {"line-b": 1, "line-a": 3}
                }
                """);
        Files.writeString(root.resolve("ecosystem-health-gauge.json"), """
                {
                  "END_artifacts": 5.0,
                  "END_species": 3.0,
                  "END_trend": [4.0, 5.0],
                  "TNT_trend": [0.2, 0.3],
                  "NSER_trend": [0.1, 0.2],
                  "PNNC_current": 2,
                  "PNNC_trend": [1, 2],
                  "interpretation": "healthy",
                  "ecosystem_status": "HEALTHY_ECOSYSTEM"
                }
                """);
        Files.writeString(root.resolve("ecology-diagnostic-state.json"), """
                {
                  "diagnostic_state": "HEALTHY_MULTI_ATTRACTOR",
                  "confidence": 0.91,
                  "warning_flags": ["none"]
                }
                """);
        Files.writeString(root.resolve("world-lab").resolve("world-sim-data.json"), """
                {
                  "ecological_memory": {
                    "active": true,
                    "attractorDuration": 3.2,
                    "memoryPressure": 0.44
                  }
                }
                """);
    }
}
