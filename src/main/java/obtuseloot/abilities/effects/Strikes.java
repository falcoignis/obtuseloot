package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.util.List;

/** What a blow, a kill or a shot does besides its damage. None of these adds any. */
public final class Strikes {
    private Strikes() { }

    /** Whoever was struck and is still standing afterwards, or null. */
    private static LivingEntity struck(AbilityEventContext context) {
        return context.liveEvent() instanceof EntityDamageByEntityEvent event && event.getEntity() instanceof LivingEntity target
                && !(target instanceof org.bukkit.entity.ArmorStand) && target.getHealth() - event.getFinalDamage() > 0 ? target : null;
    }

    private abstract static class Strike extends Deed {
        Strike(DeedServer server, String key, double output, long recovery) { super(server, key, output, recovery); }
        @Override public boolean applicable(AbilityEventContext context) { return struck(context) != null; }
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var target = struck(context);
            return target == null ? null : strike(definition, context, player, target, output);
        }
        /** A strike that has to know of the blow itself answers here; any other answers below. */
        Report strike(AbilityDefinition definition, AbilityEventContext context, Player player, LivingEntity target, double output) { return strike(definition, player, target, output); }
        Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) { return null; }
    }

    /** The creature struck glows through walls for a while, so it cannot slip away. */
    public static LiveAbilityEffect marking(DeedServer server) {
        return new Strike(server, "marking-strike", 8, 100) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (target.isGlowing() || server.has(target, "glowing")) return null;
                return did(definition, "marked " + named(target), target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> server.effect(target, "glowing", (int) (output * 20), 0));
            }
        };
    }

    /** A creature that was not after the holder is slowed by the first blow. */
    public static LiveAbilityEffect stagger(DeedServer server) {
        return new Strike(server, "staggering-blow", 3, 100) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (!(target instanceof Mob mob) || player.equals(mob.getTarget()) || server.has(target, "slowness")) return null;
                return did(definition, "staggered " + named(target), target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> server.effect(target, "slowness", (int) (output * 20), 1));
            }
        };
    }

    /** A blow struck while sneaking pulls the creature to the holder instead of knocking it away. */
    public static LiveAbilityEffect grapple(DeedServer server) {
        return new Strike(server, "grapple-strike", 1.5, 60) {
            @Override Report strike(AbilityDefinition definition, AbilityEventContext context, Player player, LivingEntity target, double output) {
                var blow = (EntityDamageByEntityEvent) context.liveEvent();
                var toward = player.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
                if (!player.isSneaking() || toward.lengthSquared() < 1) return null;
                var pull = toward.normalize().multiply(0.4 * output).setY(0.3);
                return did(definition, "pulled " + named(target) + " to you", target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        // The blow may still have been taken back by then, and a blow that was not struck pulls nobody.
                        () -> server.later(() -> { if (!blow.isCancelled() && target.isValid()) obtuseloot.movement.Thrown.entity(target, pull); }));
            }
        };
    }

    /**
     * Striking a creature that is after another player turns every creature hunting that player on the holder. The one
     * struck would turn anyway, so this counts only when there are others.
     */
    public static LiveAbilityEffect guardian(DeedServer server) {
        return new Strike(server, "guardian-strike", 1, 100) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (!(target instanceof Mob mob) || !(mob.getTarget() instanceof Player other) || other.equals(player)) return null;
                double reach = 10 * output;
                var pack = other.getNearbyEntities(reach, reach / 2, reach).stream().filter(near -> near instanceof Mob hunter && !near.equals(mob) && other.equals(hunter.getTarget()))
                        .map(Mob.class::cast).toList();
                if (pack.isEmpty()) return null;
                return did(definition, "drew " + count(pack.size() + 1, "creature", "creatures") + " away from " + other.getName(), other.getUniqueId().toString(), AbilityOutcomeType.SOCIAL_SIGNAL,
                        () -> { mob.setTarget(player); pack.forEach(hunter -> hunter.setTarget(player)); });
            }
        };
    }

    /**
     * What a slain creature drops comes to the holder, who picks it up like anything else. The drops themselves are left
     * as the game and other plugins made them: only where they lie changes, once they lie there.
     */
    public static LiveAbilityEffect reapersReach(DeedServer server) {
        return new Deed(server, "reapers-reach", 1, 0, true) {
            @Override public boolean applicable(AbilityEventContext context) { return context.liveEvent() instanceof EntityDeathEvent event && !event.getDrops().isEmpty(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (EntityDeathEvent) context.liveEvent();
                var fell = event.getEntity().getLocation();
                if (!player.getWorld().equals(fell.getWorld()) || fell.distanceSquared(player.getLocation()) < 4) return null; // it lies at their feet already
                var dropped = List.copyOf(event.getDrops());
                return did(definition, context, "took what " + named(event.getEntity()) + " dropped", () -> server.later(() -> {
                    if (event.isCancelled() || !player.isOnline() || !player.getWorld().equals(fell.getWorld())) return;
                    for (var near : fell.getWorld().getNearbyEntities(fell, 2, 2, 2))
                        if (near instanceof org.bukkit.entity.Item item && item.isValid() && item.getTicksLived() <= 3 && dropped.stream().anyMatch(stack -> stack.isSimilar(item.getItemStack()))) {
                            item.teleport(player.getLocation()); item.setPickupDelay(0);
                        }
                }));
            }
        };
    }

    /** An arrow that hit nothing but a block lies at the holder's feet again. Arrows that cannot be picked up stay where they are. */
    public static LiveAbilityEffect arrowRecall(DeedServer server) {
        return new Deed(server, "arrow-recall", 4, 40) {
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof ProjectileHitEvent event && event.getHitBlock() != null && event.getEntity() instanceof AbstractArrow arrow
                        && !(arrow instanceof Trident) && arrow.getPickupStatus() == AbstractArrow.PickupStatus.ALLOWED;
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var landed = (ProjectileHitEvent) context.liveEvent();
                var arrow = (AbstractArrow) landed.getEntity();
                double reach = 8 * output;
                if (!arrow.getWorld().equals(player.getWorld())) return null;
                double away = arrow.getLocation().distanceSquared(player.getLocation());
                if (away > reach * reach || away < 9) return null; // an arrow at the holder's feet has not gone anywhere
                return did(definition, context, "the arrow came back", () -> server.later(() -> {
                    // Somebody may have taken it in the meantime, and then it is not there to give twice.
                    if (landed.isCancelled() || !arrow.isValid() || !player.isOnline() || !arrow.getWorld().equals(player.getWorld())) return;
                    var stack = arrow.getItemStack();
                    arrow.remove();
                    player.getWorld().dropItem(player.getLocation(), stack, item -> item.setPickupDelay(0));
                }));
            }
        };
    }
}
