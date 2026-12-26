package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;

/** What comes of how the holder moves, where they step and who is around. */
public final class Moves {
    private Moves() { }

    private abstract static class OnSneak extends Deed {
        OnSneak(DeedServer server, String key, double output, long recovery) { super(server, key, output, recovery); }
        @Override public boolean applicable(AbilityEventContext context) {
            return context.liveEvent() instanceof PlayerToggleSneakEvent event && event.isSneaking() && fits(event.getPlayer());
        }
        abstract boolean fits(Player player);
    }

    /** Sneaking while gliding throws the holder forward, as a rocket would. */
    public static LiveAbilityEffect glideBurst(DeedServer server) {
        return new OnSneak(server, "glide-burst", 1.5, 100) {
            @Override boolean fits(Player player) { return player.isGliding(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                // The server does not know how fast a gliding player flies, so a speed set from here could as well slow them.
                return did(definition, context, "the wind takes you", () -> { if (server.boost(player)) obtuseloot.movement.Moved.mark(player, 40); });
            }
        };
    }

    /** Sneaking while sprinting becomes a short slide in the direction the holder looks. */
    public static LiveAbilityEffect slide(DeedServer server) {
        return new OnSneak(server, "slide", 1.5, 60) {
            @Override boolean fits(Player player) { return player.isSprinting() && !player.isGliding() && !player.isSwimming() && !player.isFlying() && !player.isInsideVehicle(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var along = player.getLocation().getDirection().setY(0);
                if (along.lengthSquared() < 1.0E-6) return null;
                var push = along.normalize().multiply(0.5 * output).setY(player.getVelocity().getY());
                return did(definition, context, "you slide", () -> obtuseloot.movement.Thrown.player(player, push));
            }
        };
    }

    /**
     * Sneaking while falling from three blocks or more sends the holder straight down. That landing does not hurt them,
     * and whatever stands within three blocks of it is tossed up a little: each is asked for as for a blow, and one that
     * may not be harmed stays where it is.
     */
    public static LiveAbilityEffect groundSlam(DeedServer server) {
        return new OnSneak(server, "ground-slam", 1.5, 100) {
            @Override boolean fits(Player player) {
                return player.getFallDistance() >= 3 && !player.isGliding() && !player.isSwimming() && !player.isFlying() && !player.isInsideVehicle();
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var down = new org.bukkit.util.Vector(0, -Math.min(2.5, output), 0);
                return did(definition, context, "you dive", () -> server.dive(player, down, () -> {
                    for (var near : player.getNearbyEntities(3, 3, 3)) {
                        if (!(near instanceof org.bukkit.entity.LivingEntity creature) || !creature.isValid() || creature.isInsideVehicle()) continue;
                        if (obtuseloot.protection.Ask.harm(player, creature)) obtuseloot.movement.Thrown.entity(creature, new org.bukkit.util.Vector(0, 0.45, 0));
                    }
                    server.shown(player, player.getLocation(), 0, "dust_plume", "ring", "item.mace.smash_ground", 0.9f);
                }));
            }
        };
    }

    /** How near a wall counts as touching it: a player is 0.3 wide to each side, and need not scrape along it. */
    private static final double TOUCH = 0.45;

    /**
     * Sneaking in the air beside a wall kicks the holder off it: away from the wall and up, by one speed set once, and
     * the fall so far is forgotten. It moves nobody else and changes nothing in the world, so nobody is asked.
     */
    public static LiveAbilityEffect wallKick(DeedServer server) {
        return new OnSneak(server, "wall-kick", 1.5, 60) {
            @Override boolean fits(Player player) {
                return !player.isOnGround() && !player.isGliding() && !player.isSwimming() && !player.isFlying() && !player.isInsideVehicle() && away(player) != null;
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var away = away(player);
                if (away == null) return null;
                var kick = away.multiply(Math.min(0.9, 0.3 * output)).setY(Math.min(0.9, 0.4 * output));
                return did(definition, context, "you kick off the wall", () -> {
                    if (obtuseloot.movement.Thrown.player(player, kick) == null) return;
                    player.setFallDistance(0);
                    server.shown(player, player.getLocation(), 0, "cloud", "burst", "block.stone.step", 1.2f);
                });
            }
        };
    }
    /** The level way that leads off the walls the player touches, of length one; null where they touch none. */
    static org.bukkit.util.Vector away(Player player) {
        var at = player.getLocation();
        var world = at.getWorld();
        if (world == null) return null;
        int x = at.getBlockX(), y = at.getBlockY(), z = at.getBlockZ();
        double alongX = at.getX() - x, alongZ = at.getZ() - z;
        var away = new org.bukkit.util.Vector();
        if (alongX <= TOUCH && wall(world, x - 1, y, z)) away.setX(away.getX() + 1);
        if (alongX >= 1 - TOUCH && wall(world, x + 1, y, z)) away.setX(away.getX() - 1);
        if (alongZ <= TOUCH && wall(world, x, y, z - 1)) away.setZ(away.getZ() + 1);
        if (alongZ >= 1 - TOUCH && wall(world, x, y, z + 1)) away.setZ(away.getZ() - 1);
        return away.lengthSquared() < 1.0E-6 ? null : away.normalize();
    }
    /** Something to push off at the height of the feet or of the body. */
    private static boolean wall(org.bukkit.World world, int x, int y, int z) {
        return !world.getBlockAt(x, y, z).isPassable() || !world.getBlockAt(x, y + 1, z).isPassable();
    }

    /** Sneaking in the dark lets the holder see for a while. */
    public static LiveAbilityEffect nightEyes(DeedServer server) {
        return new OnSneak(server, "night-eyes", 45, 200) {
            @Override public boolean lends() { return true; }
            @Override public obtuseloot.abilities.sense.Sense.Reach reach() { return obtuseloot.abilities.sense.Sense.Reach.HOLDER; }
            @Override public obtuseloot.abilities.sense.Sense.Act lend(AbilityDefinition own, AbilityEventContext context, Player player, obtuseloot.abilities.sense.Thing at, Object thing) {
                return thing != player || !fits(player) ? null : lent(own, at, prepare(own, context, player, setOutput()));
            }
            @Override boolean fits(Player player) { return player.getEyeLocation().getBlock().getLightLevel() <= 4; }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                if (server.has(player, "night_vision")) return null;
                return did(definition, context, "your eyes open to the dark", () -> server.effect(player, "night_vision", (int) (output * 20), 0));
            }
        };
    }

    /** Farmland the holder lands on is not trampled. */
    public static LiveAbilityEffect lightStep(DeedServer server) {
        return new Deed(server, "light-step", 1, 0, true) {
            @Override public boolean amends() { return true; }
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof PlayerInteractEvent event && event.getAction() == org.bukkit.event.block.Action.PHYSICAL && event.getClickedBlock() != null
                        && event.getClickedBlock().getType() == org.bukkit.Material.FARMLAND;
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (PlayerInteractEvent) context.liveEvent();
                var block = event.getClickedBlock();
                return did(definition, "the soil holds", block.getX() + "," + block.getY() + "," + block.getZ(), AbilityOutcomeType.WORLD_INTERACTION, () -> event.setCancelled(true));
            }
        };
    }

