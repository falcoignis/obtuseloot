package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.combat.CombatContext;
import obtuseloot.combat.CombatCredit;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.obtuseengine.ArtifactProcessor;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public class ReputationFeedListener implements Listener {
    private final java.util.function.Function<Player, obtuseloot.artifacts.Artifact> activeArtifact;
    private final obtuseloot.combat.CombatContextManager contexts;

    public ReputationFeedListener() {
        this(player -> ObtuseLoot.get().getArtifactItemStorage().activateHeld(player), ObtuseLoot.get().getCombatContextManager());
    }
    public ReputationFeedListener(java.util.function.Function<Player, obtuseloot.artifacts.Artifact> activeArtifact,
                                  obtuseloot.combat.CombatContextManager contexts) {
        this.activeArtifact = java.util.Objects.requireNonNull(activeArtifact);
        this.contexts = java.util.Objects.requireNonNull(contexts);
    }


    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Player attacker = CombatCredit.attacker(event.getDamager());
        if (attacker == null || activeArtifact.apply(attacker) == null) {
            return;
        }

        CombatContext context = contexts.get(attacker.getUniqueId());
        context.markCombat();
        if (event.getEntity() instanceof LivingEntity target) {
            context.addTarget(target.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() != event.getTo().getWorld()) {
            return; // another plugin may send the move to a different world, where a distance means nothing
        }

        CombatContext context = contexts.get(event.getPlayer().getUniqueId());
        long now = System.currentTimeMillis();
        if (!context.isInCombatWindow(now, RuntimeSettings.get().combatWindowMs())) {
            return;
        }

        double distance = event.getFrom().distance(event.getTo());
        if (distance > 0) {
            context.addMovement(distance);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !CombatCredit.dealtByHeldItem(killer, event.getDamageSource().getDirectEntity())) {
            return;
        }

        recordKillContext(killer, event.getEntity());
    }

    void recordKillContext(Player killer, Entity killed) {
        var artifact = activeArtifact.apply(killer);
        if (artifact == null) return;
        ArtifactReputation rep = artifact.getItemReputation();
        CombatContext context = contexts.get(killer.getUniqueId());

        long now = System.currentTimeMillis();
        context.addKillTimestamp(now);

        if (isBoss(killed)) {
            rep.recordBossKill();
        }

        int chain = context.countKillsWithinWindow(now, RuntimeSettings.get().killChainWindowMs());
        if (chain >= 2) {
            rep.recordKillChain(chain);
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "chaos");
        }

        if (context.getRecentTargets().size() >= RuntimeSettings.get().multiTargetChaosThreshold()) {
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "chaos");
        }

        if (killer.getHealth() <= RuntimeSettings.get().lowHealthThreshold() || context.isLowHealthFlag()) {
            ArtifactProcessor.applyReputationGainWithAwakening(artifact, rep, "survival");
        }
    }

    // Before EquipmentAbilityListener puts the holder's equipment away at HIGHEST.
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        recordHeldDeath(event.getEntity());
    }

    void recordHeldDeath(Player player) {
        var artifact = activeArtifact.apply(player);
        if (artifact == null) return;
        ArtifactReputation rep = artifact.getItemReputation();
        CombatContext context = contexts.get(player.getUniqueId());

        rep.resetOnDeath();
        context.resetTransient();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        CombatContext context = contexts.get(player.getUniqueId());
        double postDamageHealth = Math.max(0.0D, player.getHealth() - event.getFinalDamage());
        context.setLastKnownHealth(postDamageHealth);

        if (postDamageHealth <= RuntimeSettings.get().lowHealthThreshold()) {
            context.setLowHealthFlag(true);
            context.setLowHealthEnteredAt(System.currentTimeMillis());
        }
    }

    public boolean isBoss(Entity entity) {
        return RuntimeSettings.get().bossTypes().contains(entity.getType().name());
    }
}
