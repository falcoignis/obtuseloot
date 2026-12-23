package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import obtuseloot.abilities.sense.Thing;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Furnace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wolf;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** What a right-click with the item in hand does to the creature, player or block clicked. */
public final class Gestures {
    private Gestures() { }

    private abstract static class OnCreature extends Deed {
        OnCreature(DeedServer server, String key, double output, long recovery) { super(server, key, output, recovery); }
        static Entity clicked(AbilityEventContext context) {
            return context.liveEvent() instanceof PlayerInteractEntityEvent event && event.getRightClicked().isValid() && !event.getRightClicked().isDead() ? event.getRightClicked() : null;
        }
        @Override public boolean applicable(AbilityEventContext context) { return clicked(context) != null && fits(clicked(context), context); }
        abstract boolean fits(Entity clicked, AbilityEventContext context);
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var clicked = clicked(context);
            return clicked == null || !clicked.getWorld().equals(player.getWorld()) || !fits(clicked, context) ? null : act(definition, context, player, clicked, output);
        }
        abstract Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output);
    }

    private static boolean ownPet(Entity entity, Player player) {
        return entity instanceof Tameable pet && pet.isTamed() && player.getUniqueId().equals(pet.getOwnerUniqueId());
    }

    /** Clicking a farm animal calls the others of its kind around it to the holder. */
    public static LiveAbilityEffect shepherdsCall(DeedServer server) {
        return new OnCreature(server, "shepherds-call", 4, 100) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Animals; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                double reach = 4 + 2 * output;
                var flock = new ArrayList<Mob>(List.of((Mob) clicked));
                for (Entity near : clicked.getNearbyEntities(reach, 4, reach)) if (near instanceof Mob mob && near.getType() == clicked.getType() && !mob.isLeashed()) flock.add(mob);
                return did(definition, count(flock.size(), words(clicked.getType().name()) + " comes", words(clicked.getType().name()) + " come") + " to you",
                        clicked.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> flock.forEach(mob -> mob.getPathfinder().moveTo(player, 1.2)));
            }
        };
    }

    private static boolean angry(Entity entity) {
        return entity instanceof Mob mob && (mob.getTarget() != null || mob instanceof Wolf wolf && wolf.isAngry() || mob instanceof Bee bee && bee.getAnger() > 0
                || mob instanceof PigZombie piglin && piglin.isAngry());
    }
    private static final Set<String> TEMPERED = Set.of("WOLF", "BEE", "ZOMBIFIED_PIGLIN", "IRON_GOLEM", "POLAR_BEAR", "LLAMA", "TRADER_LLAMA", "PANDA", "DOLPHIN", "GOAT");

    /** Clicking an angry animal that is not a monster calms it. */
    public static LiveAbilityEffect soothingHand(DeedServer server) {
        return new OnCreature(server, "soothing-hand", 1, 200) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return TEMPERED.contains(clicked.getType().name()) && angry(clicked); }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                return did(definition, "calmed " + named(clicked), clicked.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.WORLD_INTERACTION, () -> {
                    ((Mob) clicked).setTarget(null);
                    if (clicked instanceof Wolf wolf) wolf.setAngry(false);
                    if (clicked instanceof Bee bee) bee.setAnger(0);
                    if (clicked instanceof PigZombie piglin) piglin.setAngry(false);
                });
            }
        };
    }

    /** Clicking a hurt player or one of the holder's own animals gives them some of the holder's health. */
    public static LiveAbilityEffect mendersTouch(DeedServer server) {
        return new OnCreature(server, "menders-touch", 4, 100) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Player || clicked instanceof Tameable; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                if (!(clicked instanceof Player) && !ownPet(clicked, player)) return null;
                var hurt = (LivingEntity) clicked;
                double given = Math.floor(Math.min(output, Math.min(hurt.getMaxHealth() - hurt.getHealth(), player.getHealth() - 2)));
                if (given < 1) return null;
                return did(definition, "gave " + count((int) given, "point", "points") + " of your health to " + named(hurt), hurt.getUniqueId() + ":" + context.gameTick(),
                        AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                            player.setHealth(player.getHealth() - given);
                            hurt.heal(given);
                            if (hurt instanceof Player other) other.sendActionBar(chat(definition.name() + ": " + player.getName() + " gave you some of their health"));
                        });
            }
        };
    }

    /** Sneaking and clicking a player hands them one of what the holder's other hand holds. */
    public static LiveAbilityEffect openHand(DeedServer server) {
        return new OnCreature(server, "open-hand", 1, 20) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) {
                return clicked instanceof Player && ((PlayerInteractEntityEvent) context.liveEvent()).getPlayer().isSneaking();
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                var other = (Player) clicked;
                var from = ((PlayerInteractEntityEvent) context.liveEvent()).getHand() == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
                var held = player.getInventory().getItem(from);
                if (held == null || held.getType().isAir() || held.getAmount() < 1 || server.artifact(held) || other.getInventory().firstEmpty() < 0) return null;
                String what = words(held.getType().name());
                return did(definition, "gave " + what + " to " + other.getName(), other.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                    if (!other.getInventory().addItem(held.asOne()).isEmpty()) return;
                    held.setAmount(held.getAmount() - 1);
                    player.getInventory().setItem(from, held.getAmount() > 0 ? held : null);
                    other.sendActionBar(chat(definition.name() + ": " + player.getName() + " gave you " + what));
                });
            }
        };
    }

    /** Telling one of the holder's animals to sit or stand tells all of them nearby. The game has done the clicked one's part already. */
    public static LiveAbilityEffect packOrder(DeedServer server) {
        return new OnCreature(server, "pack-order", 2, 40) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Sittable && clicked instanceof Tameable pet && pet.isTamed(); }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                if (!ownPet(clicked, player)) return null;
                boolean sit = ((Sittable) clicked).isSitting();
                double reach = 8 + 2 * output;
                var pack = clicked.getNearbyEntities(reach, 4, reach).stream().filter(near -> near instanceof Sittable other && other.isSitting() != sit && ownPet(near, player)).toList();
                if (pack.isEmpty()) return null;
                return did(definition, count(pack.size(), "more companion", "more companions") + (sit ? " sit down" : " stand up"), clicked.getUniqueId() + ":" + context.gameTick(),
                        AbilityOutcomeType.WORLD_INTERACTION, () -> pack.forEach(pet -> ((Sittable) pet).setSitting(sit)));
            }
        };
    }

    // ------------------------------------------------------------------ blocks

    private abstract static class OnBlock extends Deed {
        OnBlock(DeedServer server, String key, double output, long recovery, boolean quiet) { super(server, key, output, recovery, quiet); }
        static Block clicked(AbilityEventContext context) {
            return context.liveEvent() instanceof PlayerInteractEvent event && event.getAction() == Action.RIGHT_CLICK_BLOCK ? event.getClickedBlock() : null;
        }
        @Override public boolean applicable(AbilityEventContext context) { return clicked(context) != null && fits(clicked(context), ((PlayerInteractEvent) context.liveEvent()).getPlayer()); }
        abstract boolean fits(Block block, Player player);
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var block = clicked(context);
            return block == null || !block.getWorld().equals(player.getWorld()) || !fits(block, player) ? null : act(definition, context, player, block, output);
        }
        abstract Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output);
    }

    /** Clicking an unlit campfire or candle lights it, as flint and steel would. */
    public static LiveAbilityEffect kindle(DeedServer server) {
        return new OnBlock(server, "kindle", 1, 60, false) {
            @Override boolean fits(Block block, Player player) {
                String type = block.getType().name();
                return (type.endsWith("CAMPFIRE") || type.endsWith("CANDLE")) && block.getBlockData() instanceof Lightable flame && !flame.isLit()
                        && !(block.getBlockData() instanceof Waterlogged wet && wet.isWaterlogged());
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                if (!server.allowed(new BlockIgniteEvent(block, BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL, player))) return null;
                return did(definition, context, "lit the " + words(block.getType().name()), () -> {
                    if (block.getBlockData() instanceof Lightable flame) { flame.setLit(true); block.setBlockData(flame); }
                });
            }
        };
    }

    private static final Set<Material> TENDED = EnumSet.of(Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.NETHER_WART,
            Material.COCOA, Material.SWEET_BERRY_BUSH, Material.MELON_STEM, Material.PUMPKIN_STEM, Material.TORCHFLOWER_CROP);

    /** Sneaking and clicking a growing plant brings it one stage on, for a little of the holder's own food. */
    public static LiveAbilityEffect nurture(DeedServer server) {
        return new OnBlock(server, "nurture", 1, 40, false) {
            @Override boolean fits(Block block, Player player) {
                return player.isSneaking() && TENDED.contains(block.getType()) && block.getBlockData() instanceof Ageable plant && plant.getAge() < plant.getMaximumAge();
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                boolean fed = player.getGameMode() == GameMode.CREATIVE;
                if (!fed && player.getFoodLevel() < 2) return null;
                var grown = (Ageable) block.getBlockData().clone();
                grown.setAge(grown.getAge() + 1);
                var state = block.getState();
                state.setBlockData(grown);
                if (!server.allowed(new BlockGrowEvent(block, state))) return null;
                return did(definition, context, "the " + words(block.getType().name()) + " grows", () -> {
                    state.update(true);
                    if (!fed) player.setFoodLevel(player.getFoodLevel() - 1);
                });
            }
        };
    }

    private static BlockFace rightOf(BlockFace facing) {
        return switch (facing) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; };
    }

    /** Opening or closing one wing of a double door moves the other with it. The game has moved the clicked wing already. */
    public static LiveAbilityEffect twinDoors(DeedServer server) {
        return new OnBlock(server, "twin-doors", 1, 0, true) {
            @Override boolean fits(Block block, Player player) { return block.getBlockData() instanceof Door && block.getType() != Material.IRON_DOOR; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                var foot = ((Door) block.getBlockData()).getHalf() == org.bukkit.block.data.Bisected.Half.TOP ? block.getRelative(BlockFace.DOWN) : block;
                if (!(foot.getBlockData() instanceof Door wing)) return null;
                var side = wing.getHinge() == Door.Hinge.LEFT ? rightOf(wing.getFacing()) : rightOf(wing.getFacing()).getOppositeFace();
                var beside = foot.getRelative(side);
                if (beside.getType() == Material.IRON_DOOR || !(beside.getBlockData() instanceof Door other) || other.getFacing() != wing.getFacing()
                        || other.getHinge() == wing.getHinge() || other.isOpen() == wing.isOpen()) return null;
                boolean open = wing.isOpen();
                return did(definition, "both wings " + (open ? "open" : "close"), foot.getX() + "," + foot.getY() + "," + foot.getZ() + ":" + context.gameTick(),
                        AbilityOutcomeType.WORLD_INTERACTION, () -> { other.setOpen(open); beside.setBlockData(other); });
            }
        };
    }

    /** Ringing a bell tells every player around where it rang and who rang it. */
    public static LiveAbilityEffect townCrier(DeedServer server) {
        return new OnBlock(server, "town-crier", 3, 200, false) {
            @Override boolean fits(Block block, Player player) { return block.getType() == Material.BELL; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                double reach = 16 * output;
                var hearers = block.getWorld().getPlayers().stream().filter(other -> !other.equals(player) && other.isOnline()
                        && other.getLocation().distanceSquared(block.getLocation()) <= reach * reach).toList();
                if (hearers.isEmpty()) return null;
                return did(definition, count(hearers.size(), "player", "players") + " heard the bell", block.getX() + "," + block.getY() + "," + block.getZ() + ":" + context.gameTick(),
                        AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                            for (Player hearer : hearers) {
                                var at = hearer.getLocation();
                                String way = Thing.way(block.getX() + .5 - at.getX(), block.getY() - at.getY(), block.getZ() + .5 - at.getZ());
                                hearer.sendMessage(chat(String.format(Locale.ROOT, "%s: %s rings the bell%s", definition.name(), player.getName(), way.isEmpty() ? " beside you" : " " + way)));
                            }
                        });
            }
        };
    }

    /** Clicking a burning furnace hurries what is cooking in it. */
    public static LiveAbilityEffect stoke(DeedServer server) {
        return new OnBlock(server, "stoke", 3, 100, false) {
            @Override boolean fits(Block block, Player player) {
                return block.getType() == Material.FURNACE || block.getType() == Material.BLAST_FURNACE || block.getType() == Material.SMOKER;
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                if (!(block.getState() instanceof Furnace furnace) || furnace.getBurnTime() <= 0 || furnace.getCookTime() <= 0
                        || furnace.getCookTime() >= furnace.getCookTimeTotal() - 1) return null;
                short cooked = (short) Math.min(furnace.getCookTimeTotal() - 1, furnace.getCookTime() + (long) (20 * output));
                return did(definition, context, "stoked the fire", () -> {
                    // Read anew: the first look is a copy, and writing that back would undo what went in or out since.
                    if (block.getState() instanceof Furnace now && now.getCookTime() > 0) { now.setCookTime((short) Math.max(now.getCookTime(), cooked)); now.update(); }
                });
            }
        };
    }
}
