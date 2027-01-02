package obtuseloot.events;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.*;

import static obtuseloot.memory.ArtifactMemoryEvent.*;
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

    /** An arena, or a plugin that lets a player be revived, calls a death off at the last moment. */
    public static final class CallsItOff implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
        public void death(org.bukkit.event.entity.EntityDeathEvent event) { event.setCancelled(true); }
    }
    @Test void aKillThatIsCalledOffIsNone() {
        var item = play.hold("diamond_sword", 16);
        play.listeners.add(new CallsItOff());
        for (int i = 0; i < 3; i++) play.kill(play.mob(EntityType.ENDER_DRAGON));
        assertEquals(0, item.getItemReputation().getKills());
        assertEquals(0, item.getItemReputation().getBossKills());
        assertEquals(0, item.getItemReputation().getChaos());
    }
    @Test void aDeathThatIsCalledOffChangesNothing() {
        var item = play.hold("diamond_sword", 15);
        for (int i = 0; i < 4; i++) play.hit(play.mob(EntityType.ZOMBIE), 12);
        int steady = item.getItemReputation().getConsistency();
        play.listeners.add(new CallsItOff());
        play.dying();
        assertEquals(steady, item.getItemReputation().getConsistency(), "Nobody died");
        assertFalse(play.equipped().isEmpty(), "Whoever lives on keeps their abilities");
    }
    @Test void aDeathThatStandsIsRemembered() {
        var item = play.hold("diamond_sword", 15);
        for (int i = 0; i < 4; i++) play.hit(play.mob(EntityType.ZOMBIE), 12);
        play.dying();
        assertEquals(1, item.getMemory().count(PLAYER_DEATH_WHILE_BOUND));
        assertTrue(play.equipped().isEmpty());
    }

    /** At a mob farm an item drifts at every second or third kill, and its holder read it each time. */
    @Test void driftOfAnItemThatIsUnstableAlreadyIsNoNews() {
        play.withDrift();
        play.hold("diamond_sword", 42);
        for (int i = 0; i < 400; i++) { var mob = play.mob(EntityType.ZOMBIE); play.hit(mob, 12); play.kill(mob); play.time += 1000; }
        assertTrue(play.held().getTotalDrifts() > 50, "It did drift: " + play.held().getTotalDrifts());
        long told = play.messages.stream().filter(line -> line.contains("drifted")).count();
        assertTrue(told >= 1 && told <= 5, "Told " + told + " times");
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

    @Test void creditAndDeathBelongToTheItemHeldAtThatMoment() {
        var first = play.hold("diamond_sword", 20); var second = play.hold("diamond_sword", 21);
        play.holdAgain(first); play.kill(play.mob(EntityType.WITHER)); play.die();
        assertEquals(1, first.getItemReputation().getBossKills()); assertEquals(0, second.getItemReputation().getBossKills());
        assertEquals(2, first.getItemReputation().getChaos()); assertEquals(0, second.getItemReputation().getTotalScore());
        play.holdAgain(second); play.die();
        assertEquals(2, second.getItemReputation().getChaos()); assertEquals(2, first.getItemReputation().getChaos());
        play.emptyHand(); play.kill(play.mob(EntityType.WITHER)); play.die();
        assertEquals(1, first.getItemReputation().getKills()); assertEquals(0, second.getItemReputation().getKills());
    }

    @Test void hittingArmorStandsOrYourselfIsNoCombat() {
        var item = play.hold("diamond_sword", 22);
        play.call(play.damage(play.player, play.entity(org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND), 12));
        play.call(play.damage(play.player, play.entity(org.bukkit.entity.Boat.class, EntityType.OAK_BOAT), 12));
        play.call(play.damage(play.shotFrom(item), play.player, 12));
        assertEquals(0, item.getItemReputation().getTotalScore());
    }

    @Test void aFightLeavesEachMemoryOnce() {
        var item = play.hold("diamond_sword", 23);
        play.wound(16);
        for (int round = 0; round < 3; round++) {
            var enemies = java.util.stream.Stream.generate(() -> play.mob(EntityType.ZOMBIE)).limit(3).toList();
            for (var enemy : enemies) play.hit(enemy, 12);
            for (var enemy : enemies) play.kill(enemy);
            play.time += 6_000;
        }
        assertEquals(java.util.Map.of(FIRST_KILL, 1, PRECISION_STREAK, 1, CHAOS_RAMPAGE, 1, LOW_HEALTH_SURVIVAL, 1, MULTIKILL_CHAIN, 1),
                memories(item));
        play.health = 20; play.time += 60_000;
        for (int i = 0; i < 9; i++) { play.hit(play.mob(EntityType.ZOMBIE), 12); play.time += 5_000; }
        assertEquals(2, memories(item).get(PRECISION_STREAK), "The next fight is remembered too");
        assertEquals(1, memories(item).get(LONG_BATTLE));
        play.kill(play.mob(EntityType.WITHER)); play.kill(play.mob(EntityType.WITHER)); play.die(); play.die();
        assertEquals(1, memories(item).get(FIRST_BOSS_KILL));
        assertEquals(2, memories(item).get(PLAYER_DEATH_WHILE_BOUND));
    }

    @Test void aMissedChanceBreaksAPrecisionStreak() {
        var item = play.hold("diamond_sword", 24); var enemy = play.mob(EntityType.WITHER);
        for (int i = 0; i < 6; i++) { play.hit(enemy, 12); play.hit(enemy, 12); play.hit(enemy, 7); }
        assertTrue(memories(item).isEmpty());
    }

    private static java.util.Map<obtuseloot.memory.ArtifactMemoryEvent, Integer> memories(obtuseloot.artifacts.Artifact item) {
        var counts = new java.util.HashMap<obtuseloot.memory.ArtifactMemoryEvent, Integer>(item.getMemory().snapshot());
        counts.values().removeIf(count -> count == 0);
        return counts;
    }

    private static java.util.List<String> ability(String text) { return text.lines().filter(line -> line.contains("•")).toList(); }

    private static org.bukkit.event.EventPriority priority(String handler) {
        var type = handler.startsWith("CombatCore") ? obtuseloot.combat.CombatCore.class : EventCore.class;
        return java.util.Arrays.stream(type.getDeclaredMethods()).filter(m -> handler.endsWith("." + m.getName()))
                .findFirst().orElseThrow().getAnnotation(org.bukkit.event.EventHandler.class).priority();
    }
}
