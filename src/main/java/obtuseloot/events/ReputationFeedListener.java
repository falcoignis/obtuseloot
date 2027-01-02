package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.artifacts.Artifact;
import obtuseloot.combat.CombatContext;
import obtuseloot.combat.CombatContextManager;
import obtuseloot.combat.CombatCredit;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.memory.ArtifactMemoryEvent;
import obtuseloot.obtuseengine.ArtifactProcessor;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public class ReputationFeedListener implements Listener {
    private static CombatContextManager contexts() { return ObtuseLoot.get().getCombatContextManager(); }
    private static Artifact held(Player player) { return ObtuseLoot.get().getArtifactItemStorage().activateHeld(player); }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() != event.getTo().getWorld()) {
            return; // another plugin may send the move to a different world, where a distance means nothing
        }

        CombatContext context = contexts().get(event.getPlayer().getUniqueId());
        long now = contexts().now();
        if (!context.isInCombatWindow(now, RuntimeSettings.get().combatWindowMs())) {
            return;
        }

        double distance = event.getFrom().distance(event.getTo());
        if (distance > 0) {
            context.addMovement(distance);
        }
    }

    // Last of all, so that a death another plugin calls off is no kill; EventCore, registered later, comes after this.
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = CombatCredit.killer(event);
        if (killer == null) {
            return;
        }

        recordKillContext(killer, event.getEntity());
    }

    void recordKillContext(Player killer, Entity killed) {
        var artifact = held(killer);
        if (artifact == null) return;
        ArtifactReputation rep = artifact.getItemReputation();
        CombatContext context = contexts().get(killer.getUniqueId());

        long now = contexts().now();
        ArtifactProcessor.enterFight(context, rep, now); // fire or a thorn may finish an enemy long after the last hit
        context.addKillTimestamp(now);

        if (isBoss(killed)) {
            rep.recordBossKill();
            if (rep.getBossKills() == 1) ArtifactProcessor.recordMemory(artifact, ArtifactMemoryEvent.FIRST_BOSS_KILL);
        }

        int chain = context.countKillsWithinWindow(now, RuntimeSettings.get().killChainWindowMs());
        if (chain >= 2) {
            rep.recordKillChain(chain);
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "chaos");
            ArtifactProcessor.recordMemoryOfFight(artifact, ArtifactMemoryEvent.MULTIKILL_CHAIN);
        }

        if (context.getRecentTargets().size() >= RuntimeSettings.get().multiTargetChaosThreshold()) {
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "chaos");
            ArtifactProcessor.recordMemoryOfFight(artifact, ArtifactMemoryEvent.CHAOS_RAMPAGE);
        }

        if (killer.getHealth() <= RuntimeSettings.get().lowHealthThreshold() || context.isLowHealthFlag()) {
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "survival");
        }
        // Badly hurt in this fight, and still standing when the enemy fell.
        if (context.isLowHealthFlag() && now - context.getLowHealthEnteredAt() <= RuntimeSettings.get().combatWindowMs()) {
            ArtifactProcessor.recordMemoryOfFight(artifact, ArtifactMemoryEvent.LOW_HEALTH_SURVIVAL);
        }
    }

    // Last of all, when the death is certain, but before EquipmentAbilityListener.Deaths puts the equipment away:
    // listeners of one priority are called in the order ObtuseEngine registers them.
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        recordHeldDeath(event.getEntity());
    }

    void recordHeldDeath(Player player) {
        var artifact = held(player);
        if (artifact == null) return;
        ArtifactReputation rep = artifact.getItemReputation();
        CombatContext context = contexts().get(player.getUniqueId());

        ArtifactProcessor.recordMemory(artifact, ArtifactMemoryEvent.PLAYER_DEATH_WHILE_BOUND);
        rep.resetOnDeath();
        context.resetTransient();
    }

    /** Watched only, and so last: a hurt that an ability or another plugin then refuses was no brush with death. */
    @EventHandler(ignoreCancelled = true, priority = org.bukkit.event.EventPriority.MONITOR)
    public void onPlayerDamaged(EntityDamageEvent event) {
        // A blow an ability only asked about was never struck.
        if (obtuseloot.protection.Questions.asked(event) || !(event.getEntity() instanceof Player player)) {
            return;
        }

        CombatContext context = contexts().get(player.getUniqueId());
        double postDamageHealth = Math.max(0.0D, player.getHealth() - event.getFinalDamage());
        context.setLastKnownHealth(postDamageHealth);

        if (postDamageHealth <= RuntimeSettings.get().lowHealthThreshold()) {
            context.setLowHealthFlag(true);
            context.setLowHealthEnteredAt(contexts().now());
        }
    }

    public boolean isBoss(Entity entity) {
        return RuntimeSettings.get().bossTypes().contains(entity.getType().name());
    }
}
