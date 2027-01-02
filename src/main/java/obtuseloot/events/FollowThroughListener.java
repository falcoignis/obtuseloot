package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.effects.ServerSurroundings;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.ecology.WorldPosition;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashSet;

/**
 * Watches what holders do. It settles whether earlier reports were acted on, and gives the items they have on
 * something to remember for their descendants. Nothing here changes the world or the action.
 */
public final class FollowThroughListener implements Listener {
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onClick(PlayerInteractEvent event) {
        // A punch that breaks nothing is no use of a block; breaking it is seen below.
        // What an ability only asked about, nobody did.
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && !obtuseloot.protection.Questions.asked(event)) acted(event.getPlayer(), event.getClickedBlock(), true);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent event) { if (!obtuseloot.protection.Questions.asked(event)) acted(event.getPlayer(), event.getBlock(), false); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onClickCreature(PlayerInteractEntityEvent event) { if (!obtuseloot.protection.Questions.asked(event)) acted(event.getPlayer(), event.getRightClicked(), true); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHit(EntityDamageByEntityEvent event) {
        // Their shot that strikes a creature is as much a dealing with it as a blow. Without it nothing a bow does or tells could ever be seen to matter.
        if (obtuseloot.protection.Questions.asked(event)) return;
        if (event.getDamager() instanceof Player player) acted(player, event.getEntity(), false);
        else if (event.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player player) acted(player, event.getEntity(), false);
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        ObtuseLoot.get().getLocalEcosystem().followThrough().forget(event.getPlayer().getUniqueId());
    }

    private void acted(Player player, Block block, boolean click) {
        acted(player, ServerSurroundings.seen(block, block.getBlockData()), click);
    }
    private void acted(Player player, Entity entity, boolean click) {
        if (!entity.equals(player)) acted(player, ServerSurroundings.thing(entity), click);
    }
    private void acted(Player player, Thing thing, boolean click) {
        var plugin = ObtuseLoot.get();
        var equipped = plugin.getEquipmentAbilities().equipped(player.getUniqueId()).values();
        if (equipped.isEmpty()) return;
        String words = thing.words(), circumstances = ServerSurroundings.holder(player).words();
        for (var item : equipped) {
            boolean met = item.artifact().addExperience(circumstances);
            if (item.artifact().addExperience(words) || met) plugin.getArtifactManager().markDirty(item.artifact());
        }
        plugin.getLocalEcosystem().acted(player.getUniqueId(), thing, click, WorldPosition.from(player.getLocation()));
    }

    /** Called about once a second; most of the time nobody is on the way to a remembered place. */
    public static void checkArrivals(ObtuseLoot plugin) {
        var ecosystem = plugin.getLocalEcosystem();
        for (var holder : ecosystem.followThrough().holders()) {
            var player = plugin.getServer().getPlayer(holder);
            if (player == null) continue;
            for (String place : new HashSet<>(ecosystem.followThrough().places(holder, ecosystem.pool().gameTick())))
                if (ServerSurroundings.arrived(player.getLocation(), place)) ecosystem.arrived(holder, place, WorldPosition.from(player.getLocation()));
        }
    }
}
