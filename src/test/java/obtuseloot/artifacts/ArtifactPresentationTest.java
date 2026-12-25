package obtuseloot.artifacts;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTemplate;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
                List.of(footprint, harvest, footprint), ability -> Map.of(footprint.id(), "Look down.", harvest.id(), "").get(ability.id()));

        assertEquals(List.of("§7Storied", "§oA fragment", "", "§8Abilities",
                "§6▸ Footprint Memory", "  §7Look down.", "§6▸ Gentle Harvest"), lines);
    }

    /** A name a player gave in an anvil is theirs, whatever colour the item's own name has by now. */
    @Test
    void knowsItsOwnNameFromOneAPlayerGave() {
        assertTrue(ArtifactPresentation.ours(null, null));
        assertTrue(ArtifactPresentation.ours("§dOld Blade", null), "written before names took the colour of their rarity");
        assertFalse(ArtifactPresentation.ours("Stabby", null));
        assertTrue(ArtifactPresentation.ours("§bOld Blade", "Old Blade"));
        assertTrue(ArtifactPresentation.ours("§eOld Blade", "Old Blade"), "its rarity changed");
        assertFalse(ArtifactPresentation.ours("§dStabby", "Old Blade"));
        assertFalse(ArtifactPresentation.ours("Stabby", "Old Blade"));
    }

    /** Players read these words on the item: every ability that can appear needs them, in plain terms and short. */
    @Test
    void everyAbilityPlayersCanGetSaysHowToUseIt() {
        for (var registration : new AbilityRegistry().registrations()) {
            if (!registration.implemented()) continue;
            String hint = registration.playerHint();
            assertTrue(hint != null && hint.endsWith(".") && hint.length() <= 105, registration.template().id() + ": " + hint);
            assertNotEquals(registration.template().effectPattern(), hint, registration.template().id());
            assertTrue(ArtifactPresentation.wrap(hint, "  ").size() <= 3, registration.template().id());
        }
    }

    /** Seen in rendered samples: story lines ran to 230 characters, and Minecraft does not wrap item text. */
    @Test
    void longLinesBreakBetweenWordsAndKeepTheirColor() {
        assertEquals(List.of("§7§oIt trusts close pressure above", "§7§oall else. It is still restless", "§7§ofrom a volatile turn."),
                ArtifactPresentation.wrap("§7§oIt trusts close pressure above all else. It is still restless from a volatile turn.", ""));
        assertEquals(List.of("  §7Hold it and right-click a", "§7  block to read its details."),
                ArtifactPresentation.wrap("§7Hold it and right-click a block to read its details.", "  "));
        assertEquals(List.of("§dAwakened: §fExecutioner's Oath"), ArtifactPresentation.wrap("§dAwakened: §fExecutioner's Oath", ""));
        String unbroken = "x".repeat(90);
        assertEquals(List.of("a", unbroken, "b"), ArtifactPresentation.wrap("a " + unbroken + " b", ""), "a word is never cut");
    }

    /** Seen on a real server: a mutated ability told players "Equipped gear improves walking speed [mutated:entropy]". */
    @Test
    void hintsNeverShowTheGeneratorsMutationTag() {
        var registry = new AbilityRegistry();
        var t = registry.templateById("mobility.fleetfoot");
        var mutated = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern() + " [mutated:entropy]",
                "", "", "", "", "", List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        assertEquals("  §7Walk faster while it is equipped.",
                ArtifactPresentation.loreLines(List.of(), List.of(mutated), registry::playerHint).getLast());
    }

    @Test
    void saysSoWhenNoAbilitiesHaveFormed() {
        assertEquals(List.of("§7Storied", "", "§8No abilities have formed yet."),
                ArtifactPresentation.loreLines(List.of("§7Storied"), List.of(), id -> null));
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
