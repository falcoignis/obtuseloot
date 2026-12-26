package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityPotionEffectEvent;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Abilities that answer what is about to happen to the holder. None of them is armor: each meets one kind of mishap. */
public final class Wards {
    private Wards() { }
    /** Three hearts: below this a holder is in trouble. */
    static final double WEAK = 6;

    /** Takes up to its output in points off damage of these causes, and may put right what caused it. */
    public static LiveAbilityEffect against(DeedServer server, String key, double points, long recovery, boolean quiet, String told,
                                            Consumer<Player> also, DamageCause... causes) {
        var from = EnumSet.copyOf(List.of(causes));
        return new Deed(server, key, points, recovery, quiet) {
            @Override public boolean amends() { return true; }
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof EntityDamageEvent event && from.contains(event.getCause());
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (EntityDamageEvent) context.liveEvent();
                double spared = Math.min(event.getDamage(), output);
                if (!(spared > 0)) return null;
                // What recurs every few ticks, like a hot floor, is one observation while it lasts.
                return did(definition, told, quiet ? event.getCause().name() : String.valueOf(context.gameTick()), AbilityOutcomeType.WORLD_INTERACTION, () -> {
                    if (spared >= event.getDamage()) event.setCancelled(true); else event.setDamage(event.getDamage() - spared);
                    also.accept(player);
                });
            }
        };
    }

    private static boolean leavesWeak(AbilityEventContext context) {
        if (!(context.liveEvent() instanceof EntityDamageEvent event) || !(event.getEntity() instanceof Player player)) return false;
        double left = player.getHealth() - event.getFinalDamage();
        return event.getFinalDamage() > 0 && left > 0 && left <= WEAK; // a blow that did nothing leaves nobody weak
    }

    /** A blow that leaves the holder weak lets them run. */
    public static LiveAbilityEffect secondWind(DeedServer server) {
        return new Deed(server, "second-wind", 5, 400) {
            @Override public boolean applicable(AbilityEventContext context) { return leavesWeak(context); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                if (server.has(player, "speed")) return null;
                return did(definition, context, "you run for your life", () -> server.effect(player, "speed", (int) (output * 20), 1));
            }
        };
    }

    private static final java.util.Map<java.util.UUID, Long> VEILED = new java.util.concurrent.ConcurrentHashMap<>();
    /** Whether creatures cannot pick this player out just now. Without this they would find the player again within a second. */
    public static boolean veiled(java.util.UUID player) {
        Long until = VEILED.get(player);
        if (until == null) return false;
        if (until - System.nanoTime() > 0) return true;
        VEILED.remove(player);
        return false;
    }
    private static void veil(java.util.UUID player, double seconds) {
        long now = System.nanoTime();
        if (VEILED.size() > 256) VEILED.values().removeIf(until -> until - now <= 0);
        VEILED.put(player, now + (long) (seconds * 1.0E9));
    }

    /** A blow that leaves the holder weak makes the creatures hunting them lose sight of them. */
    public static LiveAbilityEffect smokeVeil(DeedServer server) {
        return new Deed(server, "smoke-veil", 3, 400) {
            @Override public boolean applicable(AbilityEventContext context) { return leavesWeak(context); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var hunters = player.getNearbyEntities(12, 6, 12).stream().filter(near -> near instanceof Mob mob && player.equals(mob.getTarget())).map(Mob.class::cast).toList();
                if (hunters.isEmpty()) return null;
                return did(definition, context, count(hunters.size(), "creature loses", "creatures lose") + " sight of you", () -> {
                    veil(player.getUniqueId(), output);
                    hunters.forEach(mob -> mob.setTarget(null));
                });
            }
        };
    }

    private static final Set<String> HARMFUL = Set.of("poison", "wither", "hunger", "weakness", "slowness", "mining_fatigue", "nausea", "blindness", "darkness");
    private static final Set<EntityPotionEffectEvent.Cause> NOT_AN_ATTACK = EnumSet.of(EntityPotionEffectEvent.Cause.COMMAND, EntityPotionEffectEvent.Cause.PLUGIN, EntityPotionEffectEvent.Cause.UNKNOWN);

    /** Refuses a harmful effect as it sets in. What a command or another plugin gives is left alone. */
    public static LiveAbilityEffect cleanBlood(DeedServer server) {
        return new Deed(server, "clean-blood", 1, 300) {
            @Override public boolean amends() { return true; }
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof EntityPotionEffectEvent event && event.getNewEffect() != null && !NOT_AN_ATTACK.contains(event.getCause())
                        && HARMFUL.contains(event.getNewEffect().getType().getKey().getKey());
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (EntityPotionEffectEvent) context.liveEvent();
                return did(definition, context, "shook off " + words(event.getNewEffect().getType().getKey().getKey()), () -> event.setCancelled(true));
            }
        };
    }

    /** Whoever strikes the holder's raised shield is thrown back. */
    public static LiveAbilityEffect shieldShove(DeedServer server) {
        return new Deed(server, "shield-shove", 1.5, 60) {
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof EntityDamageByEntityEvent event && event.getEntity() instanceof Player player && player.isBlocking()
                        && event.getFinalDamage() <= 0 && event.getDamager() instanceof LivingEntity;
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var blow = (EntityDamageByEntityEvent) context.liveEvent();
                var attacker = (LivingEntity) blow.getDamager();
                var away = attacker.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
                if (away.lengthSquared() < 1.0E-6) away = player.getLocation().getDirection().setY(0);
                if (away.lengthSquared() < 1.0E-6) return null;
                var push = away.normalize().multiply(0.5 * output).setY(0.35);
                // The blow may still have been taken back by then, and a blow that was not struck shoves nobody.
                return did(definition, context, "shoved " + named(attacker) + " back",
                        () -> server.later(() -> { if (!blow.isCancelled() && attacker.isValid()) obtuseloot.movement.Thrown.entity(attacker, push); }));
            }
        };
    }

    /**
     * A shot the holder's raised shield stops goes back the way it came. Nobody is asked: whoever shot struck first, and
     * the shot is still theirs, so what it hits on the way back is hit as by any shot and answered for by the game.
     */
    public static LiveAbilityEffect returnedFire(DeedServer server) {
        return new Deed(server, "returned-fire", 1.0, 80) {
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof EntityDamageByEntityEvent event && event.getEntity() instanceof Player player && player.isBlocking()
                        && event.getFinalDamage() <= 0 && event.getDamager() instanceof org.bukkit.entity.AbstractArrow;
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var blow = (EntityDamageByEntityEvent) context.liveEvent();
                var shot = (org.bukkit.entity.AbstractArrow) blow.getDamager();
                var came = shot.getVelocity();
                if (came.lengthSquared() < 1.0E-4) return null;
                // As fast as it came, or by that share of it: never faster than half as fast again.
                var back = came.clone().multiply(-Math.min(1.5, output));
                // The game turns a stopped shot about and lets it drop. Once it has, it is sent on its way back instead.
                return did(definition, context, "sent the shot back", () -> server.later(() -> {
                    if (blow.isCancelled() || !shot.isValid()) return;
                    shot.setVelocity(back);
                    server.shown(player, shot.getLocation(), 0.4, "electric_spark", "ring", "item.shield.block", 1.6f);
                }));
            }
        };
    }
}
