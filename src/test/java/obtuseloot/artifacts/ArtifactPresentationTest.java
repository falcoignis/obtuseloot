package obtuseloot.artifacts;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTemplate;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArtifactPresentationTest {
    private static AbilityDefinition definition(AbilityTemplate t) {
        return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern(), "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
    }

    @Test
    void listsEachAbilityOnceWithItsUsageHint() {
        AbilityRegistry registry = new AbilityRegistry();
        AbilityDefinition footprint = definition(registry.templateById("mobility.footprint_memory"));
        AbilityDefinition harvest = definition(registry.templateById("survival.gentle_harvest"));

        List<String> lines = ArtifactPresentation.loreLines(List.of("§7Storied", "", "§oA fragment"),
                List.of(footprint, harvest, footprint));

        assertEquals(List.of("§7Storied", "§oA fragment", "", "§7Abilities:",
                "§b• Footprint Memory", "§8  " + footprint.effectPattern(),
                "§b• Gentle Harvest", "§8  " + harvest.effectPattern()), lines);
        assertTrue(footprint.effectPattern().startsWith("Sneak-right-click"), "hint tells the player how to use it");
    }

    @Test
    void saysSoWhenNoAbilitiesHaveFormed() {
        assertEquals(List.of("§7Storied", "", "§8No abilities have formed yet."),
                ArtifactPresentation.loreLines(List.of("§7Storied"), List.of()));
    }
}
