package obtuseloot.events;

import obtuseloot.combat.CombatCredit;
import obtuseloot.obtuseengine.ArtifactProcessor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

public class EventCore implements Listener {

    // After ReputationFeedListener, which records the boss, the chain and the low health of this kill.
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null && CombatCredit.dealtByHeldItem(killer, event.getDamageSource().getDirectEntity())) {
            ArtifactProcessor.processKill(killer);
        }
    }
}
