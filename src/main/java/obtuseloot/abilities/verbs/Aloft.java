package obtuseloot.abilities.verbs;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a verb does to a body in the air (2026-12-27): a glide without wings, and landings that throw their holder
 * back up. Each begins and ends where it can be seen, ends by itself, and ends at once when its holder leaves, dies
 * or changes worlds, or the plugin stops.
 *
 * <p>Nothing here stays behind when a server stops without warning. A glide is the game's own: the game ends it on
 * the next tick for whoever has no wings, once nobody here keeps it up. A spring is nothing but this class
 * remembering it. Whoever is in the air on a glide's account when they leave the server, or when the plugin stops,
 * would come back into a fall that nothing spares any more: they are given the game's slow fall for a minute, which
 * runs out by itself.
 *
 * <p>As with {@link Stage}, nothing here decides whether something may begin: whoever calls has asked.
 */
public final class Aloft {
    /** What begins and ends here, for whoever shows and sounds it. */
    public enum Cue { SPREAD, FOLDED, COILED, SPRUNG, SETTLED }

    /** What only a running server can do. Tests supply their own. */
    public interface Server {
        /** Shown and sounded for whoever is near and may know the player is there. */
        void cue(Player source, Location at, Cue cue, double tall);
        /** One particle, as of a trail. */
        void spark(Player source, Location at);
        /** Whether the player stands on something, as far as the server knows. */
        boolean grounded(Player player);
        /** Whether the player is in water or lava or on something they climb: where the game itself glides nobody, and no fall hurts. */
        boolean caught(Player player);
        /** Has the player glide as on wings. */
        void spread(Player player);
        /**
         * Throws the player straight up at that speed at the start of the next tick, once the game has finished with
         * the landing at hand. The fall that follows does not hurt, up to {@code spared} blocks; nothing is spared for 0.
         */
        void toss(Player player, double speed, double spared);
        /** The player's next fall does not hurt, up to that many blocks. */
        void spare(Player player, double fall);
        /** This plugin moves the player for about that many ticks from now. */
        void moved(Player player, int ticks);
        /**
         * The player comes down slowly and unhurt by something of the game's own that needs nobody to see to it: for
         * when they are in the air on this class's account and it will not be there when they come down.
         */
        void cushion(Player player);
    }

    private final Server server;
    private long now;
    Aloft(Server server) { this.server = server; }

    // ------------------------------------------------------------------ a glide without wings

    /**
     * For this long a glide of ours is kept up whatever the server thinks the player stands on: what it knows of the
     * ground is what the player last told it, and at a jump that is still the ground they are leaving.
     */
    static final int LIFT_OFF = 5;
    /** A glide is marked this far ahead, again every second while it lasts and once more when it ends: the way down. */
    static final int LANDING = 60;
    private record Glide(Player player, long since, long until) { }
    private final Map<UUID, Glide> glides = new HashMap<>();
    /** Whoever a glide let go of in the air, until they are down: the fall {@link Server#spare} makes harmless while the plugin is there. */
    private record Fall(Player player, long until) { }
    private final Map<UUID, Fall> falls = new HashMap<>();
    private boolean inTheAir(Player player) { return !server.grounded(player) && !server.caught(player); }

    public boolean gliding(Player player) { return glides.containsKey(player.getUniqueId()); }
    /**
     * Whether a glide could begin: in the air, or {@code leaving} the ground this moment, and in no state that has its
     * own way of moving. Whoever glides already, on wings or by us, has nothing to gain. In water, in lava and on a
     * ladder the game glides nobody, and a player's own game would not follow.
     */
    public boolean mayGlide(Player player, boolean leaving) {
        return !gliding(player) && player.isOnline() && !player.isDead() && !player.isGliding() && !player.isInsideVehicle() && !player.isSleeping()
                && !player.isFlying() && !player.isSwimming() && player.getGameMode() != GameMode.SPECTATOR && !server.caught(player)
                && (leaving || !server.grounded(player));
    }
    /** The player glides as on wings for up to that long, and no longer than to the ground. */
    public void glide(Player player, long ticks) {
        if (gliding(player) || !player.isOnline() || player.isDead() || ticks < 1) return;
        glides.put(player.getUniqueId(), new Glide(player, now, now + ticks));
        falls.remove(player.getUniqueId());
        // Marked a little ahead and again as it goes, so that a glide that ends early is not marked for its whole dial.
        server.moved(player, LANDING);
        server.spread(player);
        server.cue(player, player.getLocation(), Cue.SPREAD, player.getHeight());
    }
    /**
     * Whether the game may not fold the player's glide now. It folds the glide of whoever has no wings every tick; a
     * glide of ours stays while they are in the air. On the ground or in water it is over, and the game is let end it.
     */
    public boolean keeps(Player player) {
        var glide = glides.get(player.getUniqueId());
        return glide != null && now < glide.until && !server.caught(player) && (now - glide.since < LIFT_OFF || !server.grounded(player));
    }
    private void glides() {
        for (var each = glides.values().iterator(); each.hasNext();) {
            var glide = each.next();
            Player player = glide.player;
            boolean gone = !player.isOnline() || player.isDead();
            boolean aloft = now - glide.since >= LIFT_OFF;
            boolean landed = !gone && (aloft && server.grounded(player) || server.caught(player));
            // Folded by something that asks nobody: another plugin, or a state the game does not glide in.
            boolean folded = aloft && !player.isGliding() || player.isFlying();
            if (!gone && !landed && !folded && now < glide.until && !player.isInsideVehicle()) {
                if (now % 2 == 0) server.spark(player, player.getLocation());
                if ((now - glide.since) % 20 == 0) server.moved(player, LANDING);
                continue;
            }
            each.remove();
            if (gone) continue;
            server.moved(player, LANDING);
            // Whoever is still in the air was let go of; they did not jump. The way down does not hurt.
            if (!landed && inTheAir(player)) {
                server.spare(player, 512);
                falls.put(player.getUniqueId(), new Fall(player, now + 400));
            }
            server.cue(player, player.getLocation(), Cue.FOLDED, player.getHeight());
        }
    }

