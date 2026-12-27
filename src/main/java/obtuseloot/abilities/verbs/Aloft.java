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
 * remembering it. Whoever is in the air with a fall before them that this plugin would have spared, when they leave
 * the server or the plugin stops, would come back into a fall that nothing spares any more. So what was to be spared
 * is written on them, as a number of blocks and for how long, and {@link Stage} spares that fall when they are back.
 * No effect is given and nothing about them is changed: the server keeps how far they have fallen so far, and that
 * counts as it would have.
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
        /** Whether the player looks from elsewhere on an item's account, and so can come down nowhere meanwhile. */
        boolean away(Player player);
        /** A fall is spared for this many ticks from when it begins, counted while they move: see {@link #spare}. */
        int SPARED_FOR = 400;
        /**
         * Whether the player is down: standing, with no fall behind them, on something that is there. The server's
         * own note of the ground is not enough: it also sets it from a step it tries for them each tick, so in the
         * last blocks of a fall, or hanging a little above a ledge, it reads as standing until their game speaks again.
         */
        boolean down(Player player);
        /**
         * Kept with the player for when they are here again: a fall of up to that many blocks is not to hurt them,
         * for that many ticks more. Whatever spares a fall is forgotten when they leave or the plugin stops, and they
         * come back into the same fall, with how far they have fallen so far as the game kept it.
         */
        void owe(Player player, double fall, long ticks);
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
            boolean landed = !gone && aloft && server.grounded(player);
            // In water, in lava and on a ladder nobody glides. That is not the ground: whoever only passes through, as
            // through a waterfall, is let go of in the air like anyone else.
            boolean caught = !gone && server.caught(player);
            // Folded by something that asks nobody: another plugin, or a state the game does not glide in.
            boolean folded = aloft && !player.isGliding() || player.isFlying();
            if (!gone && !landed && !caught && !folded && now < glide.until && !player.isInsideVehicle()) {
                if (now % 2 == 0) server.spark(player, player.getLocation());
                if ((now - glide.since) % 20 == 0) server.moved(player, LANDING);
                continue;
            }
            each.remove();
            if (gone) continue;
            server.moved(player, LANDING);
            // Whoever is not on the ground was let go of; they did not jump. The way down does not hurt.
            if (!landed && !server.grounded(player)) server.spare(player, ANY);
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
        // A spring's minute does not run on one who looks from elsewhere: they can land nowhere, and are put back into the fall they left.
        for (var spring : springs.values()) if (now <= spring.until && server.away(spring.player)) spring.until++;
        if (now % 20 == 0) springs.values().removeIf(spring -> now > spring.until || !spring.player.isOnline());
    }
    /** Whether a fall of any length is spared the player by what is kept here: a glide lets them go into one, and a spring waits for the landing. */
    private boolean owed(Player player) { return sprung(player) > 0 || glides.containsKey(player.getUniqueId()); }
    /** A fall of any length, as far as anything here spares one. */
    static final double ANY = 512;
    /**
     * Kept with the player, if they have a fall before them that was spared up to {@code spared} blocks for another
     * {@code ticks}. Nothing is measured here: when they are back the fall is spared as it would have been, up to
     * that length and for that time and no further, so leaving makes no fall harmless that staying would not have.
     */
    private void owe(Player player, double spared, long ticks) {
        if (spared <= 0 || ticks <= 0 || player.isDead() || player.isFlying() || server.down(player)) return;
        server.owe(player, Math.min(ANY, spared), ticks);
    }
    private void owe(Player player, Spared spared) {
        // What is kept here spares any fall, for as long as a fall is spared from when it begins: they are let go of now.
        if (owed(player)) owe(player, ANY, Server.SPARED_FOR);
        else if (spared != null) owe(player, spared.fall, spared.ticks);
    }
    /** A fall spared a player by whoever calls: up to how many blocks, and for how many ticks more. */
    public record Spared(double fall, long ticks) { }
    /** The player died or changed worlds: nothing of theirs goes on. */
    void gone(Player player) { glides.remove(player.getUniqueId()); springs.remove(player.getUniqueId()); }
    /**
     * The player leaves the server. One with a fall before them that was to be spared, by what is kept here or, as
     * {@code spared} says, by whoever calls (null for nothing), is back in the air when they return: what was to be
     * spared is kept with them until then.
     */
    void left(Player player, Spared spared) {
        owe(player, spared);
        gone(player);
    }
    /** The plugin stops. Whoever has a fall before them that was to be spared, those in {@code spared} by whoever calls among them, has that kept with them for when it runs again. */
    void stop(Map<Player, Spared> spared) {
        var up = new java.util.LinkedHashMap<Player, Spared>(spared);
        for (var glide : glides.values()) up.putIfAbsent(glide.player, null);
        for (var spring : springs.values()) up.putIfAbsent(spring.player, null);
        up.forEach((player, theirs) -> { if (player.isOnline()) owe(player, theirs); });
        glides.clear(); springs.clear();
    }
}
