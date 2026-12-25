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
 * <li>{@link #mayBuild}: change, place, break, light or grow a block;</li>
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

    /** Nobody guards anything: what tests and the test world use. */
    Wardens NONE = new Wardens() {
        @Override public boolean mayBuild(Player actor, Block block) { return true; }
        @Override public boolean mayUse(Player actor, Block block) { return true; }
        @Override public boolean mayTend(Player actor, Entity creature) { return true; }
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
