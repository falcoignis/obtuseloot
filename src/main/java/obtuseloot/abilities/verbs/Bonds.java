package obtuseloot.abilities.verbs;

import obtuseloot.movement.Moved;
import obtuseloot.movement.Thrown;
import obtuseloot.protection.Ask;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Boss;
import org.bukkit.entity.ComplexLivingEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * What a verb joins for a while: a creature to the shoulders that carry it, a rider to legs that are not theirs, a
 * creature to a line, a hunter to a likeness, a shot to its holder's eyes, loose things to a place, a light and flowers
 * to where somebody walks. Each begins and ends where it can be seen, ends by itself, and ends at once when its holder
 * leaves, dies or changes worlds, or the plugin stops.
 *
 * <p>Nothing here stays in the world when a server stops without warning. A likeness is not saved, light and flowers
 * are only shown and never set, and a line or a pull is nothing but this class remembering it. Two things the game
 * itself keeps: a rider who is still mounted is saved with their mount, as on any horse, and gets off by sneaking; and
 * a creature on somebody's shoulders is, like every passenger, not saved on its own while it rides.
 *
 * <p>As with {@link Stage}, nothing here decides whether something may begin: whoever calls has asked. What goes on
 * asking while it lasts says so where it does.
 */
public final class Bonds {
    /** What begins and ends here, for whoever shows and sounds it. */
    public enum Cue { LIFTED, SET_DOWN, MOUNTED, DISMOUNTED, TIED, LOOSED, LURE, LURE_GONE, RECALLED, GUIDED, GUIDE_OVER, GATHER, GATHERING, GATHER_OVER, LIT, DARK, BLOOM, WILT, SKY, SKY_OVER, TINT, TINT_OVER, MARKED, MARK_OVER, WINDOW, WINDOW_OVER, HUSHED, HUSH_OVER, BENCH, GAUGED, DOUSED, SOAKED, DYED, CAMPED, CAMP_OVER, WOKE, PEALED, RESTED, SEATED, ROSE, KEPT_YOUNG, GROWS_ON, STASHED, TRAIL, TRAIL_OVER, COURTED, LAUNCHED, SUNK, POSED, AT_EASE }

    /** What only a running server can do. Tests supply their own. */
    public interface Server {
        /** Shown and sounded for whoever is near and may know the player is there. */
        void cue(Player source, Location at, Cue cue, double tall);
        /** Whether nothing is open before the player's eyes and they are up and about: something of ours may open. */
        boolean free(Player player);
        /** One of the game's own benches opens before the player, as if they stood at one; false when it did not. */
        boolean bench(Player player, String kind);
        /** Whether that bench is what is open before the player now. */
        boolean benched(Player player, String kind);
        /** What is open before the player closes, as if they had closed it. */
        void shut(Player player);
        /** How much of its full health the creature has, from 0 to 1. */
        double hale(LivingEntity body);
        /**
         * A bar at the top of the viewer's screen under the creature's name, filled that much, from 0 to 1. One at a
         * time: it takes the place of the one that stood there, and one that stands for the same creature only changes.
         */
        void gauge(Player viewer, LivingEntity of, double share);
        /** The viewer's bar is gone, if there was one. */
        void ungauge(Player viewer);
        /**
         * The fires burning in the open within that many blocks of the player, the nearest first and no more than
         * {@link #FIRES}: flames on the ground and on walls. Nothing that is kept in a hearth, a lamp or a candle.
         */
        List<Block> burning(Player player, int wide);
        /** That fire is out, if it still burned; false when it no longer did. */
        boolean douse(Block fire);
        /** Bells within reach of the player that hang still, the nearest first and never more than {@link Bonds#BELLS}. */
        List<Block> bells(Player player, int wide);
        /** The bell is rung as that player's hand rings it. False where another plugin called it off, or it is no bell any more. */
        boolean ring(Player player, Block bell);
        /** How long the player has gone without sleep, in ticks, as the game counts it for what comes for the sleepless. */
        int awake(Player player);
        /** That count is set. */
        void rested(Player player, int awake);
        /** A seat of the plugin's own where the player stands, with the player on it. Null where the game or another plugin would not have it. */
        Entity seat(Player player);
        /**
         * Whether the player's body can be sat down where it is. Seated, it is upright and six tenths of a block
         * lower: so only somebody who stands upright (whoever crawls under a ceiling would have their eyes in it) and
         * is in no water (their eyes might come under it).
         */
        boolean upright(Player player);
        /** Whether the player sits on that seat still. */
        boolean seated(Player player, Entity seat);
        /** The seat is gone; whoever sat on it stands where it was. */
        void unseat(Entity seat);
        /**
         * The farmland within that many blocks of the player that is not as wet as it gets, the nearest first and no
         * more than {@link #PLOTS}. Only ground that is there already: looking never makes the world fetch any.
         */
        List<Block> dry(Player player, int wide);
        /** That plot is as wet as it gets; false when it was already, is farmland no more, or another plugin would not have it. */
        boolean soak(Block plot);
        /**
         * Whether a hand with that dye could colour the creature for this player and it has another colour now: a
         * sheep that is not shorn, or a wolf or a cat that is the player's own.
         */
        boolean dyeable(Player by, LivingEntity body, String colour);
        /** Its wool or its collar takes the colour; false when another plugin would not have it. */
        boolean dye(Player by, LivingEntity body, String colour);
        /**
         * Whether the game's golden dandelion would do that to the creature in a hand: it is young, of a kind that
         * can be kept young, and keeps it by the game's own means; and, by {@code way}, growing still ("young"), kept
         * young already ("grow"), or either.
         */
        boolean keepable(Player by, LivingEntity body, String way);
        /**
         * The creature is kept young if it was growing, or grows on if it was kept: true for kept young, false for
         * growing on, null when another plugin would not have it or nothing changed.
         */
        Boolean keep(Player by, LivingEntity body);
        /** The player's own ender chest opens before them; false when it did not. */
        boolean stash(Player player);
        /** Whether a hand with the right food would put the animal in the mood now, and something could come of it. */
        boolean courtable(org.bukkit.entity.Animals body);
        /** The others of its kind within {@link #COURTING} blocks of the animal for whom that holds too. */
        List<org.bukkit.entity.Animals> mates(org.bukkit.entity.Animals body);
        /** The animal is in the mood on the player's account; false when another plugin would not have it. */
        boolean court(Player by, org.bukkit.entity.Animals body);
        /** Where a boat would lie at the top of the open water somebody swims in, no more than that many blocks over the one their feet are in; null where they do not or it has no room. */
        Location afloat(Player player, int under);
        /** A boat of the plugin's own there, with the player in it. Null where the game or another plugin would not have it. */
        Entity boat(Player player, Location at, String wood);
        /** The boat is gone; whoever was in it is where it was. */
        void sink(Entity boat);
        /** The armor stands within that many blocks a hand could arrange. */
        List<org.bukkit.entity.ArmorStand> stands(Player player, int wide);
        /** How the stand stands: head, body, left arm, right arm, left leg, right leg, three angles each, in degrees. */
        double[] posture(org.bukkit.entity.ArmorStand stand);
        void posture(org.bukkit.entity.ArmorStand stand, double[] angles);
        /**
         * The stand is about to turn into a pose: it is given arms if it has none, and how it stood before is kept with
         * it. "Before" is what it was when no pose of an ability's was on it: not another item's pose, nor half a turn.
         */
        void strike(org.bukkit.entity.ArmorStand stand, double[] pose, boolean turning);
        /** How it stood before it struck a pose; how the game sets one up where nothing is known. */
        double[] before(org.bukkit.entity.ArmorStand stand);
        /** It stands as it did before: that is forgotten, and arms it was given are taken back if its hands are empty. */
        void eased(org.bukkit.entity.ArmorStand stand);
        /** Whether the player rides something: a boat, a saddle, a seat. */
        boolean borne(Player player);
        /** One small light at that place, for that player's eyes alone; the brighter one is the one that runs back. */
        void crumb(Player viewer, Location at, boolean bright);
        /**
         * Whether somebody could stand at that place and come to no harm by standing there: its world is there,
         * ground under it, room for a body, and nothing in it or under it that burns, drowns or stings.
         */
        boolean restful(Location place);
        /** Whether the player stands on their own feet on the ground: not riding, flying, gliding or swimming. */
        boolean afoot(Player player);
        /** A wisp of smoke at that place, for that player's eyes alone. */
        void wisp(Player viewer, Location at);
        /** How far the player is from that place; endlessly far when it lies in another world, or in one that is gone. */
        double apart(Player player, Location place);
        /** A line of particles from one place to another. */
        void line(Player source, Location from, Location to, Cue as);
        /** One particle, as of a trail. */
        void spark(Player source, Location at);
        /** Whoever is near enough to see what is shown there on the player's account, the player among them. */
        Collection<Player> near(Player source, Location at);
        /** Everybody on the server. */
        Collection<? extends Player> players();
        /** Whether the player has an ability on that goes back to where they stood. */
        boolean remembers(Player player);
        /** A likeness of the player that nothing can hurt and no stopped server keeps; null when there can be none. */
        LivingEntity likeness(Player of, Location at);
        /** Takes the player there as an ender pearl would; false when something refused. */
        boolean put(Player player, Location spot);
        /** Whether nothing is in that block. */
        boolean air(Location at);
        /** Whether a small plant could stand in that block: nothing in it, soil beneath. */
        boolean soil(Location at);
        /** Whether a creature could be set down in that block. */
        boolean open(Location at);
        /** Shows the viewer a light of that level in that block. Nothing in the world changes. */
        void light(Player viewer, Location at, int level);
        /** Shows the viewer that plant in that block. Nothing in the world changes. */
        void plant(Player viewer, Location at, String what);
        /** Shows the viewer what is really in that block. */
        void real(Player viewer, Location at);
        /** The time of day in the world the player is in, 0 to 23,999. */
        long hour(Player player);
        /** Shows the viewer the sky as at that time of day; null gives them the world's own sky again. Nothing in the world changes. */
        void sky(Player viewer, Long hour);
        /** Whether something else already shows the player a sky of their own. It is theirs to keep. */
        boolean skyTaken(Player player);
        /**
         * Reddens the edges of the viewer's sight that much, more than 0 and less than 1, where they stand now; null
         * gives them the world's own border again. Nothing in the world changes, and the border stays where it is.
         */
        void tint(Player viewer, Double depth);
        /** Whether something else already shows the player a border of their own. It is theirs to keep. */
        boolean tintTaken(Player player);
        /** Whether the border of the world the player is in has grown, shrunk or shifted a moment ago. */
        boolean borderMoves(Player player);
        /** Whether the player has a locator bar that could show anything: the world lets it, and their own reach for it is not nothing. */
        boolean bar(Player player);
        /**
         * A thing there that nobody sees, hears or can touch, that no stopped server keeps, and that only the viewer's
         * game is told of; null when there can be none. It shows nowhere yet, and in that color once it does.
         */
        LivingEntity dot(Player viewer, Location at, String color);
        /** From now on it shows on the locator bar of whoever's game is told of it, from that many blocks off. */
        void shine(LivingEntity dot, double far);
        /** It is there now, if it could be brought there. */
        boolean move(LivingEntity dot, Location to);
        /** It is out of the world, wherever it was and whether or not the world there is awake. */
        void undot(LivingEntity dot);
        /** Whether that is dead and not merely out of sight: killed, or a player who left. One the world put away with its ground is not. */
        boolean slain(Entity thing);
        /** The same creature as the world has it now, when the world put it away and took it out again meanwhile; null while it is put away. */
        Entity again(Entity thing);
        /** Whether the world there is awake: things that stand there live from tick to tick. */
        boolean lively(Location at);
        /**
         * Whether the viewer is to learn nothing of where that is: they may not see it, it is unseen, or it is a
         * player the game itself would show on no bar from where the viewer stands (crouching, unseen, under a head,
         * looking on, or farther off than they are let show).
         */
        boolean hidden(Player viewer, Entity thing);
        /**
         * Whether that block is a wall to see through: a whole block that lets no light by, keeps nothing inside,
         * stands and carries a walker exactly as the game's unseen block does, and has something other than a wall on
         * at least one side. One walled in on every side is one a server may have told no game the truth of (ore is
         * hidden so), and taking a window back would tell it.
         */
        boolean wall(Location at);
        /** Shows the viewer nothing in those blocks, which stand as they stood. Nothing in the world changes. */
        void unseen(Player viewer, Collection<Location> at);
        /** Shows the viewer what is really in those blocks. */
        void real(Player viewer, Collection<Location> at);
        /** The block the player is breaking now, or null. */
        Location digs(Player player);
    }

