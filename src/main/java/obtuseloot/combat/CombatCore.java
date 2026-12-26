package obtuseloot.combat;

import obtuseloot.obtuseengine.ArtifactProcessor;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public class CombatCore implements Listener {

    // Last, so a hit that a protection plugin cancels earns nothing.
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCombatHit(EntityDamageByEntityEvent event) {
        // A blow an ability only asked about was never struck.
        if (obtuseloot.protection.Questions.asked(event)) return;
        Player attacker = CombatCredit.attacker(event.getDamager());
        if (attacker == null || attacker.equals(event.getEntity())
                || !(event.getEntity() instanceof LivingEntity) || event.getEntity() instanceof ArmorStand) {
            return;
        }
        ArtifactProcessor.processCombat(attacker, event);
    }
}
