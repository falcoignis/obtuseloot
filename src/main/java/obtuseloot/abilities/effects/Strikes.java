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
                && target.getHealth() - event.getFinalDamage() > 0 ? target : null;
    }

    private abstract static class Strike extends Deed {
        Strike(DeedServer server, String key, double output, long recovery) { super(server, key, output, recovery); }
        @Override public boolean applicable(AbilityEventContext context) { return struck(context) != null; }
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var target = struck(context);
            return target == null ? null : strike(definition, player, target, output);
        }
        abstract Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output);
    }

    /** The creature struck glows through walls for a while, so it cannot slip away. */
    public static LiveAbilityEffect marking(DeedServer server) {
        return new Strike(server, "marking-strike", 8, 100) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (target.isGlowing()) return null;
                return did(definition, "marked " + named(target), target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> server.effect(target, "glowing", (int) (output * 20), 0));
            }
        };
    }

    /** A creature that was not after the holder is slowed by the first blow. */
    public static LiveAbilityEffect stagger(DeedServer server) {
        return new Strike(server, "staggering-blow", 3, 100) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (!(target instanceof Mob mob) || player.equals(mob.getTarget())) return null;
                return did(definition, "staggered " + named(target), target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> server.effect(target, "slowness", (int) (output * 20), 1));
            }
        };
    }

    /** A blow struck while sneaking pulls the creature to the holder instead of knocking it away. */
    public static LiveAbilityEffect grapple(DeedServer server) {
        return new Strike(server, "grapple-strike", 1.5, 60) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                var toward = player.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
                if (!player.isSneaking() || toward.lengthSquared() < 1) return null;
                var pull = toward.normalize().multiply(0.4 * output).setY(0.3);
                return did(definition, "pulled " + named(target) + " to you", target.getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> server.later(() -> { if (target.isValid()) target.setVelocity(pull); }));
            }
        };
    }

    /** Striking a creature that is after another player turns it on the holder. */
    public static LiveAbilityEffect guardian(DeedServer server) {
        return new Strike(server, "guardian-strike", 1, 40) {
            @Override Report strike(AbilityDefinition definition, Player player, LivingEntity target, double output) {
                if (!(target instanceof Mob mob) || !(mob.getTarget() instanceof Player other) || other.equals(player)) return null;
                return did(definition, "drew " + named(mob) + " away from " + other.getName(), mob.getUniqueId().toString(), AbilityOutcomeType.SOCIAL_SIGNAL,
                        () -> mob.setTarget(player));
            }
        };
    }

    /** What a slain creature drops lies at the holder's feet instead of where it fell, and is picked up like anything else. */
    public static LiveAbilityEffect reapersReach(DeedServer server) {
        return new Deed(server, "reapers-reach", 1, 0, true) {
            @Override public boolean applicable(AbilityEventContext context) { return context.liveEvent() instanceof EntityDeathEvent event && !event.getDrops().isEmpty(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (EntityDeathEvent) context.liveEvent();
                if (event.getEntity().getLocation().distanceSquared(player.getLocation()) < 4) return null; // it lies at their feet already
                return did(definition, context, "took what " + named(event.getEntity()) + " dropped", () -> {
                    var drops = List.copyOf(event.getDrops());
                    var fell = event.getEntity().getLocation();
                    event.getDrops().clear();
                    server.later(() -> {
                        var at = player.isOnline() && player.getWorld().equals(fell.getWorld()) ? player.getLocation() : fell;
                        for (var stack : drops) at.getWorld().dropItem(at, stack, item -> item.setPickupDelay(0));
                    });
                });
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
                var arrow = (AbstractArrow) ((ProjectileHitEvent) context.liveEvent()).getEntity();
                double reach = 8 * output;
                if (!arrow.getWorld().equals(player.getWorld()) || arrow.getLocation().distanceSquared(player.getLocation()) > reach * reach) return null;
                return did(definition, context, "the arrow came back", () -> server.later(() -> {
                    // Somebody may have taken it in the meantime, and then it is not there to give twice.
                    if (!arrow.isValid() || !player.isOnline() || !arrow.getWorld().equals(player.getWorld())) return;
                    var stack = arrow.getItemStack();
                    arrow.remove();
                    player.getWorld().dropItem(player.getLocation(), stack, item -> item.setPickupDelay(0));
                }));
            }
        };
    }
}
