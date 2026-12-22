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

    /** Seen on a real server: a mutated ability told players "Equipped gear improves walking speed [mutated:entropy]". */
    @Test
    void hintsNeverShowTheGeneratorsMutationTag() {
        var t = new AbilityRegistry().templateById("mobility.fleetfoot");
        var mutated = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern() + " [mutated:entropy]",
                "", "", "", "", "", List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        assertEquals("§8  " + t.effectPattern(), ArtifactPresentation.loreLines(List.of(), List.of(mutated)).getLast());
    }

    @Test
    void saysSoWhenNoAbilitiesHaveFormed() {
        assertEquals(List.of("§7Storied", "", "§8No abilities have formed yet."),
                ArtifactPresentation.loreLines(List.of("§7Storied"), List.of()));
    }

    @Test
    void reRenderingKeepsLoreThatOtherPluginsAdded() {
        List<String> rendered = List.of("§7New story", "", "§7Abilities:");
        // First stamp of an item that already had lore from another plugin: all of it is kept after ours.
        assertEquals(List.of("§7New story", "", "§7Abilities:", "§6Soulbound"),
                ArtifactPresentation.mergeLore(List.of("§6Soulbound"), 0, rendered));
        // Later stamps replace only the lines we wrote last time.
        assertEquals(List.of("§7New story", "", "§7Abilities:", "§6Soulbound"),
                ArtifactPresentation.mergeLore(List.of("§7Old", "§7Old 2", "§6Soulbound"), 2, rendered));
        // Someone trimmed our lines: never index past the end.
        assertEquals(rendered, ArtifactPresentation.mergeLore(List.of("§7Old"), 5, rendered));
        assertEquals(rendered, ArtifactPresentation.mergeLore(null, 3, rendered));
    }
}