    private static Bonds live;
    /** Null where there is no server: then none of these verbs can do anything. */
    public static Bonds live() { return live; }
    /** Whatever an earlier one kept up ends first. */
    public static Bonds start(Server server) {
        if (live != null) live.stop();
        live = new Bonds(server);
        return live;
    }

    private final Server server;
    private long now;
    private Bonds(Server server) { this.server = Objects.requireNonNull(server); }

    public void tick() {
        now++;
        carries(); rides(); tethers(); lures(); guides(); gathers(); lanterns(); strewn(); skies(); tints(); marks(); panes(); hushes(); grinds(); gauges(); camping(); sittings(); boats(); trails(); poses();
        if (now % 20 == 0) remember();
    }
    /** Everything ends as it would have ended by itself, and nothing is left shown. */
    public void stop() {
        for (var carry : List.copyOf(carries.values())) setDown(carry);
        for (var ride : List.copyOf(rides.values())) dismount(ride);
        for (var tether : List.copyOf(tethers.values())) loose(tether);
        for (var lure : List.copyOf(lures.values())) fade(lure);
        for (var pull : List.copyOf(pulls.values())) settle(pull);
        for (var light : lights.values()) dark(light);
        for (var patch : strewn) wilt(patch);
        for (var sky : skies.values()) if (sky.shown >= 0 && sky.player.isOnline()) server.sky(sky.player, null);
        for (var tint : tints.values()) if (tint.ours && tint.player.isOnline()) server.tint(tint.player, null);
        for (var mark : List.copyOf(marks.values())) unmark(mark, false);
        for (var pane : List.copyOf(panes.values())) shut(pane, false);
        // A grindstone opened here would stay open wherever its holder went, with nobody left to close it.
        for (var grind : List.copyOf(grinding.values())) if (grind.player().isOnline() && server.benched(grind.player(), GRINDSTONE)) server.shut(grind.player());
        for (var gauge : gauges.values()) if (gauge.player.isOnline()) server.ungauge(gauge.player);
        for (var seat : List.copyOf(seats.values())) rise(seat, false);
        launches.clear();
        for (var skiff : List.copyOf(skiffs.values())) sink(skiff, false);
        adrift();
        for (var turn : turning.values()) if (turn.stand.isValid()) finish(turn);
        turning.clear();
        lights.clear(); strewn.clear(); guided.clear(); stood.clear(); skies.clear(); tints.clear(); hushes.clear(); grinding.clear(); gauges.clear(); camps.clear(); woken.clear(); trails.clear();
        if (live == this) live = null;
    }
    /** The player died or went to another world: what was going on about them is over; what their item keeps up is not. */
    public void ended(Player player) {
        UUID id = player.getUniqueId();
        var carry = carries.get(id); if (carry != null) setDown(carry);
        var ride = rides.get(id); if (ride != null) dismount(ride);
        var tether = tethers.get(id); if (tether != null) loose(tether);
        var lure = lures.get(id); if (lure != null) fade(lure);
        var pull = pulls.get(id); if (pull != null) settle(pull);
        guided.values().removeIf(shot -> shot.player.equals(player));
        stood.remove(id);
        strewn.removeIf(patch -> { if (!patch.player.equals(player)) return false; wilt(patch); return true; });
        var mark = marks.get(id); if (mark != null) unmark(mark, false);
        var pane = panes.get(id); if (pane != null) shut(pane, false);
        if (gauges.remove(id) != null) server.ungauge(player);
        // Whoever died or is elsewhere sits nowhere, and their seat is not left behind.
        var seat = seats.get(id); if (seat != null) rise(seat, false);
        launches.remove(id);
        var skiff = skiffs.get(id);
        // The game may be taking the boat itself to the other world just now, its rider first: it goes when it is there.
        if (skiff != null && !player.getWorld().equals(skiff.boat.getWorld())) { skiffs.remove(id); adrift.add(skiff.boat); }
        else if (skiff != null) sink(skiff, false);
    }
    /**
     * What ends with a death that took place and with another world, and not with a death another plugin called off
     * (a review of round 21: {@link #ended} is called for those too, and whoever lives on where they stand keeps the
     * light and the sky they had). A light that runs out is over and its blocks are taken back; another world has
     * another sky. What an item keeps comes again by itself.
     */
    public void elsewhere(Player player) {
        UUID id = player.getUniqueId();
        var light = lights.get(id);
        if (light != null) { dark(light); light.until = -1; light.timed = 0; if (light.keeps.isEmpty()) lights.remove(id); }
        var sky = skies.get(id);
        if (sky != null) { sky.until = -1; sky.timed = -1; if (sky.shown >= 0 && player.isOnline()) server.sky(player, null); sky.shown = -1; if (sky.keeps.isEmpty()) skies.remove(id); }
    }
    /**
     * Another world has another border, and whoever died sees nothing: a sight made red is clear at once, and what
     * runs out is over. What an item keeps comes again by itself. Apart from {@link #ended}, which is also called for
     * a death another plugin then calls off: whoever lives on keeps the red they had.
     */
    public void sightEnded(Player player) {
        UUID id = player.getUniqueId();
        var tint = tints.get(id);
        if (tint == null) return;
        tint.until = -1; tint.timed = 0;
        if (tint.ours && player.isOnline()) server.tint(player, null);
        tint.ours = false; tint.shown = tint.goal = 0;
        if (tint.keeps.isEmpty()) tints.remove(id);
    }
    /**
     * The player died, and the death took place. A hush that runs out is over, and needs no word to somebody who is
     * dead; what an item keeps goes on when they are back. It is not over in another world, where nothing about it is
     * different, nor by a death another plugin called off: whoever lives on and thinks they are unheard, is.
     */
    public void died(Player player) {
        UUID id = player.getUniqueId();
        var hush = hushes.get(id);
        if (hush != null) { hush.until = -1; hush.on = false; if (hush.keeps == 0) hushes.remove(id); }
        elsewhere(player);
        // The way somebody came ends where they died: one that runs out is over, with no word to somebody who is dead,
        // and one an item keeps begins again from where they are next. Another world wipes the way by itself.
        var trail = trails.get(id);
        if (trail != null) { trail.crumbs.clear(); trail.until = -1; trail.timed = 0; if (trail.keeps.isEmpty()) trails.remove(id); }
    }
    /** The player left the server. */
    public void gone(Player player) {
        ended(player);
        var light = lights.remove(player.getUniqueId());
        if (light != null) dark(light);
        // What others showed them needs no taking back: their game is gone.
        for (var other : lights.values()) other.saw.remove(player);
        skies.remove(player.getUniqueId());
        tints.remove(player.getUniqueId());
        hushes.remove(player.getUniqueId()); grinding.remove(player.getUniqueId());
        // A camp is not kept for somebody who left: it is over, as everything that runs out is.
        camps.remove(player.getUniqueId()); woken.remove(player.getUniqueId());
        trails.remove(player.getUniqueId());
    }
    /** Something hurt the player: nobody fights with a sheep on their shoulders. */
    public void hurt(Player player) {
        var carry = carries.get(player.getUniqueId());
        if (carry != null) setDown(carry);
        // Nor stays seated: they are on their feet at the next tick, not within the blow that hurt them.
        var seat = seats.get(player.getUniqueId());
        if (seat != null) seat.until = now;
    }

    // ------------------------------------------------------------------ carried on the shoulders

    private static final class Carry {
        final Player player; final LivingEntity creature; final long until;
        int x, y, z;
        Carry(Player player, LivingEntity creature, long until) { this.player = player; this.creature = creature; this.until = until; }
    }
    private final Map<UUID, Carry> carries = new HashMap<>();
    public boolean carrying(Player player) { return carries.containsKey(player.getUniqueId()); }
    /** A pair of shoulders takes a sheep, a pig or a villager: nothing much wider or taller than the one who carries, no other player and no boss. */
    public static boolean liftable(LivingEntity creature) {
        if (creature instanceof Player || creature instanceof Boss || creature instanceof ComplexLivingEntity) return false;
        var box = creature.getBoundingBox();
        return box.getWidthX() <= 1.0 && box.getHeight() <= 2.0;
    }
    public void carry(Player player, LivingEntity creature, long ticks) {
        if (carrying(player) || !player.isOnline() || player.isDead() || !creature.isValid() || creature.isInsideVehicle()
                || !creature.getPassengers().isEmpty() || !player.getPassengers().isEmpty()) return;
        // The game's own way of sitting on something, which another plugin may refuse: then nothing is carried.
        if (!player.addPassenger(creature)) return;
        Moved.mark(player, 20);
        var carry = new Carry(player, creature, now + ticks);
        var from = player.getLocation();
        carry.x = from.getBlockX(); carry.y = from.getBlockY(); carry.z = from.getBlockZ();
        carries.put(player.getUniqueId(), carry);
        server.cue(player, from, Cue.LIFTED, player.getHeight());
    }
    private void carries() {
        for (var carry : List.copyOf(carries.values())) {
            Player player = carry.player;
            if (!carry.creature.isValid() || !player.equals(carry.creature.getVehicle())) { carries.remove(player.getUniqueId()); continue; }
            if (now >= carry.until || !player.isOnline() || player.isDead() || player.isSneaking()) { setDown(carry); continue; }
            if (now % 20 != 0) continue;
            // Carried somewhere else, it is asked for again: nobody brings a creature to where they may not tend it.
            var at = player.getLocation();
            if (at.getBlockX() == carry.x && at.getBlockY() == carry.y && at.getBlockZ() == carry.z) continue;
            carry.x = at.getBlockX(); carry.y = at.getBlockY(); carry.z = at.getBlockZ();
            if (!Ask.tend(player, carry.creature)) setDown(carry);
        }
    }
    private void setDown(Carry carry) {
        Player player = carry.player;
        if (carries.remove(player.getUniqueId()) == null || !carry.creature.isValid() || !player.equals(carry.creature.getVehicle())) return;
        player.removePassenger(carry.creature);
        // Beside them, on their right, where there is room; else where they stand.
        var feet = player.getLocation();
        double yaw = Math.toRadians(feet.getYaw());
        var beside = feet.clone().add(-Math.cos(yaw), 0, -Math.sin(yaw));
        var spot = server.open(beside) ? beside : feet;
        carry.creature.teleport(spot);
        carry.creature.setFallDistance(0);
        Moved.mark(player, 20);
        if (player.isOnline()) server.cue(player, spot, Cue.SET_DOWN, carry.creature.getHeight());
    }

    // ------------------------------------------------------------------ riding

