package obtuseloot.movement;

import obtuseloot.config.RuntimeSettings;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one way this plugin gives a player a speed. A speed set by the server reaches the player as one message, which an
 * anticheat reads as it reads the knock of a blow: it expects one, of a size a blow could have, and not another right
 * after it. So every throw is cut down to {@code motion.max-speed}, a player is thrown at most once in two ticks, and
 * each throw is {@link Moved marked}.
 */
public final class Thrown {
    private Thrown() { }
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();
    /** A throw is marked for this long after the player is expected to be back on the ground. */
    private static final int LANDING = 40;

    /** The same direction, no faster than {@code most}; null for a speed that is no number. */
    public static Vector capped(Vector velocity, double most) {
        double length = velocity.length();
        if (!Double.isFinite(length)) return null;
        return length <= most ? velocity.clone() : velocity.clone().multiply(most / length);
    }

    /** Whether the player may be thrown now: not in the tick of another throw of ours, nor in the one after. */
    public static boolean ready(Player player) {
        long now = Moved.now();
        Long last = LAST.get(player.getUniqueId());
        // Before the first tick there is nothing to tell two throws apart by, as in a test.
        return now == 0 || last == null || now - last > 1;
    }
    static void forget() { LAST.clear(); }
    /**
     * Whether this plugin threw the player within that many ticks. A player thrown upward off the ground looks to the
     * server like one who jumped, a moment later, when their own game first says it has left the ground.
     */
    public static boolean lately(Player player, int ticks) {
        Long last = LAST.get(player.getUniqueId());
        return last != null && Moved.now() - last <= ticks;
    }

    /** Throws the player. Returns the speed that was set, or null when nothing was: see {@link #ready}. */
    public static Vector player(Player player, Vector velocity) {
        Vector set = capped(velocity, RuntimeSettings.get().motionMaxSpeed());
        if (set == null || !ready(player)) return null;
        long now = Moved.now();
        if (now > 0) {
            if (LAST.size() > 4096) LAST.values().removeIf(last -> now - last > 1);
            LAST.put(player.getUniqueId(), now);
        }
        Moved.mark(player, LANDING + obtuseloot.abilities.verbs.Motion.flight(Math.max(0, set.getY())));
        player.setVelocity(set);
        return set;
    }

    /** Throws anything: a player as {@link #player} does, any other thing as asked. Returns whether it was thrown. */
    public static boolean entity(Entity entity, Vector velocity) {
        if (entity instanceof Player player) return player(player, velocity) != null;
        entity.setVelocity(velocity);
        return true;
    }
}