    // ------------------------------------------------------------------ landings that throw back up

    /** A spring waits this long for a landing: a minute. */
    static final long WAITS = 1200;
    /** How much of a fall a spring gives back, and the most it ever does, in blocks. */
    static final double SHARE = 0.6, HIGHEST = 12;
    private static final class Spring {
        final Player player;
        long until;
        int left;
        Spring(Player player, long until, int left) { this.player = player; this.until = until; this.left = left; }
    }
    private final Map<UUID, Spring> springs = new HashMap<>();

    /** How many landings the player's spring still throws back; 0 for none. */
    public int sprung(Player player) {
        var spring = springs.get(player.getUniqueId());
        return spring == null || now > spring.until ? 0 : spring.left;
    }
    /** The player's next {@code times} landings that would hurt throw them back up instead, within a minute. A spring that is there is replaced. */
    public void spring(Player player, int times) {
        if (!player.isOnline() || player.isDead() || times < 1) return;
        springs.put(player.getUniqueId(), new Spring(player, now + WAITS, times));
        server.cue(player, player.getLocation(), Cue.COILED, player.getHeight());
    }
    /**
     * A fall of that many blocks is about to hurt the player. Returns whether it does not: with a spring they are
     * thrown back up by a share of the fall. Whoever crouches means to stay down, as on a block of slime, and does,
     * unhurt; the spring is then spent whole.
     */
    public boolean lands(Player player, double fell) {
        var spring = springs.get(player.getUniqueId());
        if (spring == null || now > spring.until || !player.isOnline() || player.isDead()) return false;
        if (player.isSneaking()) {
            springs.remove(player.getUniqueId());
            server.cue(player, player.getLocation(), Cue.SETTLED, player.getHeight());
            return true;
        }
        double up = Math.min(HIGHEST, Math.max(0, fell) * SHARE);
        boolean last = --spring.left <= 0;
        // The last throw comes down unhurt too: nothing would catch that fall.
        server.toss(player, Motion.rise(up), last ? up + 3 : 0);
        server.cue(player, player.getLocation(), Cue.SPRUNG, player.getHeight());
        if (last) springs.remove(player.getUniqueId());
        // One in the air is not let run out before it comes down.
        else spring.until = Math.max(spring.until, now + 200);
        return true;
    }

    // ------------------------------------------------------------------ beginning and ending

    void tick() {
        now++;
        glides();
        falls.values().removeIf(fall -> now > fall.until || !fall.player.isOnline() || fall.player.isDead() || !inTheAir(fall.player));
        if (now % 20 == 0) springs.values().removeIf(spring -> now > spring.until || !spring.player.isOnline());
    }
    /** Whether the player is in the air because of a glide of ours: gliding still, or let go of and not yet down. */
    private boolean aloft(Player player) {
        return (glides.containsKey(player.getUniqueId()) || falls.containsKey(player.getUniqueId())) && !player.isDead() && inTheAir(player);
    }
    /** The player died or changed worlds: nothing of theirs goes on. */
    void gone(Player player) { glides.remove(player.getUniqueId()); falls.remove(player.getUniqueId()); springs.remove(player.getUniqueId()); }
    /**
     * The player leaves the server. One who is in the air on a glide's account is back in the air when they return,
     * with no glide and nothing to spare the fall: they take the game's own slow fall with them.
     */
    void left(Player player) {
        if (aloft(player)) server.cushion(player);
        gone(player);
    }
    /** The plugin stops. Whoever is in the air on a glide's account is handed to the game's own slow fall. */
    void stop() {
        var up = new java.util.LinkedHashSet<Player>();
        for (var glide : glides.values()) up.add(glide.player);
        for (var fall : falls.values()) up.add(fall.player);
        for (Player player : up) if (player.isOnline() && aloft(player)) server.cushion(player);
        glides.clear(); falls.clear(); springs.clear();
    }
}