    private record Ride(Player player, Mob mount, long until) { }
    private final Map<UUID, Ride> rides = new HashMap<>();
    public boolean riding(Player player) { return rides.containsKey(player.getUniqueId()); }
    /** Any creature that walks by itself, no other player and no boss. */
    public static boolean rideable(Entity creature) {
        return creature instanceof Mob && !(creature instanceof Boss) && !(creature instanceof ComplexLivingEntity);
    }
    public void ride(Player player, Mob mount, long ticks) {
        if (riding(player) || !player.isOnline() || player.isDead() || player.isInsideVehicle() || !mount.isValid() || mount.isInsideVehicle()
                || !mount.getPassengers().isEmpty()) return;
        // Mounting is the game's own, and so is getting off by sneaking. Marked for as long as it lasts.
        Long marked = Moved.marked(player);
        Moved.mark(player, (int) Math.min(Integer.MAX_VALUE - 40, ticks) + 20);
        if (!mount.addPassenger(player)) { Moved.back(player, marked); return; }
        rides.put(player.getUniqueId(), new Ride(player, mount, now + ticks));
        server.cue(player, mount.getLocation(), Cue.MOUNTED, mount.getHeight());
    }
    private void rides() {
        for (var ride : List.copyOf(rides.values())) {
            Player player = ride.player;
            // Got off as anybody gets off a horse, or was thrown.
            if (!ride.mount.isValid() || !player.isOnline() || !ride.mount.equals(player.getVehicle())) {
                rides.remove(player.getUniqueId());
                if (player.isOnline()) { Moved.mark(player, 20); server.cue(player, player.getLocation(), Cue.DISMOUNTED, player.getHeight()); }
                continue;
            }
            if (now >= ride.until) { dismount(ride); continue; }
            if ((ride.until - now) % 5 != 0) continue;
            // It walks where its rider looks: to a point a few blocks along, found by the creature's own way of walking.
            var gaze = player.getLocation().getDirection().setY(0);
            if (gaze.lengthSquared() > 1e-6) ride.mount.getPathfinder().moveTo(ride.mount.getLocation().add(gaze.normalize().multiply(6)), 1.2);
        }
    }
    private void dismount(Ride ride) {
        Player player = ride.player;
        if (rides.remove(player.getUniqueId()) == null) return;
        if (ride.mount.isValid() && ride.mount.equals(player.getVehicle())) ride.mount.removePassenger(player);
        Moved.mark(player, 20);
        if (player.isOnline()) server.cue(player, player.getLocation(), Cue.DISMOUNTED, player.getHeight());
    }

    // ------------------------------------------------------------------ on a line

    /** {@code asked}: the block the creature stood in when its guard was last asked. */
    private record Tether(Player player, LivingEntity creature, double far, long until, int[] asked) { }
    private static int[] block(Location at) { return new int[] {at.getBlockX(), at.getBlockY(), at.getBlockZ()}; }
    private final Map<UUID, Tether> tethers = new HashMap<>();
    /** The line gives this much before it snaps. */
    private static final double SNAPS = 24;
    public boolean tethered(Player player, Entity creature) {
        var tether = tethers.get(player.getUniqueId());
        return tether != null && tether.creature.equals(creature);
    }
    /** One line to a holder: a new one lets the old one go. */
    public void tether(Player player, LivingEntity creature, int far, long ticks) {
        if (!player.isOnline() || player.isDead() || !creature.isValid() || creature.isInsideVehicle()) return;
        var old = tethers.get(player.getUniqueId());
        if (old != null) loose(old);
        tethers.put(player.getUniqueId(), new Tether(player, creature, far, now + ticks, block(creature.getLocation())));
        server.cue(player, creature.getLocation(), Cue.TIED, creature.getHeight());
    }
    private void tethers() {
        for (var tether : List.copyOf(tethers.values())) {
            Player player = tether.player;
            var creature = tether.creature;
            if (now >= tether.until || !creature.isValid() || !player.isOnline() || player.isDead() || !creature.getWorld().equals(player.getWorld())) { loose(tether); continue; }
            Location mine = player.getLocation(), its = creature.getLocation();
            double apart = mine.distance(its);
            if (apart > tether.far + SNAPS) { loose(tether); continue; }
            long left = tether.until - now;
            // Drawn somewhere else, it is asked for again, as a carried one is: a line does not take a creature to
            // where its holder may not tend it.
            if (left % 20 == 0 && !java.util.Arrays.equals(tether.asked, block(its))) {
                System.arraycopy(block(its), 0, tether.asked, 0, 3);
                if (!Ask.tend(player, creature)) { loose(tether); continue; }
            }
            if (left % 4 == 0) server.line(player, mine.clone().add(0, 1, 0), its.clone().add(0, creature.getHeight() / 2, 0), Cue.TIED);
            if (left % 5 != 0 || apart <= tether.far || creature.isInsideVehicle()) continue;
            // Drawn back gently, the more the farther it strayed, and lifted enough to come over the edge of a block.
            var pull = mine.toVector().subtract(its.toVector()).setY(0);
            if (pull.lengthSquared() < 1e-6) continue;
            Thrown.entity(creature, pull.normalize().multiply(Math.min(0.6, 0.25 + 0.05 * (apart - tether.far))).setY(0.15));
        }
    }
    private void loose(Tether tether) {
        if (!tethers.remove(tether.player.getUniqueId(), tether)) return;
        if (tether.creature.isValid() && tether.player.isOnline()) server.cue(tether.player, tether.creature.getLocation(), Cue.LOOSED, tether.creature.getHeight());
    }

    // ------------------------------------------------------------------ a likeness to be hunted

    private static final class Lure {
        final Player player; final LivingEntity likeness; final long until;
        /** Each creature is asked about once. */
        final Map<UUID, Boolean> asked = new HashMap<>();
        Lure(Player player, LivingEntity likeness, long until) { this.player = player; this.likeness = likeness; this.until = until; }
    }
    private final Map<UUID, Lure> lures = new HashMap<>();
    private static final double DRAWS = 16;
    /** Whether that is a likeness left to be hunted: whatever strikes it strikes nothing. */
    public boolean lure(Entity entity) {
        for (var lure : lures.values()) if (lure.likeness.equals(entity)) return true;
        return false;
    }
    /** One likeness to a holder: a new one takes the old one's place. */
    public void lure(Player player, Location at, long ticks) {
        if (!player.isOnline() || player.isDead()) return;
        var old = lures.get(player.getUniqueId());
        if (old != null) fade(old);
        var likeness = server.likeness(player, at);
        if (likeness == null) return;
        var lure = new Lure(player, likeness, now + ticks);
        lures.put(player.getUniqueId(), lure);
        server.cue(player, at, Cue.LURE, player.getHeight());
        draw(lure);
    }
    /**
     * The likeness a creature stays after when it would find the holder again, or null. A creature looks for the
     * nearest player at moments of its own, and one that was drawn can find the holder by that look while the
     * likeness stands: seen on a server, a zombie was after the holder again for a few ticks until the next look
     * round the likeness turned it back. So the finding itself is turned, for as long as the likeness stands. Only
     * a creature that was asked about and may be turned.
     */
    public LivingEntity drawnTo(Mob mob, Player from) {
        var lure = lures.get(from.getUniqueId());
        return lure != null && now < lure.until && lure.likeness.isValid() && Boolean.TRUE.equals(lure.asked.get(mob.getUniqueId())) ? lure.likeness : null;
    }
    /** Whatever is after the holder is after the likeness instead, where the holder may turn it. */
    private void draw(Lure lure) {
        for (Entity near : lure.likeness.getNearbyEntities(DRAWS, DRAWS, DRAWS)) {
            if (!(near instanceof Mob mob) || !mob.isValid() || !lure.player.equals(mob.getTarget())) continue;
            if (lure.asked.computeIfAbsent(mob.getUniqueId(), first -> Ask.harm(lure.player, mob))) mob.setTarget(lure.likeness);
        }
    }
    private void lures() {
        for (var lure : List.copyOf(lures.values())) {
            if (now >= lure.until || !lure.likeness.isValid() || !lure.player.isOnline()) fade(lure);
            else if ((lure.until - now) % 10 == 0) draw(lure);
        }
    }
    private void fade(Lure lure) {
        if (!lures.remove(lure.player.getUniqueId(), lure) || !lure.likeness.isValid()) return;
        if (lure.player.isOnline()) server.cue(lure.player, lure.likeness.getLocation(), Cue.LURE_GONE, lure.likeness.getHeight());
        lure.likeness.remove();
    }

    // ------------------------------------------------------------------ back to where they stood

    /** A place a second, newest first, and no more than this many: enough for the longest way back. */
    private static final int REMEMBERED = 16;
    private final Map<UUID, ArrayDeque<Location>> stood = new HashMap<>();
    /** Only for those who have an ability on that could use it. */
    private void remember() {
        var holders = new HashSet<UUID>();
        for (Player player : server.players()) {
            if (player.isDead() || !server.remembers(player)) continue;
            holders.add(player.getUniqueId());
            var past = stood.computeIfAbsent(player.getUniqueId(), first -> new ArrayDeque<>());
            past.addFirst(player.getLocation());
            while (past.size() > REMEMBERED) past.removeLast();
        }
        stood.keySet().retainAll(holders);
    }
    /** Where the player stood that many seconds ago, or null when nothing here remembers that far back. */
    public Location stood(Player player, int ago) {
        var past = stood.get(player.getUniqueId());
        if (past == null || past.size() <= ago) return null;
        var each = past.iterator();
        Location then = each.next();
        for (int back = 0; back < ago; back++) then = each.next();
        return Objects.equals(then.getWorld(), player.getWorld()) ? then.clone() : null;
    }
    /** From there on they are somebody who has just arrived: what lay before is forgotten. */
    public void recall(Player player, Location spot) {
        var from = player.getLocation();
        if (!server.put(player, spot)) return;
        stood.remove(player.getUniqueId());
        server.line(player, from.clone().add(0, 1, 0), spot.clone().add(0, 1, 0), Cue.RECALLED);
    }

    // ------------------------------------------------------------------ a shot that follows the eye

    private record Guided(Player player, Projectile shot, double turn, long until) { }
    private final Map<UUID, Guided> guided = new HashMap<>();
    /** The holder looks at a point this far along their gaze. */
    private static final double AIMED = 48;
    public void guide(Player player, Projectile shot, int degrees, long ticks) {
        if (!shot.isValid() || !player.isOnline()) return;
        guided.put(shot.getUniqueId(), new Guided(player, shot, Math.toRadians(degrees), now + ticks));
        server.cue(player, shot.getLocation(), Cue.GUIDED, 0);
    }
    private void guides() {
        for (var guide : List.copyOf(guided.values())) {
            var shot = guide.shot;
            Player player = guide.player;
            if (now >= guide.until || !shot.isValid() || shot.isOnGround() || shot instanceof AbstractArrow arrow && arrow.isInBlock()
                    || !player.isOnline() || !shot.getWorld().equals(player.getWorld())) {
                guided.remove(shot.getUniqueId());
                if (shot.isValid() && player.isOnline()) server.cue(player, shot.getLocation(), Cue.GUIDE_OVER, 0);
                continue;
            }
            var going = shot.getVelocity();
            double speed = going.length();
            var eye = player.getEyeLocation();
            var at = shot.getLocation();
            var aim = eye.toVector().add(eye.getDirection().multiply(AIMED)).subtract(at.toVector());
            if (speed > 0.05 && aim.lengthSquared() > 1e-6) shot.setVelocity(turned(going, aim, guide.turn).multiply(speed));
            if ((guide.until - now) % 2 == 0) server.spark(player, at);
        }
    }
    /** The way something goes, turned toward an aim by no more than that angle. Of length one. */
    static Vector turned(Vector going, Vector aim, double most) {
        Vector from = going.clone().normalize(), to = aim.clone().normalize();
        double angle = Math.acos(Math.clamp(from.dot(to), -1, 1));
        if (angle <= most) return to;
        // Straight back there is no shorter way round: any side will do.
        if (angle > Math.PI - 1e-3) { to = from.clone().crossProduct(Math.abs(from.getY()) < 0.9 ? new Vector(0, 1, 0) : new Vector(1, 0, 0)).normalize(); angle = Math.PI / 2; }
        double part = most / angle, sine = Math.sin(angle);
        return from.multiply(Math.sin((1 - part) * angle) / sine).add(to.multiply(Math.sin(part * angle) / sine)).normalize();
    }

