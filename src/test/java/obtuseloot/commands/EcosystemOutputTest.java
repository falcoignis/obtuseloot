package obtuseloot.commands;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTemplate;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.dashboard.DashboardMetrics;
import obtuseloot.ecosystem.EcosystemHealthMonitor;
import obtuseloot.ecosystem.EnvironmentPressureEngine;
import obtuseloot.ecosystem.ProductionSafetyConfig;
import obtuseloot.ecosystem.ProductionSafetyGuards;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** What /ol ecosystem and /ol ecosystem environment tell a normal player. */
class EcosystemOutputTest {
    private static AbilityDefinition ability(String id) {
        AbilityTemplate t = new AbilityRegistry().templateById(id);
        return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern(), "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
    }

    @Test
    void countsWhatPlayersCarry() {
        Artifact sword = new Artifact(UUID.randomUUID(), EquipmentArchetype.DIAMOND_SWORD);
        Artifact boots = new Artifact(UUID.randomUUID(), EquipmentArchetype.DIAMOND_BOOTS);
        assertEquals(List.of("§7No artifacts are in use right now."), DashboardCommandExecutor.liveSummary(List.of(), a -> List.of()));
        assertEquals(List.of("§7Artifacts in use right now: §f2",
                        "§7Their most common abilities: §fWeather Omen §7×2§7, §fHerd Instinct §7×1"),
                DashboardCommandExecutor.liveSummary(List.of(sword, boots), a -> a == sword
                        ? List.of(ability("survival.weather_omen"), ability("survival.herd_instinct"))
                        : List.of(ability("survival.weather_omen"))));
    }

    @Test
    void theReportLineSaysWhenThereWasNothingToCount() {
        assertEquals("§7Last report: no artifacts were in use.",
                DashboardCommandExecutor.reportLine(metrics(null, null)));
        assertEquals("§7Last report: dominance §f0.5000§7, branch entropy §f0.5000§7, trait variance §f0.5000"
                        + "§7, lineage concentration §f0.2500",
                DashboardCommandExecutor.reportLine(metrics(0.5D, 0.25D)));
        assertTrue(DashboardCommandExecutor.reportLine(metrics(0.5D, null)).endsWith("lineage concentration §fno data"));
    }

    private static DashboardMetrics metrics(Double counted, Double lineages) {
        return new DashboardMetrics(counted, counted, lineages, counted, null, null, null, null, null,
                List.of(), List.of(), List.of(), List.of(), "", null, null, null, List.of(), null, null, null, List.of());
    }

    /** Nothing feeds these metrics on a running server, so rows of zeros would look like a broken ecosystem. */
    @Test
    void emptySafetyMetricsSayThatTheyAreEmpty() {
        Logger logger = Logger.getAnonymousLogger();
        var monitor = new EcosystemHealthMonitor(new ProductionSafetyGuards(ProductionSafetyConfig.defaults(), logger), logger, 0, false);
        assertEquals(2, monitor.formatSummary().size());
        assertTrue(monitor.formatSummary().getLast().contains("offline ecosystem simulator"));
        monitor.recordEvaluation(java.util.Map.of("mobility", 1.0D), java.util.Map.of("on_hit", 1.0D), 4);
        assertTrue(monitor.formatSummary().stream().anyMatch(line -> line.contains("Diversity Index")));
    }

    @Test
    void theEnvironmentIsNamedInWords() {
        var engine = new EnvironmentPressureEngine();
        List<String> lines = ObtuseLootCommand.environmentLines(engine.currentEvent(), engine.currentModifiers());
        assertEquals(3, lines.size(), lines.toString());
        assertTrue(lines.getFirst().matches("§dEnvironment: §f[A-Z][a-z]+ [A-Z][a-z]+ §7\\(\\d+ more Minecraft days?\\)"), lines.getFirst());
        assertTrue(lines.get(1).matches("§7Favors: §a[a-z ]+ \\+\\d+%(, [a-z ]+ \\+\\d+%)*"), lines.get(1));
        assertTrue(lines.get(2).matches("§7Holds back: §c[a-z ]+ -\\d+%(, [a-z ]+ -\\d+%)*"), lines.get(2));
    }
}
