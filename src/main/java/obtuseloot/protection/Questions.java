package obtuseloot.protection;

import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The standard events this plugin calls only to ask. Nothing has been placed, clicked or struck: the event is the one
 * way every claim or region plugin understands the question. Once those have answered, this listener reads the answer
 * and takes the event back by cancelling it, so that a plugin that only watches does not log a block that was never
 * placed, pay for it, or start a fight over a blow that was never struck.
 *
 * <p>That holds for a watcher that ignores cancelled events and was registered after this listener, which
 * {@code loadbefore} in plugin.yml arranges for the ones named there. A watcher registered earlier, or one that looks
 * at cancelled events too, still sees the question.
 */
public final class Questions implements Listener {
    private static final Set<Event> ASKED = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));
    private static final Map<Event, Boolean> HEARD = Collections.synchronizedMap(new IdentityHashMap<>());
    /** How many questions are out just now, so that every other event costs one look at a number. */
    private static volatile int open;

    /** Whether this very event is a question of ours and not something that happened. Our own listeners skip those. */
    public static boolean asked(Event event) { return open > 0 && ASKED.contains(event); }

    /**
     * Calls {@code question} and returns the answer. {@code unheard} reads it from the event itself where this listener
     * is not registered, as in a test.
     */
    static boolean ask(Event question, Consumer<Event> events, BooleanSupplier unheard) {
        ASKED.add(question); open++;
        try { events.accept(question); }
        finally { ASKED.remove(question); open--; }
        Boolean heard = HEARD.remove(question);
        return heard != null ? heard : unheard.getAsBoolean();
    }

    private static boolean hear(Event event, boolean allowed) {
        if (!asked(event)) return false;
        HEARD.put(event, allowed);
        return true;
    }

    // Every handler runs last and on cancelled events too: the answer is whatever the event says by then.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBuild(BlockPlaceEvent event) { if (hear(event, built(event))) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent event) { if (hear(event, !event.isCancelled())) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUse(PlayerInteractEvent event) { if (hear(event, used(event))) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onTend(PlayerInteractEntityEvent event) { if (hear(event, !event.isCancelled())) event.setCancelled(true); }
    /** The server keeps the listeners to a hand at a spot on something apart from those to a hand on it. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onTendAt(PlayerInteractAtEntityEvent event) { onTend(event); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onHarm(EntityDamageByEntityEvent event) { if (hear(event, !event.isCancelled())) event.setCancelled(true); }

    static boolean built(BlockPlaceEvent event) { return !event.isCancelled() && event.canBuild(); }
    static boolean used(PlayerInteractEvent event) { return event.useInteractedBlock() != Event.Result.DENY; }
}