    // ------------------------------------------------------------------ loose things drift to a place

    private static final class Pull {
        final Player player; final Location at; final double wide; final long until;
        /** Whoever guards the ground a thing lies on is asked once for each block. */
        final Map<List<Integer>, Boolean> asked = new HashMap<>();
        Pull(Player player, Location at, double wide, long until) { this.player = player; this.at = at; this.wide = wide; this.until = until; }
    }
    private final Map<UUID, Pull> pulls = new HashMap<>();
    /** No more things than this are moved in one go. */
    private static final int MOVED = 64;
    /** One place to a holder: a new one ends the old one. */
    public void gather(Player player, Location at, int wide, long ticks) {
        if (!player.isOnline() || player.isDead()) return;
        var old = pulls.get(player.getUniqueId());
        if (old != null) settle(old);
        pulls.put(player.getUniqueId(), new Pull(player, at, wide, now + ticks));
        server.cue(player, at, Cue.GATHER, 1);
    }
    private void gathers() {
        for (var pull : List.copyOf(pulls.values())) {
            Player player = pull.player;
            if (now >= pull.until || !player.isOnline() || !Objects.equals(pull.at.getWorld(), player.getWorld())) { settle(pull); continue; }
            long left = pull.until - now;
            if (left % 10 == 0) server.cue(player, pull.at, Cue.GATHERING, 1);
            if (left % 4 != 0) continue;
            int moved = 0;
            for (Entity loose : pull.at.getWorld().getNearbyEntities(pull.at, pull.wide, pull.wide, pull.wide)) {
                // Things that lie about and belong to nobody yet. Nothing that lives, and nothing that was built.
                // It reaches through walls, so it takes only from ground where the holder may build: not the harvest
                // or the dropped belongings inside somebody else's claim, drawn out from its edge.
                if (!(loose instanceof Item) && !(loose instanceof ExperienceOrb) || !loose.isValid()) continue;
                var lies = loose.getLocation();
                var way = pull.at.toVector().subtract(lies.toVector());
                double apart = way.length();
                if (apart < 0.8 || apart > pull.wide) continue;
                if (!pull.asked.computeIfAbsent(List.of(lies.getBlockX(), lies.getBlockY(), lies.getBlockZ()), first -> Ask.build(player, lies.getBlock()))) continue;
                var drift = way.multiply(Math.min(0.4, 0.12 + 0.04 * apart) / apart);
                Thrown.entity(loose, drift.setY(Math.max(drift.getY(), 0.1)));
                if (++moved >= MOVED) break;
            }
        }
    }
    private void settle(Pull pull) {
        if (pulls.remove(pull.player.getUniqueId(), pull) && pull.player.isOnline()) server.cue(pull.player, pull.at, Cue.GATHER_OVER, 1);
    }

    // ------------------------------------------------------------------ a light that goes along

    private static final class Light {
        final Player player;
        int timed, level;
        /** What each worn item that keeps a light wants; the brightest has its way, and each takes back only its own. */
        final List<Integer> keeps = new ArrayList<>();
        long until = -1;
        Location at;
        final Set<Player> saw = new HashSet<>();
        Light(Player player) { this.player = player; }
        int kept() { int most = 0; for (int one : keeps) most = Math.max(most, one); return most; }
        int wanted() { return Math.max(kept(), until >= 0 ? timed : 0); }
    }
    private final Map<UUID, Light> lights = new HashMap<>();
    /** Whether a light that runs out is with the player now. */
    public boolean lit(Player player) {
        var light = lights.get(player.getUniqueId());
        return light != null && light.until >= 0;
    }
    public void light(Player player, int bright, long ticks) {
        if (!player.isOnline() || player.isDead()) return;
        var light = lights.computeIfAbsent(player.getUniqueId(), first -> new Light(player));
        boolean dark = light.wanted() == 0;
        light.timed = bright; light.until = now + ticks;
        if (dark) server.cue(player, player.getLocation(), Cue.LIT, player.getHeight());
    }
    /** For as long as an item is worn. Of two that want a light, the brighter has its way. */
    public Runnable keepLight(Player player, int bright) {
        UUID id = player.getUniqueId();
        var light = lights.computeIfAbsent(id, first -> new Light(player));
        boolean dark = light.wanted() == 0;
        light.keeps.add(bright);
        if (dark && player.isOnline()) server.cue(player, player.getLocation(), Cue.LIT, player.getHeight());
        var taken = new boolean[1];
        return () -> { var held = lights.get(id); if (held != null && !taken[0]) { taken[0] = true; held.keeps.remove(Integer.valueOf(bright)); } };
    }
    // ------------------------------------------------------------------ a sky of one's own

    private static final long DAY = 24_000;
    /** How far the sun goes in one tick on its way to where it is wanted: half a day in a second. */
    private static final long SLIDE = 600;
    private static final class Sky {
        final Player player;
        /** What worn items want, the last to come last. */
        final List<Long> keeps = new ArrayList<>();
        long timed = -1, until = -1;
        /** What the player is shown now; -1 while it is the world's own sky. */
        long shown = -1;
        Sky(Player player) { this.player = player; }
        Long wanted() { return until >= 0 ? Long.valueOf(timed) : keeps.isEmpty() ? null : keeps.getLast(); }
    }
    private final Map<UUID, Sky> skies = new HashMap<>();
    /** Whether a sky that runs out is over the player now, or one that is not ours. */
    public boolean skied(Player player) {
        var sky = skies.get(player.getUniqueId());
        return sky != null && sky.until >= 0 || (sky == null || sky.shown < 0) && server.skyTaken(player);
    }
    /** The player alone sees the sky as at that time of day, for a while. What their items keep up waits meanwhile. */
    public void sky(Player player, long hour, long ticks) {
        if (!player.isOnline() || player.isDead()) return;
        var sky = skies.computeIfAbsent(player.getUniqueId(), first -> new Sky(player));
        sky.timed = Math.floorMod(hour, DAY); sky.until = now + ticks;
    }
    /** For as long as an item is worn. Of two that want a sky, the one put on last has its way. */
    public Runnable keepSky(Player player, long hour) {
        UUID id = player.getUniqueId();
        var sky = skies.computeIfAbsent(id, first -> new Sky(player));
        Long kept = Math.floorMod(hour, DAY);
        sky.keeps.add(kept);
        var taken = new boolean[1];
        return () -> { var held = skies.get(id); if (held != null && !taken[0]) { taken[0] = true; held.keeps.remove(kept); } };
    }
    /**
     * The sky is only shown: the world's time is what it was, for everybody else and for everything that grows, sleeps
     * or burns by it. The sun does not jump. It slides to where it is wanted, the short way round, and slides back to
     * where the world has it before the sky is the world's own again. A sky some other plugin shows the player is left
     * as it is: what runs out is dropped, and what an item keeps waits until theirs is the world's again.
     */
    private void skies() {
        for (var each = skies.values().iterator(); each.hasNext();) {
            var sky = each.next();
            Player player = sky.player;
            if (sky.until >= 0 && now >= sky.until) { sky.until = -1; sky.timed = -1; }
            if (!player.isOnline()) { each.remove(); continue; }
            Long want = sky.wanted();
            if (want == null && sky.shown < 0) { each.remove(); continue; }
            if (sky.shown < 0) {
                if (server.skyTaken(player)) { sky.until = -1; sky.timed = -1; if (sky.keeps.isEmpty()) each.remove(); continue; }
                server.cue(player, player.getLocation(), Cue.SKY, player.getHeight());
            }
            long real = Math.floorMod(server.hour(player), DAY);
            long to = want == null ? real : want, from = sky.shown < 0 ? real : sky.shown;
            long gap = Math.floorMod(to - from, DAY);
            if (gap > DAY / 2) gap -= DAY;
            long next = Math.abs(gap) <= SLIDE ? to : Math.floorMod(from + Long.signum(gap) * SLIDE, DAY);
            if (want == null && next == to) {
                server.sky(player, null);
                each.remove();
                server.cue(player, player.getLocation(), Cue.SKY_OVER, player.getHeight());
            } else if (next != sky.shown) {
                server.sky(player, next);
                sky.shown = next;
            }
        }
    }

    // ------------------------------------------------------------------ sight that reddens at its edges

    /** A change of tint takes this many ticks, so that it is seen to come and go. */
    public static final int TINT_EASE = 12;
    private static final class Tint {
        final Player player;
        /** What worn items want, the last to come last. */
        final List<Double> keeps = new ArrayList<>();
        double timed, from, goal, shown;
        long until = -1, began;
        /** Whether the player is shown a border of ours now. */
        boolean ours;
        Tint(Player player) { this.player = player; }
        /** The deeper of what runs out and what is worn. */
        double wanted() { return Math.max(until >= 0 ? timed : 0, keeps.isEmpty() ? 0 : keeps.getLast()); }
    }
    private final Map<UUID, Tint> tints = new HashMap<>();
    /** Whether a tint that runs out is on the player's sight now, or a border that is not ours, or the world's border is on the move: nothing can be begun. */
    public boolean tinted(Player player) {
        var tint = tints.get(player.getUniqueId());
        return tint != null && tint.until >= 0 || (tint == null || !tint.ours) && server.tintTaken(player) || server.borderMoves(player);
    }
    /** How red a worn item keeps the player's sight; 0 when none does. One that runs out and is no deeper has nothing to add. */
    public double keptTint(Player player) {
        var tint = tints.get(player.getUniqueId());
        return tint == null || tint.keeps.isEmpty() ? 0 : tint.keeps.getLast();
    }
    /** The edges of the player's own sight redden that much, for a while. */
    public void tint(Player player, double depth, long ticks) {
        if (!player.isOnline() || player.isDead() || ticks <= 0) return;
        var tint = tints.computeIfAbsent(player.getUniqueId(), first -> new Tint(player));
        tint.timed = depth; tint.until = now + ticks;
    }
    /** For as long as an item is worn. Of two that want it, the one put on last has its way; each takes back only its own. */
    public Runnable keepTint(Player player, double depth) {
        UUID id = player.getUniqueId();
        var tint = tints.computeIfAbsent(id, first -> new Tint(player));
        Double kept = depth;
        tint.keeps.add(kept);
        var taken = new boolean[1];
        return () -> { var held = tints.get(id); if (held != null && !taken[0]) { taken[0] = true; held.keeps.remove(kept); } };
    }
    /**
     * The red is the game's own warning of a world's border near, shown to one player by a border of their own that
     * lies where the world's does: nothing stops them anywhere it did not. It comes and goes over a little more than
     * half a second. It is set again every tick it is shown, since how red it is depends on how far the player stands
     * from the border. A border some other plugin shows the player is left as it is: what runs out is dropped, and
     * what an item keeps waits until theirs is the world's again. A world's border on the move is the game's to show:
     * how fast it comes, and the red that warns of it, is told only to players who have no border of their own. Ours
     * gives way at once and comes again, as it first came, when the world's has stood still a while.
     */
    private void tints() {
        for (var each = tints.values().iterator(); each.hasNext();) {
            var tint = each.next();
            Player player = tint.player;
            if (tint.until >= 0 && now >= tint.until) { tint.until = -1; tint.timed = 0; }
            if (!player.isOnline()) { each.remove(); continue; }
            // Somebody else gave them a border while ours was shown: it is theirs, and ours is over without being taken back.
            if (tint.ours && server.tintTaken(player)) { tint.ours = false; tint.shown = tint.goal = 0; tint.until = -1; tint.timed = 0; }
            boolean moves = server.borderMoves(player);
            if (tint.ours && moves) { server.tint(player, null); tint.ours = false; tint.shown = tint.goal = 0; }
            double want = player.isDead() ? 0 : tint.wanted();
            if (!tint.ours) {
                if (want == 0) { if (tint.keeps.isEmpty()) each.remove(); continue; }
                if (server.tintTaken(player)) { tint.until = -1; tint.timed = 0; if (tint.keeps.isEmpty()) each.remove(); continue; }
                if (moves) continue;
                server.cue(player, player.getLocation(), Cue.TINT, player.getHeight());
                tint.ours = true; tint.shown = tint.goal = 0;
            }
            if (want != tint.goal) { tint.from = tint.shown; tint.goal = want; tint.began = now; }
            if (tint.shown != tint.goal) {
                double done = Math.min(1, (now - tint.began + 1) / (double) TINT_EASE);
                tint.shown = done >= 1 ? tint.goal : tint.from + (tint.goal - tint.from) * done * done * (3 - 2 * done);
            }
            if (tint.shown == 0 && tint.goal == 0) {
                server.tint(player, null);
                tint.ours = false;
                server.cue(player, player.getLocation(), Cue.TINT_OVER, player.getHeight());
                if (tint.keeps.isEmpty() && tint.until < 0) each.remove();
            } else server.tint(player, tint.shown);
        }
    }

