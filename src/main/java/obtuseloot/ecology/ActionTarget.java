package obtuseloot.ecology;

import org.bukkit.event.Event;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import java.util.Locale;

/** The exact block material an action was measured on; no grouping or adjacency between materials. */
public final class ActionTarget {
    /** A movement effect, such as a jump in the air. */
    public static final String NONE = "none";
    /** Reaching a remembered place. */
    public static final String PLACE = "place";
    /** Kinds that need no act on a thing: everybody moves and goes back to places. */
    static final java.util.Set<String> EVERYONES = java.util.Set.of(NONE, PLACE);
    private ActionTarget() { }

    /** Read when the observation is recorded, after the effect ran; a broken block is read from its captured state. */
    public static String of(Event event) {
        if (event instanceof PlayerInteractEvent interaction && interaction.getClickedBlock() != null)
            return key(interaction.getClickedBlock().getType().name());
        if (event instanceof BlockDropItemEvent drop) return key(drop.getBlockState().getType().name());
        if (event instanceof BlockEvent block) return key(block.getBlock().getType().name());
        return NONE;
    }
    public static boolean valid(String target) { return target != null && target.matches("[a-z0-9_]+"); }
    private static String key(String material) { return material.toLowerCase(Locale.ROOT); }
}
