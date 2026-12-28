package obtuseloot.abilities.verbs;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a verb changes of a body through the game's own measures of it (2026-12-27): how much it weighs, how well
 * its feet hold the ground and how far its hands reach. All are numbers the game keeps for every creature and tells
 * every game that sees it, so whoever is changed moves and clicks as their own game expects, and nothing here moves
 * anybody.
 *
 * <p>A change does not jump: it eases there and back in a little over half a second. It ends by itself, and at once
 * when its body dies, leaves or is no longer there, or the plugin stops. Nothing of it is saved with a body: the
 * game forgets it when a server stops, however it stops.
 *
 * <p>Whoever weighs less comes down unhurt for as long as that lasts, as under the game's own slow falling. When the
 * weight is back the fall begins anew: how far they fell while light no longer counts, and what is still below them
 * counts as any fall does.
 *
 * <p>As with {@link Stage}, nothing here decides whether something may begin: whoever calls has asked.
 */
public final class Measures {
    /** A measure of a body, and what it is when nothing has changed it. */
    public enum Kind {
        /** How many times its own weight the body weighs. */
        WEIGHT(1, true),
        /** How many blocks further than its own its hands reach a block. */
        REACH(0, false),
        /** How much of its hold on the ground the body has: at a twentieth every block is as ice to it. */
        GRIP(1, true),
        /** How many blocks higher than by itself the body steps up without a jump. */
        STRIDE(0, true),
        /** How many blocks further back than its own a player's view from behind stands. Only their own game shows it. */
        VIEW(0, false);
        final double own;
        /** Whether a change of it changes how the body moves, for as long as it lasts. */
        final boolean moves;
        Kind(double own, boolean moves) { this.own = own; this.moves = moves; }
    }
    /** What begins and ends here, for whoever shows and sounds it. */
    public enum Cue { LIGHT, HEAVY, WEIGHT_BACK, REACHING, REACH_BACK, SLICK, GRIP_BACK, STRIDING, STRIDE_BACK, DRAWN_BACK, VIEW_BACK }

    /** What only a running server can do. Tests supply their own. */
    public interface Server {
        /** Shown and sounded for whoever is near the body. */
        void cue(LivingEntity body, Cue cue);
        /** One particle at the body's feet, as of a trail, while that measure of it is changed. */
        void spark(LivingEntity body, Kind kind);
        /** Whether the body has that measure at all. */
        boolean has(LivingEntity body, Kind kind);
        /** Whether the body is there to be changed: alive, where the server keeps it, and online if it is a player. */
        boolean there(LivingEntity body);
        /** Sets the measure: its own again at {@link Kind#own}. Only what this plugin added is ever taken away. */
        void set(LivingEntity body, Kind kind, double value);
        /** While this is on, no fall hurts the body. */
        void unhurt(LivingEntity body, boolean on);
        /** The fall the body is in begins anew: how far it has fallen so far no longer counts. */
        void anew(LivingEntity body);
        /**
         * This plugin changes how the body moves for about that many ticks from now. Said for the body if it is a
         * player, and for every player who rides it: a ridden creature is moved by its rider's own game, with the
         * creature's measures.
         */
        void moved(LivingEntity body, int ticks);
        /** No fall of up to that many blocks hurts the player for that many ticks, wherever they are meanwhile: kept for them if they leave. */
        void spare(Player player, double fall, long ticks);
        /** How high the body is, in blocks. */
        double height(LivingEntity body);
        /** Whether the body is a player who crouches now. */
        boolean crouched(LivingEntity body);
    }

    /** A change takes this many ticks, so that it is seen and felt to happen. */
    static final int EASE = 12;
    /** A change of how a player moves is marked this far ahead, again every second while it lasts and once more when it ends. */
    static final int AHEAD = 60;
    /** A change of reach is marked this long, as a change of size is: what the player does next is not what it was. */
    static final int CHANGE = 40;
    /** How fast a body of its own weight falls at the most, in blocks a tick: the game's pull on it against the air's drag. */
    static final double FALLS = 0.08 * 0.98 / 0.02;
    /** What the air leaves of a body's fall from one tick to the next. */
    static final double DRAG = 0.98;

