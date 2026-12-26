package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What comes of breaking, eating and breeding. */
public final class Harvests {
    private Harvests() { }

    private static String at(Block block) { return block.getX() + "," + block.getY() + "," + block.getZ(); }

    /** What a broken block drops comes to the holder, who picks it up like anything else. */
    public static LiveAbilityEffect magnetHands(DeedServer server) {
        return new Deed(server, "magnet-hands", 1, 0, true) {
            @Override public boolean applicable(AbilityEventContext context) { return context.liveEvent() instanceof BlockDropItemEvent event && !event.getItems().isEmpty(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (BlockDropItemEvent) context.liveEvent();
                var items = List.copyOf(event.getItems());
                return did(definition, "drops come to you", at(event.getBlock()), AbilityOutcomeType.WORLD_INTERACTION, () -> server.later(() -> {
                    if (event.isCancelled() || !player.isOnline()) return;
                    for (Item item : items) if (item.isValid() && item.getWorld().equals(player.getWorld())) { item.teleport(player.getLocation()); item.setPickupDelay(0); }
                }));
            }
        };
    }

    private static final Map<Material, Material> SMELTED = Map.of(Material.RAW_IRON, Material.IRON_INGOT, Material.RAW_GOLD, Material.GOLD_INGOT,
            Material.RAW_COPPER, Material.COPPER_INGOT);

    /** Raw ore that a block drops is smelted as it falls. */
    public static LiveAbilityEffect smeltersTouch(DeedServer server) {
        return new Deed(server, "smelters-touch", 1, 0, true) {
            // It changes what the event drops and nothing in the world: if the drop is refused, no ingot ever lies there.
            // It has to do so before the plugins that gather drops for their players take them out of the event.
            @Override public boolean amends() { return true; }
            private List<Item> ore(AbilityEventContext context) {
                // Only what the ore itself gives: a broken chest drops what was in it through the same event.
                return context.liveEvent() instanceof BlockDropItemEvent event && event.getBlockState().getType().name().endsWith("_ORE") ? event.getItems().stream()
                        .filter(item -> SMELTED.containsKey(item.getItemStack().getType()) && !item.getItemStack().hasItemMeta()).toList() : List.of();
            }
            @Override public boolean applicable(AbilityEventContext context) { return !ore(context).isEmpty(); }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var ore = ore(context);
                return did(definition, "smelted the ore", at(((BlockDropItemEvent) context.liveEvent()).getBlock()), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> ore.forEach(item -> item.setItemStack(item.getItemStack().withType(SMELTED.get(item.getItemStack().getType())))));
            }
        };
    }

    private static final Set<Material> SOIL = Set.of(Material.DIRT, Material.GRASS_BLOCK, Material.PODZOL, Material.COARSE_DIRT, Material.ROOTED_DIRT,
            Material.MOSS_BLOCK, Material.MUD, Material.MYCELIUM);

    /** The sapling that belongs to a log, or null. */
    static Material sapling(Material log) {
        String name = log.name();
        if (!name.endsWith("_LOG") || name.startsWith("STRIPPED_")) return null;
        String tree = name.substring(0, name.length() - "_LOG".length());
        return Material.getMaterial(tree.equals("MANGROVE") ? "MANGROVE_PROPAGULE" : tree + "_SAPLING");
    }

    /** Where the player carries this, either hand included, or -1. The game's own search leaves out the other hand. */
    private static int holding(Player player, Material type) {
        var carried = player.getInventory().getContents();
        for (int slot = 0; slot < carried.length; slot++) if (carried[slot] != null && carried[slot].getType() == type && !carried[slot].hasItemMeta()) return slot;
        return -1;
    }

