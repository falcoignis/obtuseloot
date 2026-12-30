package obtuseloot.protection;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * What an ability asks before it changes anything that may be somebody's: a block, a creature, another player, or the
 * place it would bring its holder to. The answer comes from whatever guards the ground on this server: claims and
 * region plugins, and anything else that listens. An ability that is refused does nothing and costs nothing.
 *
 * <p>The five questions are kinds of doing, not kinds of ability, so that a new ability picks the one that fits and
 * every guard is asked the same way:
 * <ul>
 * <li>building, which has three forms. {@link #mayChange}: light, grow, set down or otherwise change a block, as a
 * hand with an item would. {@link #mayBreak}: take a block away and put nothing in its place. {@link #mayBuild}:
 * only whose ground it is, for an act that needs ground its holder may build on and changes none of it. An act
 * that changes a block asks one of the first two;</li>
 * <li>{@link #mayUse}: work a block as a hand would: a door, a bell, a furnace;</li>
 * <li>{@link #mayTend}: handle a creature gently: call, calm, heal, seat, carry;</li>
 * <li>{@link #mayHarm}: move, hinder or weaken a creature or a player against its will: push, pull, toss, hold, slow,
 * shrink, change places. For a player this is the question whether the two may fight here;</li>
 * <li>{@link #mayEnter}: arrive at a place otherwise than on foot.</li>
 * </ul>
 */
public interface Wardens {
    boolean mayBuild(Player actor, Block block);
    boolean mayUse(Player actor, Block block);
    boolean mayTend(Player actor, Entity creature);
    boolean mayHarm(Player actor, Entity target);
    boolean mayEnter(Player actor, Location place);
    /**
     * Sit down at a place, on a seat of the plugin's own. Only a guard with a rule of its own for a player who gets
     * onto something is asked, and asked that rule: WorldGuard has one, GriefPrevention has none. Nobody is asked by
     * a made-up click: sitting down is no click on anything, and the click would be answered by rules about the
     * block that happens to be underfoot and the thing that happens to be in hand. The seating itself is announced
     * by the game for any plugin to call off.
     */
    default boolean maySit(Player actor, Location place) { return true; }
    /**
     * Set a boat down where one swims and get into it. The second is {@link #maySit}. The first is what the guards make
     * of a boat in a hand: WorldGuard has a flag for it, GriefPrevention wants the trust for things that hold things.
     * The boat itself is announced as the game announces one that is set down, for any other plugin to call off.
     */
    default boolean mayLaunch(Player actor, Location place) { return maySit(actor, place) && mayBuild(actor, place.getBlock()); }
    /**
     * Arrange a thing that stands about: turn an armor stand's limbs. No creature and no block, but whoever guards the
     * ground takes a hand at one for building there (WorldGuard and GriefPrevention both do), and is asked that.
     */
    default boolean mayArrange(Player actor, Entity stand) { return mayBuild(actor, stand.getLocation().getBlock()); }
    /**
     * Change a block as a hand with an item would: light it, grow it, set one down. Whoever guards the ground is
     * asked as for {@link #mayBuild}; besides, the game's own rule for a hand holds, and in adventure mode a hand
     * changes no block. {@link #mayBuild} by itself asks only whose ground it is, for an act that needs ground the
     * actor may build on and changes none of it (a likeness set down, loose things drawn in).
     */
    default boolean mayChange(Player actor, Block block) { return mayBuild(actor, block); }
    /**
     * Take a block away as a hand breaks it, and put nothing in its place. This is asked as a break and not as
     * {@link #mayBuild}, which asks about the block being put where it is: for a fire that question would be whether
     * the actor may light one there, which claim plugins answer by rules of their own. The game's rule for a hand
     * holds here too.
     */
    default boolean mayBreak(Player actor, Block block) { return mayBuild(actor, block); }

    /** Nobody guards anything: what tests and the test world use. */
    Wardens NONE = new Wardens() {
        @Override public boolean mayBuild(Player actor, Block block) { return true; }
        @Override public boolean mayUse(Player actor, Block block) { return true; }
        @Override public boolean mayTend(Player actor, Entity creature) { return true; }
        @Override public boolean mayArrange(Player actor, Entity stand) { return true; }
        @Override public boolean mayLaunch(Player actor, Location place) { return true; }
        @Override public boolean mayHarm(Player actor, Entity target) { return true; }
        @Override public boolean mayEnter(Player actor, Location place) { return true; }
    };

    /** The guards of this server. {@link #NONE} until the plugin has set its own. */
    static Wardens get() { return Holder.current; }
    static void set(Wardens wardens) { Holder.current = wardens == null ? NONE : wardens; }

    final class Holder {
        private static volatile Wardens current = NONE;
        private Holder() {}
    }
}