    private record Key(UUID id, Kind kind) { }
    private static final class Lent {
        final LivingEntity body;
        final Kind kind;
        double timed, kept, from, goal, shown;
        /** What was wanted when its beginning or end was last shown: a crouch between the two is shown to nobody. */
        double said;
        long until = -1, began;
        /** Whether falls do not hurt the body on this one's account. */
        boolean soft;
        /** For a lighter player: how high they were a tick ago, and how far they came down in that tick (less than nothing while they rise). */
        double at = Double.NaN, fell;
        Lent(LivingEntity body, Kind kind) { this.body = body; this.kind = kind; timed = kept = from = goal = shown = said = kind.own; }
        /** What is wanted now. A reach that runs out and one that is worn do not add up: the longer has its way. */
        double wanted() {
            if (until < 0) return kept;
            return kind == Kind.REACH || kind == Kind.VIEW ? Math.max(timed, kept) : timed;
        }
    }

    private final Server server;
    private final Map<Key, Lent> lent = new LinkedHashMap<>();
    private long now;
    Measures(Server server) { this.server = server; }

    /** Whether that measure of the body could be changed at all. */
    public boolean has(LivingEntity body, Kind kind) { return server.there(body) && server.has(body, kind); }
    /** Whether a change that runs out is on that measure of the body now. One at a time: a second has nothing to add. */
    public boolean changed(LivingEntity body, Kind kind) {
        var held = lent.get(new Key(body.getUniqueId(), kind));
        return held != null && held.until >= 0;
    }
    /** For that many ticks. What a worn item keeps up waits meanwhile, or goes on if it is the longer reach. */
    public void lend(LivingEntity body, Kind kind, double value, long ticks) {
        if (!has(body, kind) || ticks <= 0) return;
        var held = lent.computeIfAbsent(new Key(body.getUniqueId(), kind), first -> new Lent(body, kind));
        held.timed = value; held.until = now + ticks;
    }
    /**
     * What was lent for a time is over now, and goes as it would have gone when its time was up: eased back, shown
     * and sounded. For a creature that turned on a player while it strode.
     */
    public void end(LivingEntity body, Kind kind) {
        var held = lent.get(new Key(body.getUniqueId(), kind));
        if (held != null && held.until >= 0) { held.until = -1; held.timed = kind.own; }
    }
    /** For as long as an item is worn. Of two that want one, whoever calls has chosen; each takes back only its own. */
    public Runnable keep(Player player, Kind kind, double value) {
        var key = new Key(player.getUniqueId(), kind);
        lent.computeIfAbsent(key, first -> new Lent(player, kind)).kept = value;
        return () -> { var held = lent.get(key); if (held != null && held.kept == value) held.kept = kind.own; };
    }

