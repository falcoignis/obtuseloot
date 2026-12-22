package obtuseloot.events;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class LiveCombatTest {
    private LivePlay play;

    @BeforeEach void start() throws Exception { play = new LivePlay(); }
    @AfterEach void stop() throws Exception { play.close(); }

    @Test void killsInQuickSuccessionFormAChain() {
        var item = play.hold("diamond_sword", 11);
        play.kill(play.mob(EntityType.ZOMBIE));
        assertEquals(0, item.getItemReputation().getRecentKillChain(), "One kill is no chain");
        play.kill(play.mob(EntityType.ZOMBIE)); play.kill(play.mob(EntityType.ZOMBIE));
        assertEquals(3, item.getItemReputation().getRecentKillChain());
        assertEquals(2, item.getItemReputation().getChaos(), "The second and third kill each continue it");
        assertEquals(3, item.getItemReputation().getKills());
    }

    @Test void survivalIsEarnedWhileHealthIsLowNotAfterHealing() {
        var item = play.hold("diamond_sword", 12); var target = play.mob(EntityType.WITHER);
        play.wound(15);
        play.hit(target, 5);
        assertEquals(1, item.getItemReputation().getSurvival());
        play.health = 20;
        for (int i = 0; i < 10; i++) play.hit(target, 5);
        assertEquals(1, item.getItemReputation().getSurvival());
        play.kill(target);
        assertEquals(2, item.getItemReputation().getSurvival(), "The kill still ends a fight that was nearly lost");
    }

    @Test void aShotOrThrowEarnsNothingForAnotherItem() {
        var bow = play.hold("bow", 13); var shot = play.shotFrom(bow);
        play.hit(shot, play.mob(EntityType.ZOMBIE), 5); play.kill(shot, play.mob(EntityType.ZOMBIE));
        assertEquals(1, bow.getItemReputation().getKills());
        assertEquals(1, bow.getItemReputation().getConsistency());
        var sword = play.hold("diamond_sword", 14);
        play.hit(shot, play.mob(EntityType.ZOMBIE), 5); play.kill(shot, play.mob(EntityType.WITHER));
        assertEquals(0, sword.getItemReputation().getTotalScore());
        play.emptyHand();
        play.hit(shot, play.mob(EntityType.ZOMBIE), 5); play.kill(shot, play.mob(EntityType.ZOMBIE));
        assertEquals(1, bow.getItemReputation().getKills());
    }

    @Test void aHitAnotherPluginCancelsLateEarnsNothing() {
        var item = play.hold("diamond_sword", 15);
        var blocked = play.damage(play.player, play.mob(EntityType.ZOMBIE), 5);
        blocked.setCancelled(true);
        play.call(blocked);
        assertEquals(0, item.getItemReputation().getTotalScore());
        for (var handler : java.util.List.of("CombatCore.onCombatHit", "EventCore.onEntityDeath"))
            assertEquals(org.bukkit.event.EventPriority.MONITOR, priority(handler), handler + " must see every plugin's decision");
    }

    @Test void anAwakeningThatDoublesChaosDoublesChaosFromKills() {
        var item = play.hold("diamond_sword", 16);
        item.getAwakeningGainMultipliers().put("chaos", 2.0);
        play.kill(play.mob(EntityType.ZOMBIE)); play.kill(play.mob(EntityType.ZOMBIE));
        assertEquals(2, item.getItemReputation().getChaos());
    }

    /** The new abilities are the ones the player reads about; they must not be swapped out by the next kill. */
    @Test void abilitiesChosenAtAnAwakeningOutlastTheNextKill() {
        int awakened = 0;
        for (long seed = 100; seed < 140; seed++) {
            var before = play.hold("diamond_sword", seed);
            for (int i = 0; i < 40; i++) before.getItemReputation().recordBrutality();
            for (int i = 0; i < 5; i++) before.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.MULTIKILL_CHAIN);
            for (int i = 0; i < 10 && play.held() == before; i++) play.kill(play.mob(EntityType.ZOMBIE));
            var after = play.held();
            if (after == before) continue;
            awakened++;
            assertEquals("Executioner's Oath", after.getAwakeningPath());
            var chosen = after.getAbilities().entries(); var text = play.text();
            play.kill(play.mob(EntityType.ZOMBIE));
            assertSame(after, play.held());
            assertEquals(chosen, after.getAbilities().entries(), "seed " + seed);
            assertEquals(ability(text), ability(play.text()), "seed " + seed);
        }
        assertTrue(awakened > 20, awakened + " of 40 awakened");
    }

    private static java.util.List<String> ability(String text) { return text.lines().filter(line -> line.contains("•")).toList(); }

    private static org.bukkit.event.EventPriority priority(String handler) {
        var type = handler.startsWith("CombatCore") ? obtuseloot.combat.CombatCore.class : EventCore.class;
        return java.util.Arrays.stream(type.getDeclaredMethods()).filter(m -> handler.endsWith("." + m.getName()))
                .findFirst().orElseThrow().getAnnotation(org.bukkit.event.EventHandler.class).priority();
    }
}