    /**
     * Creatures of these kinds do not turn on the holder for being near or being looked at. One that the holder has
     * struck turns on them all the same: that is another reason, and it is left alone.
     */
    public static LiveAbilityEffect unnoticed(DeedServer server, String key, EntityType... kinds) {
        var by = EnumSet.copyOf(List.of(kinds));
        return new Deed(server, key, 1, 0, true) {
            @Override public boolean amends() { return true; }
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof EntityTargetLivingEntityEvent event && event.getReason() == EntityTargetEvent.TargetReason.CLOSEST_PLAYER && by.contains(event.getEntityType());
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (EntityTargetLivingEntityEvent) context.liveEvent();
                return did(definition, named(event.getEntity()) + " lets you be", event.getEntity().getUniqueId().toString(), AbilityOutcomeType.WORLD_INTERACTION, () -> event.setCancelled(true));
            }
        };
    }

    /** Players who come to share the holder's chunk walk faster for a while. The holder gains nothing by it alone. */
    public static LiveAbilityEffect companionsPace(DeedServer server) { return companionsPace(server, WitnessImprintEffect::playersInSameChunk); }
    static LiveAbilityEffect companionsPace(DeedServer server, Function<Player, List<Player>> present) {
        return new Deed(server, "companions-pace", 30, 200) {
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var company = present.apply(player).stream().filter(other -> !other.getUniqueId().equals(player.getUniqueId()) && seen(player, other) && !server.has(other, "speed")).toList();
                if (company.isEmpty()) return null;
                return did(definition, "your company walks faster", company.getFirst().getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.SOCIAL_SIGNAL,
                        () -> company.forEach(other -> server.effect(other, "speed", (int) (output * 20), 0)));
            }
        };
    }
}
