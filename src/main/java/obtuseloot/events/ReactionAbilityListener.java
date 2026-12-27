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
 * Hands the game's own events to abilities that answer them at once. An event that can still be refused comes by twice:
 * first, before the plugins that only watch, for the abilities that change the event itself; then, once it is settled
 * that it happens, for the abilities that do something to the world because of it. So nothing is done on account of a
 * blow or a broken block that a guard refuses after the first look. Nothing here knows any ability.
 */
public final class ReactionAbilityListener implements Listener {
    private static void react(Player player, AbilityTrigger trigger, boolean meant, double value, Event event) { react(player, trigger, meant, value, event, null); }
    private static void react(Player player, AbilityTrigger trigger, boolean meant, double value, Event event, Boolean amending) { react(player, trigger, meant, value, event, amending, null); }
    /**
     * What each shot in the air was loosed with. A shot belongs to the items that loosed it: seen on a server, an
     * arrow from one bow that landed after its holder had taken up another was answered by the other, at a place its
     * holder never aimed it, and left it recovering when its own arrow landed. Shots are forgotten with their entity.
     */
    private static final java.util.Map<org.bukkit.entity.Entity, obtuseloot.equipment.EquipmentAbilityService.Token> LOOSED =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** What a shot was loosed with if that is known, and otherwise what its shooter has on now, as for a shot from before the plugin was watching. */
    static <T> T loosedWith(java.util.Map<?, T> loosed, Object shot, java.util.function.Supplier<T> now) {
        T then = shot == null ? null : loosed.get(shot);
        return then != null ? then : now.get();
    }
    /**
     * {@code amending}: true on the first look at an event, false on the second, null for an event that is looked at once.
     * {@code shot}: the shot the event is about, if any; it is answered by what loosed it.
     */
    private static void react(Player player, AbilityTrigger trigger, boolean meant, double value, Event event, Boolean amending, org.bukkit.entity.Entity shot) {
        var plugin = ObtuseLoot.get();
        // A question of ours is not something that happened to anybody.
        if (plugin == null || plugin.getEquipmentAbilities() == null || obtuseloot.protection.Questions.asked(event)) return;
        var service = plugin.getEquipmentAbilities();
        // What a player does is what a new item of theirs is meant for, whether or not anything they hold answers it yet.
        // Counted on the first look, as it always was.
        if (!Boolean.FALSE.equals(amending) && plugin.getLocalEcosystem() != null)
            plugin.getLocalEcosystem().did(player.getUniqueId(), obtuseloot.ecology.ActionTarget.of(trigger, event));
        // A thrown trident is its own shot: it answers for its flight from wherever it is.
        var then = shot == null ? null : LOOSED.get(shot);
        var flown = service.flown(then, shot);
        if (!service.listens(player, trigger) && !service.listens(flown, player.getUniqueId(), trigger)) return;
        String world = player.getWorld().getName(), kind = player.getWorld().getEnvironment().name();
        service.dispatch(player, loosedWith(LOOSED, shot, () -> service.capture(player, AbilityInput.event())), trigger, value, AbilitySource.REACTION.id(),
                meant ? AbilityRuntimeContext.intentional(AbilitySource.REACTION, world, kind) : AbilityRuntimeContext.passive(AbilitySource.REACTION, world, kind), event, amending, flown);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onHurt(EntityDamageEvent event) { hurt(event, true); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHurtSettled(EntityDamageEvent event) { hurt(event, false); }
    private static void hurt(EntityDamageEvent event, boolean amending) {
        if (!(event.getEntity() instanceof Player player)) return;
        // A blow the shield took is no hurt: it is an occasion of its own, for the shield.
        if (blocked(event)) react(player, AbilityTrigger.ON_BLOCKED, true, event.getDamage(), event, amending);
        else react(player, AbilityTrigger.ON_HURT, false, event.getFinalDamage(), event, amending);
    }
    @SuppressWarnings("deprecation") // the game says in no other way that a shield took the blow
    private static boolean blocked(EntityDamageEvent event) {
        return event instanceof EntityDamageByEntityEvent && event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                && event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0;
    }

    /** A bow, a crossbow or a trident: whatever the holder sent flying with the item in their hand. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onShoot(org.bukkit.event.entity.EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player && event.getProjectile() instanceof org.bukkit.entity.Projectile shot) shot(player, shot, event);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onThrow(com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent event) {
        if (event.getProjectile() instanceof org.bukkit.entity.Trident) shot(event.getPlayer(), event.getProjectile(), event);
    }
    private static void shot(Player player, org.bukkit.entity.Projectile shot, Event event) {
        var plugin = ObtuseLoot.get();
        if (plugin != null && plugin.getEquipmentAbilities() != null) LOOSED.put(shot, plugin.getEquipmentAbilities().capture(player, AbilityInput.event()));
        onceThere(shot, plugin == null ? null : act -> plugin.getServer().getScheduler().runTask(plugin, act),
                () -> { if (player.isOnline()) react(player, AbilityTrigger.ON_SHOOT, true, 1, event, null, shot); });
        var stage = obtuseloot.abilities.verbs.Stage.live();
        // Only a shot that goes up has a highest point, and only the shots of those whose items care are watched.
        if (stage != null && plugin != null && plugin.getEquipmentAbilities() != null && shot.getVelocity().getY() > 0
                && plugin.getEquipmentAbilities().listens(player, AbilityTrigger.ON_PROJECTILE_APEX)) stage.watch(player, shot);
    }
    /**
     * A shot being loosed joins the world only when its event is over, and what an ability does to a shot is done to
     * one that is there. Seen on a server: asked during the event, no ability that steers, holds or pushes the
     * holder's own shot ever answered. So the loosing is answered at the start of the next tick, when the shot flies.
     */
    static void onceThere(org.bukkit.entity.Entity shot, java.util.function.Consumer<Runnable> nextTick, Runnable answer) {
        if (shot.isValid() || nextTick == null) answer.run();
        else nextTick.accept(answer);
    }
    /** Called by the plugin itself once a watched shot has stopped rising. */
    public static void highest(Player player, org.bukkit.entity.Projectile shot) {
        var event = new obtuseloot.events.ShotHighestEvent(player, shot);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) react(player, AbilityTrigger.ON_PROJECTILE_APEX, true, 1, event, null, shot);
    }

    /** How long after a throw of ours a "jump" is taken for the throw itself: time for the speed to reach the player's game and its answer to come back. */
    private static final int THROWN = 8;
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onJump(com.destroystokyo.paper.event.player.PlayerJumpEvent event) {
        // Whoever this plugin has just thrown up off the ground did not jump, though the server takes it for one. A
        // real jump cannot follow a throw this soon: a jump alone keeps a player off the ground for longer.
        if (obtuseloot.movement.Thrown.lately(event.getPlayer(), THROWN)) return;
        react(event.getPlayer(), AbilityTrigger.ON_JUMP, true, 1, event);
    }

    /** Watched only. What was made is something the holder has met, so an item can come to ask for it by name. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onCraft(org.bukkit.event.inventory.CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || event.getRecipe().getResult().getType().isAir()) return;
        var plugin = ObtuseLoot.get();
        if (plugin == null || plugin.getEquipmentAbilities() == null) return;
        String made = event.getRecipe().getResult().getType().name().toLowerCase(java.util.Locale.ROOT) + "[]";
        for (var item : plugin.getEquipmentAbilities().equipped(player.getUniqueId()).values())
            if (item.artifact().addExperience(made)) plugin.getArtifactManager().markDirty(item.artifact());
        react(player, AbilityTrigger.ON_CRAFT, true, 1, event);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onAfflicted(EntityPotionEffectEvent event) { afflicted(event, true); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onAfflictedSettled(EntityPotionEffectEvent event) { afflicted(event, false); }
    private static void afflicted(EntityPotionEffectEvent event, boolean amending) {
        if (event.getEntity() instanceof Player player && event.getAction() == EntityPotionEffectEvent.Action.ADDED) react(player, AbilityTrigger.ON_HURT, false, 1, event, amending);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onNoticed(EntityTargetLivingEntityEvent event) {
        if (!(event.getTarget() instanceof Player player)) return;
        // Smoke Veil lasts longer than the blow that raised it, and this is where a creature would find the player again.
        if (FINDING.contains(event.getReason()) && obtuseloot.abilities.effects.Wards.veiled(player.getUniqueId())) { event.setCancelled(true); return; }
        // A creature drawn to the holder's likeness finds the likeness again, not the holder.
        var bonds = obtuseloot.abilities.verbs.Bonds.live();
        if (bonds != null && FINDING.contains(event.getReason()) && event.getEntity() instanceof org.bukkit.entity.Mob mob) {
            var likeness = bonds.drawnTo(mob, player);
            if (likeness != null) { event.setTarget(likeness); return; }
        }
        react(player, AbilityTrigger.ON_NOTICED, false, 1, event, true);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onNoticedSettled(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player) react(player, AbilityTrigger.ON_NOTICED, false, 1, event, false);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onStrike(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK)
            react(player, AbilityTrigger.ON_STRIKE, true, event.getFinalDamage(), event);
        // A shot that struck: this is the blow as the server let it land, not the touch that a protected creature shrugs off.
        else if (event.getDamager() instanceof org.bukkit.entity.Projectile shot && shot.getShooter() instanceof Player shooter
                && event.getEntity() instanceof LivingEntity struck && struck != shooter)
            react(shooter, AbilityTrigger.ON_PROJECTILE_HIT, true, event.getFinalDamage(), event, null, shot);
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
    public void onBreak(BlockDropItemEvent event) { react(event.getPlayer(), AbilityTrigger.ON_BLOCK_BREAK, true, 1, event, true); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreakSettled(BlockDropItemEvent event) { react(event.getPlayer(), AbilityTrigger.ON_BLOCK_BREAK, true, 1, event, false); }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onLand(ProjectileHitEvent event) {
        if (event.getHitBlock() != null && event.getEntity() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player player)
            react(player, AbilityTrigger.ON_PROJECTILE_LAND, true, 1, event, null, arrow);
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
    public void onTread(PlayerInteractEvent event) { tread(event, true); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onTreadSettled(PlayerInteractEvent event) { tread(event, false); }
    private static void tread(PlayerInteractEvent event, boolean amending) {
        if (event.getAction() == Action.PHYSICAL && event.getClickedBlock() != null && event.getClickedBlock().getType() == Material.FARMLAND
                && event.useInteractedBlock() != Event.Result.DENY) react(event.getPlayer(), AbilityTrigger.ON_TREAD, false, 1, event, amending);
    }
}
