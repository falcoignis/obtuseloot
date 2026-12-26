package obtuseloot.movement;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Whom this plugin has just moved in a way they did not move themselves: thrown, carried somewhere, held in the air,
 * made another size. An anticheat that watches how players move sees such a player do something no player can, and
 * {@link obtuseloot.integrations.AnticheatBridge} uses this to say that it was us.
 *
 * <p>Time is counted in server ticks, which the plugin counts here, so a slow server does not shorten a mark. Everything
 * may be called from any thread: an anticheat reports from its own.
 */
public final class Moved {
    private Moved() { }
    private static final AtomicLong NOW = new AtomicLong();
    private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();

    /** Called by the plugin once every server tick. Zero means no server has ticked yet, as in a test. */
    public static void tick() {
        long now = NOW.incrementAndGet();
        if (now % 200 == 0) UNTIL.values().removeIf(until -> until < now);
    }
    public static long now() { return NOW.get(); }
    /** Nobody is marked any more and time starts over: when the plugin stops, and after a test that let time pass. */
    public static void forget() { UNTIL.clear(); NOW.set(0); Thrown.forget(); }

    /** This plugin moves the player for about that many ticks from now. A longer mark that is already there stays. */
    public static void mark(Player player, int ticks) { UNTIL.merge(player.getUniqueId(), NOW.get() + Math.max(0, ticks), Math::max); }
    /** What is marked for the player now, to be given to {@link #back} when the move is then refused. */
    public static Long marked(Player player) { return UNTIL.get(player.getUniqueId()); }
    /** The move did not happen: the mark is what it was before, so that nothing is excused for a move nobody made. */
    public static void back(Player player, Long before) {
        if (before == null) UNTIL.remove(player.getUniqueId()); else UNTIL.put(player.getUniqueId(), before);
    }
    /** Whether this plugin moved the player and the time marked for that has not passed. */
    public static boolean lately(UUID player) {
        Long until = player == null ? null : UNTIL.get(player);
        return until != null && NOW.get() <= until;
    }
}