    /** Felling the foot of a tree plants one of the holder's saplings of that tree where it stood. */
    public static LiveAbilityEffect saplingPromise(DeedServer server) {
        return new Deed(server, "sapling-promise", 1, 20) {
            @Override public boolean applicable(AbilityEventContext context) {
                return context.liveEvent() instanceof BlockDropItemEvent event && sapling(event.getBlockState().getType()) != null
                        && SOIL.contains(event.getBlock().getRelative(BlockFace.DOWN).getType());
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var event = (BlockDropItemEvent) context.liveEvent();
                var block = event.getBlock();
                Material sapling = sapling(event.getBlockState().getType());
                int slot = holding(player, sapling);
                if (slot < 0 || !block.isEmpty() || player.getGameMode() != GameMode.SURVIVAL || GentleHarvestEffect.spawnProtected(player, block)) return null;
                // Whoever guards this ground is asked before anything stands there.
                if (!mayBuild(player, block)) return null;
                var held = player.getInventory().getItem(slot);
                var empty = block.getState();
                block.setType(sapling, false);
                // The planting itself, as a hand would do it: whoever keeps a record of the ground sees the sapling, and may still refuse it.
                var placement = new BlockPlaceEvent(block, empty, block.getRelative(BlockFace.DOWN), held.asOne(), player, true, EquipmentSlot.HAND);
                if (!server.allowed(placement) || !placement.canBuild() || block.getType() != sapling) {
                    if (block.getType() == sapling) empty.update(true, false);
                    return null;
                }
                return new Report(definition.name() + ": planted a " + words(sapling.name()), definition.id() + ":" + at(block), 1, AbilityOutcomeType.WORLD_INTERACTION,
                        () -> { held.setAmount(held.getAmount() - 1); player.getInventory().setItem(slot, held.getAmount() > 0 ? held : null); },
                        () -> { if (block.getType() == sapling) empty.update(true, false); });
            }
        };
    }

    /** Eating feeds the nearest hungry player beside the holder as well. */
    public static LiveAbilityEffect sharedMeal(DeedServer server) {
        return new Deed(server, "shared-meal", 2, 100) {
            @Override public boolean applicable(AbilityEventContext context) {
                // Eating, not drinking: the game reports a potion, milk or an ominous bottle alike.
                return context.liveEvent() instanceof PlayerItemConsumeEvent event && server.food(event.getItem());
            }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var hungry = player.getNearbyEntities(6, 3, 6).stream().filter(near -> near instanceof Player other && seen(player, other) && other.getFoodLevel() < 20
                                && (other.getGameMode() == GameMode.SURVIVAL || other.getGameMode() == GameMode.ADVENTURE)).map(Player.class::cast)
                        .min(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(player.getLocation()))).orElse(null);
                if (hungry == null) return null;
                var change = new FoodLevelChangeEvent(hungry, Math.min(20, hungry.getFoodLevel() + (int) Math.max(1, output)));
                if (!server.allowed(change) || change.getFoodLevel() <= hungry.getFoodLevel()) return null;
                return did(definition, "shared your meal with " + hungry.getName(), hungry.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                    hungry.setFoodLevel(change.getFoodLevel());
                    obtuseloot.integrations.StateLine.send(hungry, chat(definition.name() + ": " + player.getName() + " shared a meal with you"));
                });
            }
        };
    }

    /** A young animal that the holder bred grows up sooner. */
    public static LiveAbilityEffect nursery(DeedServer server) {
        return new Deed(server, "nursery", 3, 100) {
            @Override public boolean applicable(AbilityEventContext context) { return context.liveEvent() instanceof EntityBreedEvent event && event.getEntity() instanceof Ageable; }
            @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
                var breeding = (EntityBreedEvent) context.liveEvent();
                var young = (Ageable) breeding.getEntity();
                double left = Math.max(0, 1 - output / 10);
                return did(definition, context, "the young " + words(young.getType().name()) + " will grow up sooner",
                        () -> server.later(() -> { if (!breeding.isCancelled() && young.isValid() && !young.isAdult()) young.setAge((int) (young.getAge() * left)); }));
            }
        };
    }
}
