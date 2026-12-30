package obtuseloot.protection;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * How an ability asks {@link Wardens}. It also keeps in mind that somebody refused, so that whoever ran the ability can
 * tell "there was nothing to do" from "it was not allowed": the second costs nothing and, after a click, is told.
 */
public final class Ask {
    private Ask() { }
    /** Why an ability that was refused did nothing, as its result says it. */
    public static final String REASON = "guard-refused";
    // Abilities run on the server thread, one at a time. Kept per thread so that tests running side by side do not
    // hear each other's refusals.
    private static final ThreadLocal<Boolean> REFUSED = ThreadLocal.withInitial(() -> false);

    public static boolean build(Player actor, Block block) { return heard(Wardens.get().mayBuild(actor, block)); }
    /** A block changed as a hand with an item would change it: see {@link Wardens#mayChange}. */
    public static boolean change(Player actor, Block block) { return heard(Wardens.get().mayChange(actor, block)); }
    /** A block taken away as a hand breaks it: see {@link Wardens#mayBreak}. */
    public static boolean breaking(Player actor, Block block) { return heard(Wardens.get().mayBreak(actor, block)); }
    public static boolean use(Player actor, Block block) { return heard(Wardens.get().mayUse(actor, block)); }
    public static boolean tend(Player actor, Entity creature) { return heard(Wardens.get().mayTend(actor, creature)); }
    public static boolean harm(Player actor, Entity target) { return heard(Wardens.get().mayHarm(actor, target)); }
    public static boolean enter(Player actor, Location place) { return heard(Wardens.get().mayEnter(actor, place)); }
    /** An armor stand's limbs turned: see {@link Wardens#mayArrange}. */
    public static boolean arrange(Player actor, Entity stand) { return heard(Wardens.get().mayArrange(actor, stand)); }
    /** A seat taken at a place: see {@link Wardens#maySit}. */
    public static boolean sit(Player actor, Location place) { return heard(Wardens.get().maySit(actor, place)); }
    /** A boat set down where one swims, and got into: see {@link Wardens#mayLaunch}. */
    public static boolean launch(Player actor, Location place) { return heard(Wardens.get().mayLaunch(actor, place)); }

    private static boolean heard(boolean allowed) {
        if (!allowed) REFUSED.set(true);
        return allowed;
    }

    /** Forgets earlier refusals: called before an ability looks at what it could do. */
    public static void begin() { REFUSED.set(false); }
    /** Whether anything asked since {@link #begin} was refused. */
    public static boolean refused() { return REFUSED.get(); }
}
