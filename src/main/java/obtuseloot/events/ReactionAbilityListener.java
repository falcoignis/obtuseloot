package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityInput;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.abilities.AbilityTrigger;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/**
 * Hands the game's own events to abilities that answer them at once: they may still change the event, so this runs
 * before the plugins that only watch. Nothing here knows any ability.
 */
public final class ReactionAbilityListener implements Listener {
    private static void react(Player player, AbilityTrigger trigger, boolean meant, double value, Event event) {
        var plugin = ObtuseLoot.get();
        if (plugin == null || plugin.getEquipmentAbilities() == null) return;
        var service = plugin.getEquipmentAbilities();
        if (!service.listens(player, trigger)) return;
        String world = player.getWorld().getName(), kind = player.getWorld().getEnvironment().name();
        service.dispatch(player, service.capture(player, AbilityInput.event()), trigger, value, AbilitySource.REACTION.id(),
                meant ? AbilityRuntimeContext.intentional(AbilitySource.REACTION, world, kind) : AbilityRuntimeContext.passive(AbilitySource.REACTION, world, kind), event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) react(player, AbilityTrigger.ON_HURT, false, event.getFinalDamage(), event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onAfflicted(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player && event.getAction() == EntityPotionEffectEvent.Action.ADDED) react(player, AbilityTrigger.ON_HURT, false, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onNoticed(EntityTargetLivingEntityEvent event) {
        if (!(event.getTarget() instanceof Player player)) return;
        // Smoke Veil lasts longer than the blow that raised it, and this is where a creature would find the player again.
        if (FINDING.contains(event.getReason()) && obtuseloot.abilities.effects.Wards.veiled(player.getUniqueId())) { event.setCancelled(true); return; }
        react(player, AbilityTrigger.ON_NOTICED, false, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onStrike(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK)
            react(player, AbilityTrigger.ON_STRIKE, true, event.getFinalDamage(), event);
    }

    private static final java.util.Set<org.bukkit.event.entity.EntityTargetEvent.TargetReason> FINDING = java.util.EnumSet.of(
            org.bukkit.event.entity.EntityTargetEvent.TargetReason.CLOSEST_PLAYER, org.bukkit.event.entity.EntityTargetEvent.TargetReason.CLOSEST_ENTITY,
            org.bukkit.event.entity.EntityTargetEvent.TargetReason.RANDOM_TARGET, org.bukkit.event.entity.EntityTargetEvent.TargetReason.REINFORCEMENT_TARGET);

    /** Watched only: the drops stay as the game and other plugins made them. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onSlay(EntityDeathEvent event) {
        var killer = event.getEntity().getKiller();
        if (killer != null && !(event.getEntity() instanceof Player)) react(killer, AbilityTrigger.ON_SLAY, true, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBreak(BlockDropItemEvent event) { react(event.getPlayer(), AbilityTrigger.ON_BLOCK_BREAK, true, 1, event); }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onLand(ProjectileHitEvent event) {
        if (event.getHitBlock() != null && event.getEntity() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player player)
            react(player, AbilityTrigger.ON_PROJECTILE_LAND, true, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEat(PlayerItemConsumeEvent event) { react(event.getPlayer(), AbilityTrigger.ON_EAT, true, 1, event); }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreed(EntityBreedEvent event) {
        if (event.getBreeder() instanceof Player player) react(player, AbilityTrigger.ON_BREED, true, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) react(event.getPlayer(), AbilityTrigger.ON_SNEAK, true, 1, event);
    }

    /** Stepping on a block is an interaction without a hand. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onTread(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL && event.getClickedBlock() != null && event.getClickedBlock().getType() == Material.FARMLAND
                && event.useInteractedBlock() != Event.Result.DENY) react(event.getPlayer(), AbilityTrigger.ON_TREAD, false, 1, event);
    }
}
