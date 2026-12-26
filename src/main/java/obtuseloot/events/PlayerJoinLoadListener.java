package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinLoadListener implements Listener {
    /**
     * How long an arriving player's items wait to be read ahead before they are read in place: one second. The read
     * is a few dozen small records and normally done within a tick or two; until then the items are simply not bound.
     */
    static final long ARRIVAL_WAIT_TICKS = 20L;

    /**
     * The profiles of what the player carries are read on the store's loader thread, and the player's abilities are
     * wired when that is done. Without this the first equipment check would read each worn item from storage on the
     * server thread, in the tick of the join. If the read takes longer than {@link #ARRIVAL_WAIT_TICKS}, the items
     * are read in place as before.
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Player player = event.getPlayer();
        var carried = new java.util.LinkedHashSet<String>();
        for (var stack : player.getInventory().getContents()) {
            String key = stack == null ? null : plugin.getArtifactItemStorage().readStorageKey(stack);
            if (key != null) carried.add(key);
        }
        var fetched = plugin.getArtifactManager().prefetchItems(carried);
        var equipment = plugin.getEquipmentAbilities();
        if (fetched.isDone() || equipment == null) {
            completeLoad(player);
            return;
        }
        var id = player.getUniqueId();
        Object hold = equipment.holdArrival(id);
        Runnable arrive = () -> {
            // Runs twice at most, when the read is done and when the wait is over; only the first finds the hold.
            if (equipment.endArrival(id, hold) && player.isOnline()) completeLoad(player);
        };
        var scheduler = plugin.getServer().getScheduler();
        fetched.thenRun(() -> {
            try {
                scheduler.runTask(plugin, arrive); // from the loader thread back to the server thread
            } catch (RuntimeException disabled) {
                // The plugin stopped meanwhile; nobody is left to wire.
            }
        });
        scheduler.runTaskLater(plugin, arrive, ARRIVAL_WAIT_TICKS);
    }

    /**
     * Loads the player's state and wires their abilities. If storage is unreadable this does nothing;
     * it runs again when the artifact and reputation managers report a recovered load.
     */
    public static void completeLoad(Player player) {
        ObtuseLoot plugin = ObtuseLoot.get();
        var playerId = player.getUniqueId();

        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation reputation = artifact == null ? null : artifact.getItemReputation();
        if (artifact == null || reputation == null) {
            return;
        }
        plugin.getArtifactManager().markDirty(artifact);
        plugin.getItemAbilityManager().rebuildSubscriptions(playerId, artifact, reputation, "player-join-load");
        plugin.getLoreEngine().refreshLore(player, artifact, reputation);
    }
}