    void tick() {
        now++;
        for (var each = lent.values().iterator(); each.hasNext();) {
            var held = each.next();
            var body = held.body;
            if (!server.there(body)) { own(held, false); each.remove(); continue; }
            if (held.until >= 0 && now >= held.until) held.until = -1;
            if (held.kind == Kind.WEIGHT && held.soft && body instanceof Player) {
                double high = server.height(body);
                held.fell = Double.isNaN(held.at) ? 0 : Math.clamp(held.at - high, -FALLS, FALLS);
                held.at = high;
            } else held.at = Double.NaN;
            // The game holds a crouching player back from every drop higher than their step. A higher step would have
            // them walk off the ledges it kept them on, so whoever crouches steps as they always did, and at once.
            boolean crouched = held.kind == Kind.STRIDE && server.crouched(body);
            double want = crouched ? held.kind.own : held.wanted();
            boolean turns = want != held.goal;
            if (turns) {
                held.from = held.shown; held.goal = want; held.began = crouched ? now - EASE : now;
                // Lighter: no fall hurts from the moment it begins. Heavier, or its own again: falls are what they were.
                if (held.kind == Kind.WEIGHT && want < 1 && !held.soft) { held.soft = true; server.unhurt(body, true); }
            } else if (crouched && held.shown != held.goal) held.began = now - EASE;   // crouching while it eases out: their own at once all the same
            // Its beginning and its end are shown and sounded. A crouch in between is neither: whoever taps the key
            // would otherwise sound it to everybody near, twenty times a second and for nothing.
            double wanted = held.wanted();
            if (wanted != held.said) {
                held.said = wanted;
                server.cue(body, switch (held.kind) {
                    case WEIGHT -> wanted == 1 ? Cue.WEIGHT_BACK : wanted < 1 ? Cue.LIGHT : Cue.HEAVY;
                    case REACH -> wanted == 0 ? Cue.REACH_BACK : Cue.REACHING;
                    case GRIP -> wanted == 1 ? Cue.GRIP_BACK : Cue.SLICK;
                    case STRIDE -> wanted == 0 ? Cue.STRIDE_BACK : Cue.STRIDING;
                    case VIEW -> wanted == 0 ? Cue.VIEW_BACK : Cue.DRAWN_BACK;
                });
            }
            // Where a player's view stands changes nothing about how they move or what they reach: nobody is told to expect anything.
            if (turns && held.kind != Kind.VIEW) server.moved(body, held.kind.moves ? AHEAD : CHANGE);
            if (held.shown != held.goal) {
                double done = Math.min(1, (now - held.began) / (double) EASE);
                held.shown = done >= 1 ? held.goal : held.from + (held.goal - held.from) * done * done * (3 - 2 * done);
                server.set(body, held.kind, held.shown);
                // The weight is back, or heavier than its own: what was fallen while light no longer counts, and falls hurt again.
                if (held.shown == held.goal && held.soft && held.goal >= 1) { held.soft = false; server.unhurt(body, false); server.anew(body); }
            }
            if (held.kind.moves && held.shown != held.kind.own) {
                if ((now - held.began) % 20 == 0 && now != held.began) server.moved(body, AHEAD);
                if (now % 6 == 0) server.spark(body, held.kind);
            }
            if (held.shown == held.kind.own && held.goal == held.kind.own && held.kept == held.kind.own && held.until < 0) each.remove();
        }
    }
    /**
     * Everything is its own again at once, and nothing of ours is left on anybody. A player who was lighter has what
     * that still spared them kept, as one who leaves has.
     */
    void stop() {
        for (var held : lent.values()) { owe(held); own(held, server.there(held.body)); }
        lent.clear();
    }
    /**
     * The body died or went to another world: every change that runs out is over at once. Whoever is still alive goes
     * on from where they are, so their fall begins anew. What an item keeps up is not let go of here: whoever keeps
     * track of worn items does that, and until they do it comes again by itself.
     */
    public void ended(LivingEntity body) {
        for (Kind kind : Kind.values()) {
            var key = new Key(body.getUniqueId(), kind);
            var held = lent.get(key);
            if (held == null) continue;
            own(held, server.there(body));
            held.until = -1; held.timed = kind.own;
            if (held.kept == kind.own) lent.remove(key);
        }
    }
    /**
     * The player leaves the server. One who was lighter would have come down unhurt for as long as that had left: so
     * much is kept for them, as far as they could have come down in that time and no further, so that leaving makes
     * no fall harmless that staying would not have, and none harmful either.
     */
    public void left(Player player) {
        var weight = lent.get(new Key(player.getUniqueId(), Kind.WEIGHT));
        if (weight != null) owe(weight);
        ended(player);
    }
    private void owe(Lent held) {
        if (held.kind != Kind.WEIGHT || !held.soft || held.until < 0 || held.timed >= 1 || !(held.body instanceof Player player) || !server.there(player)) return;
        long left = held.until - now;
        if (left <= 0) return;
        // The game's own arithmetic: each tick a falling body comes down what it did the tick before and its pull more,
        // less what the air takes, up to the fastest its weight falls. Summed over the ticks left, from how fast it
        // was coming down when it left; one that was rising is owed that much less.
        double most = FALLS * held.timed;
        double fall = most * left + (held.fell - most) * (DRAG / (1 - DRAG)) * (1 - Math.pow(DRAG, left));
        if (fall > 0) server.spare(player, fall, left);
    }
    /** What a worn item keeps that measure of the player at; its own when nothing does. */
    public double kept(Player player, Kind kind) {
        var held = lent.get(new Key(player.getUniqueId(), kind));
        return held == null ? kind.own : held.kept;
    }

    /** Its own measure again, without easing. {@code falling}: the body goes on where it is, so its fall begins anew. */
    private void own(Lent held, boolean falling) {
        if (held.shown != held.kind.own) server.set(held.body, held.kind, held.kind.own);
        if (held.soft) { server.unhurt(held.body, false); if (falling) server.anew(held.body); }
        if (falling && held.kind.moves && held.shown != held.kind.own) server.moved(held.body, AHEAD);
        // Nothing is said of an end like this one, and what comes back afterwards (a worn reach in the next world) is said as a beginning.
        held.shown = held.goal = held.said = held.kind.own; held.soft = false;
    }
}
