package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.ecology.Fortunes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Reads how a player stands in what the game counts for everybody: health, food, experience and what they pick up.
 * {@link Fortunes} compares that before and after whatever happens to them. Nothing here changes anything.
 */
public final class FortuneListener implements Listener {
    /** Things picked up since the player came; only how it grows is used. */
    private final Map<UUID, Long> picked = new HashMap<>();

    /** How the player stands now, or null when they are not on the server. */
    public Fortunes.Standing standing(UUID id) {
        var plugin = ObtuseLoot.get();
        Player player = plugin == null ? null : plugin.getServer().getPlayer(id);
        if (player == null || !player.isOnline()) return null;
        // Somebody who is dead has no health left, whatever the game has already set for their return.
        double health = player.isDead() ? 0 : player.getHealth() + player.getAbsorptionAmount();
        return new Fortunes.Standing(health, player.getFoodLevel() + player.getSaturation(), player.calculateTotalExperiencePoints(),
                picked.getOrDefault(id, 0L));
    }

    /** Whether the player looks on as a spectator, by an item or in any other way: nothing strikes them and they do nothing. */
    public boolean elsewhere(UUID id) {
        var plugin = ObtuseLoot.get();
        Player player = plugin == null ? null : plugin.getServer().getPlayer(id);
        return player != null && player.getGameMode() == org.bukkit.GameMode.SPECTATOR;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) picked.merge(player.getUniqueId(), (long) event.getItem().getItemStack().getAmount(), Long::sum);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        var plugin = ObtuseLoot.get();
        if (plugin != null && plugin.getLocalEcosystem() != null) plugin.getLocalEcosystem().died(event.getEntity().getUniqueId());
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        picked.remove(event.getPlayer().getUniqueId());
        var plugin = ObtuseLoot.get();
        if (plugin != null && plugin.getLocalEcosystem() != null) plugin.getLocalEcosystem().left(event.getPlayer().getUniqueId());
    }
}
