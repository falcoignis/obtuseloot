package obtuseloot.events;

import obtuseloot.persistence.PlayerStateStore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.world.WorldSaveEvent;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

/**
 * The two moments at which the server's own timing matters to storage: a player is about to arrive, and a world is
 * about to be saved.
 */
public final class StoragePacingListener implements Listener {
    /**
     * How long a world save waits for the store's writer. An item is in the world as soon as it is made, and its
     * profile is with the writer; this lets the profile reach storage before the world that holds the item does.
     * Long enough for a writer that is keeping up, short enough that a storage problem does not stop the server.
     */
    static final long WORLD_SAVE_WAIT_MILLIS = 1_000L;
    /** After a wait that was not enough, further world saves do not wait again for this long: one save has several worlds. */
    static final long WAIT_AGAIN_AFTER_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final PlayerStateStore store;
    private final Logger logger;
    private final LongSupplier nanoClock;
    private boolean waitedInVain;
    private long waitedInVainAt;

    public StoragePacingListener(PlayerStateStore store, Logger logger) {
        this(store, logger, System::nanoTime);
    }

    StoragePacingListener(PlayerStateStore store, Logger logger, LongSupplier nanoClock) {
        this.store = store;
        this.logger = logger;
        this.nanoClock = nanoClock;
    }

    /**
     * Runs on a login thread, before the player exists on the server. Reads the player's own records into the
     * store's memory so that nothing waits for them on the server thread later. A login that was refused reads nothing.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        store.prefetchPlayer(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldSave(WorldSaveEvent event) {
        long now = nanoClock.getAsLong();
        if (waitedInVain && now - waitedInVainAt < WAIT_AGAIN_AFTER_NANOS) return;
        waitedInVain = !store.awaitWrites(WORLD_SAVE_WAIT_MILLIS);
        if (waitedInVain) {
            waitedInVainAt = nanoClock.getAsLong();
            logger.warning("[Persistence] Not everything was stored before the world save; the store keeps it and goes on trying. "
                    + "See /ol debug persistence status.");
        }
    }
}