    /**
     * The light is a block of light shown where the holder's head is, to them and to whoever is near, whenever nothing
     * else is there. It is never set: the world is as dark as it was, and what was shown is taken back as they move on.
     */
    private void lanterns() {
        for (var each = lights.values().iterator(); each.hasNext();) {
            var light = each.next();
            Player player = light.player;
            if (light.until >= 0 && now >= light.until) { light.until = -1; light.timed = 0; }
            int want = light.wanted();
            if (want == 0 || !player.isOnline()) {
                dark(light);
                each.remove();
                if (player.isOnline()) server.cue(player, player.getLocation(), Cue.DARK, player.getHeight());
                continue;
            }
            Location head = null;
            if (!player.isDead()) {
                var eye = player.getEyeLocation();
                head = new Location(eye.getWorld(), eye.getBlockX(), eye.getBlockY(), eye.getBlockZ());
                if (!server.air(head)) head = null;
            }
            if (!Objects.equals(head, light.at) || want != light.level) { dark(light); light.at = head; light.level = want; }
            if (head == null || !light.saw.isEmpty() && now % 10 != 0) continue;
            // Again every half second, for whoever has come near since.
            for (Player viewer : server.near(player, head)) { server.light(viewer, head, want); light.saw.add(viewer); }
        }
    }
    private void dark(Light light) {
        if (light.at != null) for (Player viewer : light.saw) if (viewer.isOnline() && Objects.equals(viewer.getWorld(), light.at.getWorld())) server.real(viewer, light.at);
        light.saw.clear(); light.at = null;
    }

    // ------------------------------------------------------------------ flowers underfoot

