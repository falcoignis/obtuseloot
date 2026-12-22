package obtuseloot.events;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Ordinary play through the live listeners: nothing here records progress or memories by hand. */
class EveningOfPlayTest {
    /** How someone fights: enemies per fight, chance that a hit is a critical one, chance to be badly hurt, blocks walked between hits. */
    private record Style(String item, int enemies, double damage, double critical, double hurt, double walk) { }

    @Test void artifactsAwakenAndConvergeInOrdinaryPlay() throws Exception {
        var styles = new LinkedHashMap<String, Style>();
        styles.put("swordfighter", new Style("diamond_sword", 4, 7, .35, .1, 2));
        styles.put("careful archer", new Style("bow", 2, 9, .7, .03, 3));
        styles.put("reckless brawler", new Style("netherite_axe", 6, 10, .3, .5, 2));
        styles.put("plain fighter", new Style("iron_sword", 5, 6, .1, .1, 2));
        styles.put("roamer", new Style("diamond_sword", 3, 7, .25, .05, 8));
        for (var style : styles.entrySet()) {
            int awakened = 0, converged = 0;
            for (long seed = 1; seed <= 6; seed++) try (var play = new LivePlay()) {
                var random = new Random(seed); var fresh = play.hold(style.getValue().item(), seed);
                for (int fight = 1; fight <= 80; fight++) fight(play, style.getValue(), random);
                if (play.held().getAwakeningPath().equals(fresh.getAwakeningPath())) continue;
                awakened++;
                assertEquals(fresh.getConvergencePath(), play.held().getConvergencePath(), "Convergence waits for a boss");
                play.kill(play.mob(EntityType.WITHER));
                if (!play.held().getConvergencePath().equals(fresh.getConvergencePath())) converged++;
                assertEquals(fresh.getArtifactStorageKey(), play.held().getArtifactStorageKey(), "It is still the same item");
            }
            assertTrue(awakened >= 3, style.getKey() + ": " + awakened + " of 6 awakened");
            assertTrue(converged > 0, style.getKey() + ": " + converged + " of " + awakened + " converged");
        }
    }

    private static void fight(LivePlay play, Style style, Random random) {
        play.health = 20; play.time += 60_000;
        for (int enemy = 0; enemy < style.enemies(); enemy++) {
            var mob = play.mob(EntityType.ZOMBIE);
            if (play.health == 20 && random.nextDouble() < style.hurt() / style.enemies()) play.wound(15);
            for (double left = 20; left > 0; ) {
                double damage = random.nextDouble() < style.critical() ? style.damage() * 1.5 : style.damage();
                play.hit(mob, damage); left -= damage;
                play.time += 700; play.walk(style.walk());
            }
            play.kill(mob); play.time += 1_500;
        }
    }
}
