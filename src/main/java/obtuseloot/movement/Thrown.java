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
    static void forget() { LAST.clear(); LIFTED.clear(); }
    /** A speed with a way up in it that was sent: until when the next jump the server sees of the player may be that speed, and how far up it takes them in a tick. */
    private record Lift(long until, double rise) { }
    private static final Map<UUID, Lift> LIFTED = new ConcurrentHashMap<>();
    /** However slow the connection, a speed is taken for a jump no longer than this: two seconds. */
    static final int LIFT = 40;
    /** A first step this near to that of a jump is a jump's; a speed this far from it is plainly another. In blocks. */
    private static final double SAME = 0.005, OTHER = 0.02;
    /**
     * A speed was sent to the player's game that takes them {@code rise} blocks up in a tick: a throw of ours, or
     * anybody's, such as the knock of a blow. It lifts them off the ground, and the server takes for a jump whatever
     * leaves the ground it last saw them on. It is not the server's ground for long: it moves the player by that
     * speed itself in the same tick and has them in the air from then on, so mostly no jump is seen at all. One is
     * seen when the player's game says it stands after that and before it says it rose, which it may until the speed
     * has reached it: for as long as a message takes there and back. So long, and a few ticks over, the first jump
     * may be the speed. Counted from when it is sent, not from when it is set: a speed somebody refuses is not sent,
     * and is offered again every tick until one is let through.
     */
    public static void sent(Player player, double rise) {
        if (!(rise > 0)) return;
        long now = Moved.now();
        if (LIFTED.size() > 4096) LIFTED.values().removeIf(lift -> now > lift.until);
        LIFTED.put(player.getUniqueId(), new Lift(now + Math.min(LIFT, 4 + Math.max(0, player.getPing()) / 40), rise));
    }
    /**
     * Whether the jump the server has just seen of the player is a speed they were sent and no jump of theirs. Once:
     * the jump after it is a jump. After the time a message takes there and back they are on their way up and have
     * landed nowhere, so a jump seen later is one they made after coming down.
     *
     * <p>Within that time a jump of their own is still told by its first step, {@code rise} blocks, which is always
     * the same, one of {@code jumps}, where the speed that was sent was plainly another: one who was sent a speed
     * while already in the air, as by a hurt on the way up, and then came down and jumped. More than one first step
     * is a jump's where the ground under them is of two kinds, as on the rim of a block of honey. Where the step
     * tells nothing (pressed against a slab's edge, or a speed as large as a jump) it is taken for the speed.
     */
    public static boolean lifted(Player player, double rise, double... jumps) {
        Lift lift = LIFTED.remove(player.getUniqueId());
        if (lift == null || Moved.now() > lift.until) return false;
        for (double jump : jumps) if (Math.abs(rise - jump) < SAME && Math.abs(lift.rise - jump) > OTHER) return false;
        return true;
    }
    /**
     * How far up the speed goes that the server is about to send a player, of which it has just asked. Mostly that is
     * the speed it asks about, {@code asked}, as whoever was asked left it. Not after a blow dealt by a player: there
     * it asks about the speed the struck player had before the blow, {@code had}, and, if nobody changes that, sends
     * the one the blow left on them, {@code on}. {@code had} is null where no such blow came before.
     */
    public static double rise(Vector had, Vector asked, Vector on) {
        return had != null && had.equals(asked) ? on.getY() : asked.getY();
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