    private record Patch(Player player, List<Location> plants, List<Player> saw, long until) { }
    private final List<Patch> strewn = new ArrayList<>();
    /** Flowers stand this long, and one holder has no more patches of them at a time than this. */
    private static final int STANDS = 60, PATCHES = 4;
    /** Small plants on the soil within two blocks, for whoever is near to see. They are shown, not planted. */
    public void strew(Player player, Location at, String what) {
        if (!player.isOnline() || strewn.stream().filter(patch -> patch.player.equals(player)).count() >= PATCHES) return;
        var plants = new ArrayList<Location>();
        var random = new java.util.Random(now * 31 + at.getBlockX() * 7L + at.getBlockZ());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (x * x + z * z > 5 || random.nextInt(3) == 0) continue;
            for (int y = 1; y >= -1; y--) {
                var spot = new Location(at.getWorld(), at.getBlockX() + x, at.getBlockY() + y, at.getBlockZ() + z);
                if (strewn.stream().anyMatch(patch -> patch.plants.contains(spot)) || !server.soil(spot)) continue;
                plants.add(spot);
                break;
            }
        }
        if (plants.isEmpty()) return;
        var saw = List.copyOf(server.near(player, at));
        for (Player viewer : saw) for (Location plant : plants) server.plant(viewer, plant, what);
        strewn.add(new Patch(player, plants, saw, now + STANDS));
        server.cue(player, at, Cue.BLOOM, 1);
    }
    private void strewn() {
        strewn.removeIf(patch -> { if (now < patch.until) return false; wilt(patch); return true; });
    }
    private void wilt(Patch patch) {
        for (Player viewer : patch.saw) {
            if (!viewer.isOnline() || !Objects.equals(viewer.getWorld(), patch.plants.getFirst().getWorld())) continue;
            for (Location plant : patch.plants) server.real(viewer, plant);
        }
        if (patch.player.isOnline()) server.cue(patch.player, patch.plants.getFirst(), Cue.WILT, 1);
    }

    // ------------------------------------------------------------------ a dot on the holder's own locator bar

    /** A thing nobody sees stands for something its holder's locator bar shows, and for nobody else's. */
    private static final class Mark {
        final Player player; final String color; final long began, until;
        /** The creature it goes with, or null for a place; and where the thing is, or was last known to be. */
        Entity follows; Location at;
        /** What stands for it (null while none could be made), where that stands, when it begins to show, and whether it does. */
        LivingEntity dot; Location stands; long shines; boolean shone;
        Mark(Player player, Entity follows, String color, Location at, long began, long until) {
            this.player = player; this.follows = follows; this.color = color; this.at = at; this.began = began; this.until = until;
        }
    }
    private final Map<UUID, Mark> marks = new HashMap<>();
    /**
     * From how far off the dot shows; how near its holder a thing must be for the dot to stand in the thing itself
     * (well within the first, so that it never stands where it shows nothing); how near a second mark is the same
     * mark; and how far from its holder the dot is kept otherwise: one chunk at most, where the world is awake
     * wherever anybody is.
     */
    static final double SEEN_FROM = 512, IN_ITSELF = 384, SAME = 2, HELD = 16;
    private static final int FOLLOWS_EVERY = 5, SHINES_AFTER = 2;
    /** Whether a dot could show on the player's locator bar at all. */
    public boolean mayMark(Player player) { return player.isOnline() && !player.isDead() && server.bar(player); }
    /** Whether the player is to learn nothing of where that is ({@link Server#hidden}). */
    public boolean hides(Player player, Entity thing) { return server.hidden(player, thing); }
    /** Whether the player's bar shows that place, or that creature, already: then a second mark has nothing to add. */
    public boolean marked(Player player, Location at, Entity follows) {
        var mark = marks.get(player.getUniqueId());
        if (mark == null) return false;
        if (follows != null || mark.follows != null) return follows != null && follows.equals(mark.follows);
        return Objects.equals(mark.at.getWorld(), at.getWorld()) && mark.at.distanceSquared(at) <= SAME * SAME;
    }
    /**
     * That place, or that creature wherever it goes, is on the player's locator bar for so long, and on nobody else's.
     * One at a time: a new mark takes the place of the one before.
     */
    public void mark(Player player, Location at, Entity follows, String color, long ticks) {
        if (!mayMark(player) || ticks <= 0 || !Objects.equals(player.getWorld(), at.getWorld())) return;
        var before = marks.get(player.getUniqueId());
        if (before != null) unmark(before, true);
        var mark = new Mark(player, follows, color, at.clone(), now, now + ticks);
        if (!stand(mark)) return;
        marks.put(player.getUniqueId(), mark);
        server.cue(player, player.getLocation(), Cue.MARKED, 1);
    }
    /**
     * Where the dot stands for a thing there, or null when there is nowhere better than where it stands. In the thing,
     * while the world is awake there and the holder is near enough for a dot there to show. A thing only lives where
     * the world is awake, one that does not live is on nobody's bar, and no dot shows from farther than
     * {@link #SEEN_FROM}; so for a thing farther off the dot stands on the straight way to it, a chunk from its
     * holder, and goes along with them. The bar shows the way all the same. Never in the holder's own place: a dot
     * there points nowhere.
     */
    private Location spot(Player player, Location at) {
        var here = player.getLocation();
        var way = at.toVector().subtract(here.toVector());
        double far = way.length();
        if (far < IN_ITSELF && server.lively(at)) return at;
        for (double step : new double[] {HELD, HELD / 4}) {
            if (far <= step) continue;
            var near = here.clone().add(way.clone().multiply(step / far));
            if (server.lively(near)) return near;
        }
        return null;
    }
    /** Makes what stands for it, anew if there was one. False when none can be made now. */
    private boolean stand(Mark mark) {
        if (mark.dot != null) server.undot(mark.dot);
        var spot = spot(mark.player, mark.at);
        mark.stands = spot != null ? spot : mark.player.getLocation();
        mark.dot = server.dot(mark.player, mark.stands, mark.color);
        mark.shines = now + SHINES_AFTER; mark.shone = false;
        return mark.dot != null;
    }
    private void marks() {
        for (var mark : List.copyOf(marks.values())) {
            Player player = mark.player;
            // A creature that died is followed no further. One the world put away, because nobody is near it, stays on the bar where it
            // was last known, and is followed again when the world takes it out again.
            if (!player.isOnline() || now >= mark.until || mark.follows != null && server.slain(mark.follows) || !Objects.equals(player.getWorld(), mark.at.getWorld())) { unmark(mark, false); continue; }
            if (mark.follows != null && !mark.follows.isValid() && (now - mark.began) % FOLLOWS_EVERY == 0) {
                var again = server.again(mark.follows);
                if (again != null) mark.follows = again;
            }
            boolean there = mark.follows != null && mark.follows.isValid();
            // Whoever hid meanwhile is on no bar, as the game has it for its own.
            if (there && (!Objects.equals(mark.follows.getWorld(), player.getWorld()) || server.hidden(player, mark.follows))) { unmark(mark, false); continue; }
            // A thing that was only just made shows nowhere: the game joins it to nobody's bar before it has lived a tick.
            if (mark.dot != null && !mark.shone && now >= mark.shines && mark.dot.isValid()) { server.shine(mark.dot, SEEN_FROM); mark.shone = true; }
            if ((now - mark.began) % FOLLOWS_EVERY != 0) continue;
            if (there) mark.at = mark.follows.getLocation();
            // The world went to sleep about it (its holder is far off now): it is made anew where the world is awake. Where none
            // can be made at this moment (the ground about its holder is not there yet), the mark is kept and it is tried again.
            if (mark.dot == null || !mark.dot.isValid()) { stand(mark); continue; }
            var spot = spot(player, mark.at);
            if (spot != null && spot.distanceSquared(mark.stands) > 1e-4 && server.move(mark.dot, spot)) mark.stands = spot;
        }
    }
    /** {@code quiet}: another takes its place at once, so its going is not shown. */
    private void unmark(Mark mark, boolean quiet) {
        marks.remove(mark.player.getUniqueId(), mark);
        // Whether or not the world is awake about it: one that is only asleep would wake with it.
        if (mark.dot != null) server.undot(mark.dot);
        if (!quiet && mark.player.isOnline()) server.cue(mark.player, mark.player.getLocation(), Cue.MARK_OVER, 1);
    }

    // ------------------------------------------------------------------ unheard

    private static final class Hush {
        final Player player;
        long until = -1;
        /** How many worn items keep it up. */
        int keeps;
        /** Whether its beginning was shown, so that its end is. */
        boolean on;
        Hush(Player player) { this.player = player; }
    }
    private final Map<UUID, Hush> hushes = new HashMap<>();
    /**
     * Whether nothing hears what that player does now. The game tells whatever listens of every step, landing, opened
     * chest and broken block; for whoever is hushed it is not told, so no sculk stirs and no warden turns its head.
     * Whoever sneaks is as quiet without this; it is for running, digging and eating in a place that listens.
     */
    public boolean hushed(UUID id) {
        var hush = hushes.get(id);
        return hush != null && (hush.keeps > 0 || hush.until >= 0 && now < hush.until) && !hush.player.isDead();
    }
    /** Whether anybody at all is hushed: the game tells its listeners of thousands of things a second, and nearly always nobody is. */
    public boolean hush() { return !hushes.isEmpty(); }
    /** Whether a hush that runs out is on the player now, or one is kept up: a second has nothing to add. */
    public boolean hushing(Player player) {
        var hush = hushes.get(player.getUniqueId());
        return hush != null && (hush.keeps > 0 || hush.until >= 0);
    }
    public void hush(Player player, long ticks) {
        if (!player.isOnline() || player.isDead() || ticks <= 0) return;
        hushes.computeIfAbsent(player.getUniqueId(), first -> new Hush(player)).until = now + ticks;
    }
    /** For as long as an item is worn; each takes back only its own. */
    public Runnable keepHush(Player player) {
        UUID id = player.getUniqueId();
        hushes.computeIfAbsent(id, first -> new Hush(player)).keeps++;
        var taken = new boolean[1];
        return () -> { var held = hushes.get(id); if (held != null && !taken[0]) { taken[0] = true; held.keeps--; } };
    }
    private void hushes() {
        for (var each = hushes.values().iterator(); each.hasNext();) {
            var hush = each.next();
            Player player = hush.player;
            if (!player.isOnline()) { each.remove(); continue; }
            if (hush.until >= 0 && now >= hush.until) hush.until = -1;
            boolean wanted = (hush.keeps > 0 || hush.until >= 0) && !player.isDead();
            if (wanted != hush.on) {
                hush.on = wanted;
                server.cue(player, player.getLocation(), wanted ? Cue.HUSHED : Cue.HUSH_OVER, player.getHeight());
            }
            if (hush.keeps <= 0 && hush.until < 0) each.remove();
        }
    }

    // ------------------------------------------------------------------ a bench wherever one stands

    /** Whether a bench could open before the player now. */
    public boolean mayBench(Player player) { return player.isOnline() && !player.isDead() && server.free(player); }
    /**
     * One of the game's own benches opens as if the player stood at one. It is the game's own screen and the game's own
     * rules: what is left on it comes back to them when it closes, as at any bench.
     */
    public void bench(Player player, String kind) {
        if (!mayBench(player)) return;
        if (!server.bench(player, kind)) return;
        server.cue(player, player.getLocation(), Cue.BENCH, player.getHeight());
        if (kind.equals(GRINDSTONE)) grinding.put(player.getUniqueId(), new Grind(player, player.getLocation()));
    }
    // ------------------------------------------------------------------ a creature's health, shown

    /** No creature is read from farther off than this: about as far as anybody makes one out. */
    public static final double GAUGED_WITHIN = 48;
    /** How long an emptied bar stands after the creature died, so that its emptying is seen. */
    public static final int GAUGE_LINGERS = 30;
    private static final class Gauge {
        final Player player; final LivingEntity body;
        long until; double shown; boolean over;
        Gauge(Player player, LivingEntity body, long until) { this.player = player; this.body = body; this.until = until; }
    }
    private final Map<UUID, Gauge> gauges = new HashMap<>();
    /**
     * Whether the player could be shown that creature's health now: both there and alive, in one world, near enough,
     * and nothing the player is to learn nothing of ({@link Server#hidden}).
     */
    public boolean mayGauge(Player player, LivingEntity body) {
        return player.isOnline() && !player.isDead() && body.isValid() && !server.slain(body) && seen(player, body);
    }
    private boolean seen(Player player, LivingEntity body) {
        return Objects.equals(body.getWorld(), player.getWorld()) && body.getLocation().distanceSquared(player.getLocation()) <= GAUGED_WITHIN * GAUGED_WITHIN && !server.hidden(player, body);
    }
    /** Whether the player's bar stands for that creature already: then a second has nothing to add. */
    public boolean gauging(Player player, LivingEntity body) {
        var gauge = gauges.get(player.getUniqueId());
        return gauge != null && !gauge.over && gauge.body.equals(body);
    }
    /** The creature's health stands at the top of the player's screen for that long, in place of any other creature's. */
    public void gauge(Player player, LivingEntity body, long ticks) {
        if (!mayGauge(player, body)) return;
        var gauge = new Gauge(player, body, now + ticks);
        gauge.shown = server.hale(body);
        gauges.put(player.getUniqueId(), gauge);
        server.gauge(player, body, gauge.shown);
        server.cue(player, body.getLocation(), Cue.GAUGED, body.getHeight());
    }
    private void gauges() {
        if (gauges.isEmpty()) return;
        for (var each = gauges.values().iterator(); each.hasNext();) {
            var gauge = each.next();
            Player player = gauge.player;
            // A creature that died: the bar empties, stands a moment and goes.
            if (!gauge.over && server.slain(gauge.body)) {
                gauge.over = true;
                gauge.until = Math.min(gauge.until, now + GAUGE_LINGERS);
                if (gauge.shown != 0) { gauge.shown = 0; server.gauge(player, gauge.body, 0); }
            }
            // One the world put away, one that went where its holder is not, one that hid: nothing more is told of it.
            if (now >= gauge.until || !gauge.over && (!gauge.body.isValid() || !seen(player, gauge.body))) { server.ungauge(player); each.remove(); continue; }
            if (gauge.over || now % 2 != 0) continue;
            double share = server.hale(gauge.body);
            if (Math.abs(share - gauge.shown) > 1e-3) { gauge.shown = share; server.gauge(player, gauge.body, share); }
        }
    }

    // ------------------------------------------------------------------ fires put out

    /** No more fires than this are put out at once, or asked about: a burning forest is not one act's work. */
    public static final int FIRES = 24;
    public List<Block> burning(Player player, int wide) { return server.burning(player, wide); }
    /** Those fires go out, as far as they still burn; it shows once, and only when one did. */
    public void douse(Player player, List<Block> fires) {
        int out = 0;
        for (Block fire : fires) if (server.douse(fire)) out++;
        if (out > 0) server.cue(player, player.getLocation(), Cue.DOUSED, 1);
    }

    // ------------------------------------------------------------------ bells rung

    /** No more bells than this are rung at once, or asked about. */
    public static final int BELLS = 8;
    public List<Block> bells(Player player, int wide) { return server.bells(player, wide); }
    /** Those bells are rung, as far as nobody calls it off; it shows once, and only when one was. */
    public void peal(Player player, List<Block> bells) {
        int rung = 0;
        for (Block bell : bells) if (server.ring(player, bell)) rung++;
        if (rung > 0) server.cue(player, player.getLocation(), Cue.PEALED, 1.8);
    }

    // ------------------------------------------------------------------ sleeplessness put back

    /** A day and a night, in ticks. Whoever has been awake for less has nothing taken off them. */
    public static final int NIGHT = 24000;
    public int awake(Player player) { return player.isOnline() && !player.isDead() ? server.awake(player) : 0; }
    /** So many nights of sleeplessness are taken off the player, never to below none. */
    public void rest(Player player, int nights) {
        int awake = awake(player);
        if (awake < NIGHT) return;
        server.rested(player, Math.max(0, awake - nights * NIGHT));
        server.cue(player, player.getLocation(), Cue.RESTED, 1.8);
    }

    // ------------------------------------------------------------------ a seat where one stands

    private static final class Seat {
        final Player player; final Entity seat; long until;
        Seat(Player player, Entity seat, long until) { this.player = player; this.seat = seat; this.until = until; }
    }
    private final Map<UUID, Seat> seats = new HashMap<>();
    public boolean sitting(Player player) { return seats.containsKey(player.getUniqueId()); }
    /**
     * Whether the player can be sat down: on the ground on their own feet, and not sneaking, since a sneak is how
     * anybody gets off a seat and the game would have them up again at once.
     */
    public boolean maySit(Player player) {
        return player.isOnline() && !player.isDead() && !player.isSneaking() && !sitting(player) && server.afoot(player) && server.upright(player);
    }
    /**
     * The player sits where they stand, on a seat that is the plugin's and is gone when they get up: by sneaking,
     * as off any mount; when something hurts them; when they are taken elsewhere, die or leave; or when the time is
     * up. Where the game or another plugin will not have them seated, nothing is left behind.
     */
    public void sit(Player player, long lasts) {
        if (!maySit(player)) return;
        // Where they stand, before they sit: seated, their place is a little under the ground they sit on.
        Location stood = player.getLocation();
        Entity seat = server.seat(player);
        if (seat == null) return;
        seats.put(player.getUniqueId(), new Seat(player, seat, now + lasts));
        server.cue(player, stood, Cue.SEATED, 0.3);
    }
    private void rise(Seat seat, boolean shown) {
        if (seats.remove(seat.player.getUniqueId()) == null) return;
        server.unseat(seat.seat);
        if (shown && seat.player.isOnline() && !seat.player.isDead()) server.cue(seat.player, seat.player.getLocation(), Cue.ROSE, 0.3);
    }
    private void sittings() {
        if (seats.isEmpty()) return;
        for (var seat : List.copyOf(seats.values()))
            if (!seat.player.isOnline() || seat.player.isDead() || now >= seat.until || !server.seated(seat.player, seat.seat)) rise(seat, true);
    }

    // ------------------------------------------------------------------ farmland watered

    /** No more plots than this are watered at once, or asked about. */
    public static final int PLOTS = 24;
    public List<Block> dry(Player player, int wide) { return server.dry(player, wide); }
    /** Those plots are watered, as far as they are still dry; it shows once, and only when one was. */
    public void soak(Player player, List<Block> plots) {
        int wet = 0;
        for (Block plot : plots) if (server.soak(plot)) wet++;
        if (wet > 0) server.cue(player, player.getLocation(), Cue.SOAKED, 0.3);
    }

    // ------------------------------------------------------------------ a young creature kept young

    public boolean keepable(Player by, LivingEntity body, String way) { return body.isValid() && server.keepable(by, body, way); }
    /** What the game's golden dandelion does, without one. Announced as the game announces it; a plugin that refuses is obeyed. */
    public void keep(Player by, LivingEntity body, String way) {
        if (!keepable(by, body, way)) return;
        Boolean young = server.keep(by, body);
        if (young != null) server.cue(by, body.getLocation(), young ? Cue.KEPT_YOUNG : Cue.GROWS_ON, body.getHeight());
    }

    // ------------------------------------------------------------------ one's own ender chest, anywhere

    /** The game's own chest and the game's own screen: what is in it is the player's, and closing it is all it takes. */
    public void stash(Player player) {
        if (!mayBench(player)) return;
        if (server.stash(player)) server.cue(player, player.getLocation(), Cue.STASHED, player.getHeight());
    }

    // ------------------------------------------------------------------ animals in the mood

    /** Another of its kind further off than this is not looked for: from there the two would not find each other. */
    public static final int COURTING = 8;
    /** Nor are more than this many asked about. */
    public static final int MATES = 4;
    public boolean courtable(org.bukkit.entity.Animals body) { return body.isValid() && server.courtable(body); }
    /** The nearest it could have young with. {@code sits}: whether the animal itself sits where it was told to, or is about to. */
    public List<org.bukkit.entity.Animals> mates(org.bukkit.entity.Animals body, boolean sits) {
        return nearest(server.mates(body).stream().filter(other -> pairs(body, sits, sits(other))).toList(), body.getLocation(), MATES);
    }
    /** A dog or a cat that sits where it was told to. (A horse that sits, or a fox, is only resting.) */
    public static boolean sits(org.bukkit.entity.Animals body) {
        return body instanceof org.bukkit.entity.Tameable && body instanceof org.bukkit.entity.Sittable pet && !(body instanceof org.bukkit.entity.AbstractHorse) && pet.isSitting();
    }
    /** A wolf takes no partner while either of the two sits. Of two cats one may: the other goes to it. */
    private static boolean pairs(org.bukkit.entity.Animals body, boolean sits, boolean other) {
        return body instanceof org.bukkit.entity.Wolf ? !sits && !other : !sits || !other;
    }
    private static <T extends Entity> List<T> nearest(List<T> found, Location here, int most) {
        return found.stream().sorted(java.util.Comparator.comparingDouble(one -> one.getLocation().distanceSquared(here))).limit(most).toList();
    }
    /** What feeding them would do, as far as they are still for it and no plugin calls it off. */
    public void court(Player by, List<org.bukkit.entity.Animals> bodies) {
        for (var body : bodies) if (courtable(body) && server.court(by, body)) server.cue(by, body.getLocation(), Cue.COURTED, body.getHeight());
    }

    // ------------------------------------------------------------------ a boat where one swims

    private record Launch(Player player, String wood) { }
    private record Skiff(Player player, Entity boat) { }
    private final Map<UUID, Launch> launches = new LinkedHashMap<>();
    private final Map<UUID, Skiff> skiffs = new LinkedHashMap<>();
    /** In a boat of the plugin's, or about to be. */
    public boolean aboard(Player player) { return skiffs.containsKey(player.getUniqueId()) || launches.containsKey(player.getUniqueId()); }
    /** How many blocks of water may be over the one a swimmer's feet are in: whoever is further down dives. */
    private static final int SWIMS = 2;
    /**
     * The same for one who asked for a boat with a crouch. In water a crouch is the way down, a fifth of a block with
     * every tick, so whoever held it for two seconds is eight blocks down by then.
     */
    public static final int SUNK = 10;
    /** Whoever has ground under their feet wades. */
    public boolean mayBoard(Player player) { return !aboard(player) && !player.isOnGround() && swims(player, SWIMS) != null; }
    private Location swims(Player player, int under) { return player.isOnline() && !player.isDead() && !player.isInsideVehicle() ? server.afloat(player, under) : null; }
    /**
     * A boat of the plugin's own comes under the player as soon as they do not crouch. The game has whoever crouches
     * out of anything they sit in, at every tick, and a crouch may well be what the boat is asked for with (the server
     * marks it only after it has told of it, so the player does not look crouched yet). It is at the top of the water, however
     * far the crouch took them down up to {@link #SUNK}. Where they are out of the water when they let go, or somebody
     * would not have it there, there is none.
     */
    public void board(Player player, String wood) { if (mayBoard(player)) launches.put(player.getUniqueId(), new Launch(player, wood)); }
    private void launch(Launch launch) {
        Player player = launch.player;
        Location at = swims(player, SUNK);
        // Asked again: they may have drifted to somebody else's water since.
        if (at == null || !obtuseloot.protection.Ask.launch(player, at)) return;
        Entity boat = server.boat(player, at, launch.wood);
        if (boat == null) return;
        skiffs.put(player.getUniqueId(), new Skiff(player, boat));
        server.cue(player, player.getLocation(), Cue.LAUNCHED, 0.6);
    }
    private void sink(Skiff skiff, boolean shown) {
        if (skiffs.remove(skiff.player.getUniqueId()) == null) return;
        server.sink(skiff.boat);
        if (shown && skiff.player.isOnline() && !skiff.player.isDead()) server.cue(skiff.player, skiff.player.getLocation(), Cue.SUNK, 0.6);
    }
    /** Boats whose holder went to another world, by a portal they sailed into or without the boat. */
    private final List<Entity> adrift = new ArrayList<>();
    private void adrift() { adrift.forEach(server::sink); adrift.clear(); }
    /** The boat is gone as soon as its holder is out of it, however they came to be. */
    private void boats() {
        adrift();
        for (var launch : List.copyOf(launches.values())) {
            if (launch.player.isSneaking()) continue;
            launches.remove(launch.player.getUniqueId());
            launch(launch);
        }
        for (var skiff : List.copyOf(skiffs.values()))
            if (!skiff.player.isOnline() || skiff.player.isDead() || !server.seated(skiff.player, skiff.boat)) sink(skiff, true);
    }

    // ------------------------------------------------------------------ armor stands that strike a pose

    /** No more stands than this are arranged at once, or asked about. */
    public static final int FIGURES = 8;
    /** How long a stand takes to turn into its pose, in ticks. */
    static final int TURNING = 10;
    /** How the game sets an armor stand up. */
    private static final double[] AT_EASE = {0, 0, 0, 0, 0, 0, -10, 0, -10, -15, 0, 10, -1, 0, -1, 1, 0, 1};
    public static double[] atEase() { return AT_EASE.clone(); }
    private static final class Turn {
        final org.bukkit.entity.ArmorStand stand; final double[] from, to; final long began; final boolean ease;
        Turn(org.bukkit.entity.ArmorStand stand, double[] from, double[] to, long began, boolean ease) { this.stand = stand; this.from = from; this.to = to; this.began = began; this.ease = ease; }
    }
    private final Map<UUID, Turn> turning = new HashMap<>();
    /** The nearest first, and no more than {@link #FIGURES}. */
    public List<org.bukkit.entity.ArmorStand> stands(Player player, int wide) { return nearest(server.stands(player, wide), player.getLocation(), FIGURES); }
    /** The pose a stand has, or the one it is turning into. */
    private double[] posture(org.bukkit.entity.ArmorStand stand) {
        var turn = turning.get(stand.getUniqueId());
        return turn != null ? turn.to : server.posture(stand);
    }
    /** The game keeps the angles in its own way, which rounds. */
    static boolean same(double[] one, double[] other) {
        for (int at = 0; at < one.length; at++) if (Math.abs(Math.IEEEremainder(one[at] - other[at], 360)) > 0.1) return false;
        return true;
    }
    /** All of them strike the pose; or, where every one of them has it already, all stand as they did before. */
    public void pose(Player player, List<org.bukkit.entity.ArmorStand> stands, double[] pose) {
        var there = stands.stream().filter(Entity::isValid).toList();
        if (there.isEmpty()) return;
        boolean ease = there.stream().allMatch(stand -> same(posture(stand), pose));
        for (var stand : there) {
            if (!ease) server.strike(stand, pose, turning.containsKey(stand.getUniqueId()));
            turning.put(stand.getUniqueId(), new Turn(stand, server.posture(stand), ease ? server.before(stand) : pose, now, ease));
            server.cue(player, stand.getLocation(), ease ? Cue.AT_EASE : Cue.POSED, stand.getHeight());
        }
    }
    private void finish(Turn turn) {
        server.posture(turn.stand, turn.to);
        if (turn.ease) server.eased(turn.stand);
    }
    private void poses() {
        turning.values().removeIf(turn -> {
            if (!turn.stand.isValid()) return true;
            double part = Math.min(1, (now - turn.began) / (double) TURNING);
            if (part >= 1) { finish(turn); return true; }
            // Slow at both ends, and the short way round.
            double eased = part * part * (3 - 2 * part);
            double[] angles = new double[turn.to.length];
            for (int at = 0; at < angles.length; at++) angles[at] = turn.from[at] + eased * Math.IEEEremainder(turn.to[at] - turn.from[at], 360);
            server.posture(turn.stand, angles);
            return false;
        });
    }

    // ------------------------------------------------------------------ the way one came

    /**
     * A crumb is dropped every so many blocks; in the air only once the last lies this far behind; and whoever is this
     * far from the last within half a second did not go there but was taken there, and the way begins again.
     */
    static final double CRUMB = 2, LEAP = 8, TAKEN = 64;
    /** The way is looked at and shown this often, in ticks, and no crumb is shown from further off than this. */
    static final int TRAIL_EVERY = 10, TRAIL_SEEN = 32;
    private static final class Trail {
        final Player player;
        int timed;
        long until = -1;
        /** What each worn item that marks the way wants; the longest has its way, and each takes back only its own. */
        final List<Integer> keeps = new ArrayList<>();
        /** Where the holder went, the oldest first. */
        final java.util.ArrayDeque<Location> crumbs = new java.util.ArrayDeque<>();
        /** Which of the crumbs that are shown, counted back from the nearest, the brighter light is at. */
        int spark;
        Trail(Player player) { this.player = player; }
        int kept() { int most = 0; for (int one : keeps) most = Math.max(most, one); return most; }
        int wanted() { return Math.max(kept(), until >= 0 ? timed : 0); }
    }
    private final Map<UUID, Trail> trails = new HashMap<>();
    /** Whether a marking of the way that runs out is with the player now. */
    public boolean trailed(Player player) {
        var trail = trails.get(player.getUniqueId());
        return trail != null && trail.until >= 0;
    }
    /**
     * Whether marking so much of the way would change nothing: one that runs out is with the player, or an item they
     * wear keeps as many lights already (a review: that was paid for and changed nothing; a second: counted in
     * lights, as the way is, since a block more is no light more).
     */
    public boolean trailed(Player player, int far) {
        var trail = trails.get(player.getUniqueId());
        return trail != null && (trail.until >= 0 || lights(trail.kept()) >= lights(far));
    }
    /** How many lights mark so many blocks of the way. */
    private static int lights(int far) { return far <= 0 ? 0 : Math.max(1, (int) (far / CRUMB)); }
    /** How many crumbs lie behind the player now. */
    public int crumbs(Player player) {
        var trail = trails.get(player.getUniqueId());
        return trail == null ? 0 : trail.crumbs.size();
    }
    public void trail(Player player, int far, long ticks) {
        if (!player.isOnline() || player.isDead()) return;
        var trail = trails.computeIfAbsent(player.getUniqueId(), first -> new Trail(player));
        boolean none = trail.wanted() == 0;
        trail.timed = far; trail.until = now + ticks;
        if (none) server.cue(player, player.getLocation(), Cue.TRAIL, player.getHeight());
    }
    /** For as long as an item is worn. Of two that mark the way, the longer has its way. */
    public Runnable keepTrail(Player player, int far) {
        UUID id = player.getUniqueId();
        var trail = trails.computeIfAbsent(id, first -> new Trail(player));
        boolean none = trail.wanted() == 0;
        trail.keeps.add(far);
        if (none && player.isOnline()) server.cue(player, player.getLocation(), Cue.TRAIL, player.getHeight());
        var taken = new boolean[1];
        return () -> { var held = trails.get(id); if (held != null && !taken[0]) { taken[0] = true; held.keeps.remove(Integer.valueOf(far)); } };
    }
    private void trails() {
        for (var each = trails.values().iterator(); each.hasNext();) {
            var trail = each.next();
            Player player = trail.player;
            if (trail.until >= 0 && now >= trail.until) { trail.until = -1; trail.timed = 0; }
            int want = trail.wanted();
            if (want == 0 || !player.isOnline()) {
                each.remove();
                if (player.isOnline()) server.cue(player, player.getLocation(), Cue.TRAIL_OVER, player.getHeight());
                continue;
            }
            if (now % TRAIL_EVERY != 0 || player.isDead()) continue;
            Location here = player.getLocation(), last = trail.crumbs.peekLast();
            if (last != null && (!Objects.equals(last.getWorld(), here.getWorld()) || last.distance(here) > TAKEN)) { trail.crumbs.clear(); last = null; }
            double behind = last == null ? Double.MAX_VALUE : last.distance(here);
            // On the ground, in a boat, in the saddle: where they are. In the air a crumb is dropped only when the
            // last is far behind, so a jump leaves none in mid-air and a long fall or flight does not break the line.
            if (behind >= CRUMB && (behind >= LEAP || server.afoot(player) || server.borne(player))) trail.crumbs.addLast(here.clone());
            while (trail.crumbs.size() > lights(want)) trail.crumbs.removeFirst();
            // The two newest are underfoot and are not shown, nor is any from further off than can be seen. Among
            // those that are, the brighter light runs from the nearest back to the furthest and begins again.
            int seen = 0, back = 0;
            for (var crumb = trail.crumbs.descendingIterator(); crumb.hasNext(); back++) if (server.apart(player, crumb.next()) <= TRAIL_SEEN && back >= 2) seen++;
            if (trail.spark >= seen) trail.spark = 0;
            int nth = 0; back = 0;
            for (var crumb = trail.crumbs.descendingIterator(); crumb.hasNext(); back++) {
                Location at = crumb.next();
                if (back < 2 || server.apart(player, at) > TRAIL_SEEN) continue;
                server.crumb(player, at, nth++ == trail.spark);
            }
            trail.spark += 2;
        }
    }

    // ------------------------------------------------------------------ a creature dyed

    public boolean dyeable(Player by, LivingEntity body, String colour) { return body.isValid() && server.dyeable(by, body, colour); }
    public void dye(Player by, LivingEntity body, String colour) {
        if (!dyeable(by, body, colour)) return;
        if (server.dye(by, body, colour)) server.cue(by, body.getLocation(), Cue.DYED, body.getHeight());
    }

    // ------------------------------------------------------------------ a camp to wake at

    private static final class Camp {
        final Player player; final Location place; final long until;
        Camp(Player player, Location place, long until) { this.player = player; this.place = place; this.until = until; }
    }
    private final Map<UUID, Camp> camps = new HashMap<>();
    /** Whoever woke at their camp, until the next tick shows it: they are not there yet while the game still asks where. */
    private final Map<UUID, Player> woken = new HashMap<>();
    /** A camp shows itself to its holder from no farther off than this. */
    public static final double CAMP_SEEN = 48;
    /**
     * Where the player could make camp now: where they stand, when they stand on the ground on their own feet and
     * the place is one to wake at unharmed. Null otherwise. A camp made where one is already begins its time anew.
     */
    public Location campsite(Player player) {
        if (!player.isOnline() || player.isDead() || !server.afoot(player)) return null;
        Location here = player.getLocation();
        return server.restful(here) ? here : null;
    }
    /** Where the player's camp is while its time is not up, or null. */
    public Location camped(Player player) {
        var camp = camps.get(player.getUniqueId());
        return camp == null || now >= camp.until ? null : camp.place.clone();
    }
    /** The player's camp is there for that long, in place of one they had. */
    public void camp(Player player, Location place, long lasts) {
        if (!player.isOnline() || player.isDead()) return;
        camps.put(player.getUniqueId(), new Camp(player, place.clone(), now + lasts));
        server.cue(player, place, Cue.CAMPED, 1);
    }
    /**
     * Where the player would wake after a death, or null: their camp, if its time is not up, the place can still be
     * stood at unharmed, and nobody who listens to this plugin's own question refuses the arrival. Asking uses nothing
     * up; see {@link #woke}.
     */
    public Location waking(Player player) {
        var camp = camps.get(player.getUniqueId());
        if (camp == null || now >= camp.until) return null;
        if (!server.restful(camp.place) || !Ask.enter(player, camp.place)) return null;
        return camp.place.clone();
    }
    /** The player did wake at their camp: it is used up, and it shows once they are there. */
    public void woke(Player player) {
        if (camps.remove(player.getUniqueId()) != null) woken.put(player.getUniqueId(), player);
    }
    private void camping() {
        if (!woken.isEmpty()) {
            for (var each = woken.values().iterator(); each.hasNext(); ) {
                Player player = each.next();
                if (!player.isOnline()) { each.remove(); continue; }
                if (player.isDead()) continue;
                server.cue(player, player.getLocation(), Cue.WOKE, player.getHeight());
                each.remove();
            }
        }
        if (now % 20 != 0 || camps.isEmpty()) return;
        for (var each = camps.values().iterator(); each.hasNext(); ) {
            Camp camp = each.next();
            if (now < camp.until) {
                // Its holder sees where it is, and nobody else: where somebody will wake is theirs to know.
                Player holder = camp.player;
                if (now % 40 == 0 && holder.isOnline() && !holder.isDead() && server.apart(holder, camp.place) <= CAMP_SEEN) server.wisp(holder, camp.place);
                continue;
            }
            each.remove();
            // Told where they are: the camp itself may be a world away.
            if (camp.player.isOnline() && !camp.player.isDead()) server.cue(camp.player, camp.player.getLocation(), Cue.CAMP_OVER, 1);
        }
    }

    private static final String GRINDSTONE = "grindstone";
    /** How far a holder may go from where a grindstone opened before it closes: nearer than experience comes to a player by itself. */
    public static final double GRINDS = 6;
    /**
     * Where each open grindstone of ours was opened. The game drops the experience a grindstone gives where the
     * grindstone is, and ours is where its holder stood when it opened: carried on by a boat or a cart they would
     * leave it behind. So this one bench stays where it was opened; the others give nothing but what is in the hand.
     */
    private final Map<UUID, Grind> grinding = new HashMap<>();
    private record Grind(Player player, Location opened) { }
    private void grinds() {
        for (var each = grinding.values().iterator(); each.hasNext();) {
            var grind = each.next();
            Player player = grind.player();
            if (!player.isOnline() || !server.benched(player, GRINDSTONE)) { each.remove(); continue; }
            Location now = player.getLocation(), opened = grind.opened();
            if (now.getWorld() != null && now.getWorld().equals(opened.getWorld()) && now.distanceSquared(opened) <= GRINDS * GRINDS) continue;
            each.remove();
            server.shut(player);
        }
    }

    // ------------------------------------------------------------------ walls that are not seen, by one pair of eyes

    /** A block, by where it is. */
    private record At(int x, int y, int z) {
        static At of(Location at) { return new At(at.getBlockX(), at.getBlockY(), at.getBlockZ()); }
    }
    /** The walls along a line away from one player are not seen by them, block by block outward, and seen again block by block inward. */
    private static final class Pane {
        final Player player; final Location from; final List<List<Location>> rings; final Set<At> blocks = new HashSet<>(); final long began, until;
        /** How many rings are unseen now, from the near end outward. */
        int shown;
        Pane(Player player, Location from, List<List<Location>> rings, long began, long until) {
            this.player = player; this.from = from; this.rings = rings; this.began = began; this.until = until;
            for (var ring : rings) for (Location block : ring) blocks.add(At.of(block));
        }
    }
    private final Map<UUID, Pane> panes = new HashMap<>();
    /** How deep a window reaches at most. */
    public static final int DEEPEST = 12;
    public boolean windowed(Player player) { return panes.containsKey(player.getUniqueId()); }
    /**
     * The walls about a line from there along that way, so many blocks deep, by how far along the line they are:
     * the line's own blocks, or with {@code wide} also one block to every side of it. {@code spare}: a block that
     * stays what it is whatever it is, or null. The block the player is breaking stays what it is too: their game
     * would stop breaking what it no longer sees.
     */
    private List<List<Location>> shaft(Player player, Location from, Vector along, int deep, boolean wide, Location spare) {
        var rings = new ArrayList<List<Location>>();
        if (along.lengthSquared() < 1e-9) return rings;
        var step = along.clone().normalize();
        var spared = new HashSet<At>();
        if (spare != null) spared.add(At.of(spare));
        var dug = server.digs(player);
        if (dug != null && Objects.equals(dug.getWorld(), from.getWorld())) spared.add(At.of(dug));
        var seen = new HashSet<At>();
        int side = wide ? 1 : 0;
        for (int ahead = 1; ahead <= Math.clamp(deep, 0, DEEPEST); ahead++) {
            var ring = new ArrayList<Location>();
            var middle = from.clone().add(step.clone().multiply(ahead));
            for (int x = -side; x <= side; x++) for (int y = -side; y <= side; y++) for (int z = -side; z <= side; z++) {
                var block = new Location(from.getWorld(), middle.getBlockX() + x, middle.getBlockY() + y, middle.getBlockZ() + z);
                var at = At.of(block);
                if (!spared.contains(at) && seen.add(at) && server.wall(block)) ring.add(block);
            }
            rings.add(ring);
        }
        return rings;
    }
    /** Whether there is any wall along that line to see through. */
    public boolean walled(Player player, Location from, Vector along, int deep, boolean wide, Location spare) {
        return shaft(player, from, along, deep, wide, spare).stream().anyMatch(ring -> !ring.isEmpty());
    }
    /**
     * The walls along that line are not seen by the player, and by nobody else, for so long. Nothing in the world
     * changes: the blocks are what they were, for everyone and for every purpose but the look of them. One at a time.
     */
    public void window(Player player, Location from, Vector along, int deep, boolean wide, Location spare, long ticks) {
        if (!player.isOnline() || player.isDead() || windowed(player) || ticks <= 0) return;
        var rings = shaft(player, from, along, deep, wide, spare);
        if (rings.stream().allMatch(List::isEmpty)) return;
        var pane = new Pane(player, from.clone(), rings, now, now + ticks);
        panes.put(player.getUniqueId(), pane);
        server.cue(player, player.getLocation(), Cue.WINDOW, 1);
        panes(pane);
    }
    private void panes() { for (var pane : List.copyOf(panes.values())) panes(pane); }
    private void panes(Pane pane) {
        Player player = pane.player;
        if (!player.isOnline() || !Objects.equals(player.getWorld(), pane.from.getWorld())) { panes.remove(player.getUniqueId(), pane); return; }
        if (now < pane.until) {
            // Opening: one block deeper every tick, away from the holder.
            while (pane.shown < pane.rings.size() && now >= pane.began + pane.shown) {
                var ring = pane.rings.get(pane.shown++);
                // What was a wall when the window began may be none now: something blew it open, or it fell.
                ring.removeIf(block -> !server.wall(block));
                if (!ring.isEmpty()) server.unseen(player, ring);
            }
            return;
        }
        // Closing: the farthest first.
        int left = (int) Math.max(0, pane.rings.size() - 1 - (now - pane.until));
        while (pane.shown > left) {
            var ring = pane.rings.get(--pane.shown);
            if (!ring.isEmpty()) server.real(player, ring);
        }
        if (pane.shown == 0) { panes.remove(player.getUniqueId(), pane); server.cue(player, player.getLocation(), Cue.WINDOW_OVER, 1); }
    }
    /** Everything is seen again at once. {@code shown}: whether its going is shown. */
    private void shut(Pane pane, boolean shown) {
        panes.remove(pane.player.getUniqueId(), pane);
        if (!pane.player.isOnline() || !Objects.equals(pane.player.getWorld(), pane.from.getWorld())) return;
        for (int ring = 0; ring < pane.shown; ring++) if (!pane.rings.get(ring).isEmpty()) server.real(pane.player, pane.rings.get(ring));
        if (shown) server.cue(pane.player, pane.player.getLocation(), Cue.WINDOW_OVER, 1);
    }
    /**
     * The player began to break a block. If it is one of their window, the window is over at once: their game
     * cannot break what it does not see, and the server would wait for it.
     */
    public void touched(Player player, Location block) {
        var pane = panes.get(player.getUniqueId());
        if (pane != null && Objects.equals(block.getWorld(), pane.from.getWorld()) && pane.blocks.contains(At.of(block))) shut(pane, true);
    }
}
