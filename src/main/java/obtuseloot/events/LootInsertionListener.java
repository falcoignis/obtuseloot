package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.artifacts.*;
import obtuseloot.ecology.WorldPosition;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

/** Identity only: it does not add, replace or duplicate any generated item. */
public final class LootInsertionListener implements Listener {
    private static final UUID UNCLAIMED = new UUID(0, 0);
    private final obtuseloot.ecology.LocalEcosystem ecosystem;
    private final java.util.function.Predicate<ItemStack> tracked;
    private final java.util.function.BiConsumer<ItemStack, Artifact> stamp;
    private final java.util.function.Consumer<ItemStack> promise;
    private final java.util.function.Predicate<ItemStack> promised;
    private final java.util.logging.Logger logger;
    public LootInsertionListener() {
        this(ObtuseLoot.get().getLocalEcosystem(), ObtuseLoot.get().getArtifactItemStorage()::isArtifactItem,
                ObtuseLoot.get().getArtifactItemStorage()::stampIdentity, ObtuseLoot.get().getArtifactItemStorage()::promise,
                ObtuseLoot.get().getArtifactItemStorage()::isPromised, ObtuseLoot.get().getLogger());
    }
    public LootInsertionListener(obtuseloot.ecology.LocalEcosystem ecosystem, java.util.function.Predicate<ItemStack> tracked,
                                 java.util.function.BiConsumer<ItemStack, Artifact> stamp, java.util.function.Consumer<ItemStack> promise,
                                 java.util.function.Predicate<ItemStack> promised, java.util.logging.Logger logger) {
        this.ecosystem = ecosystem; this.tracked = tracked; this.stamp = stamp; this.promise = promise; this.promised = promised; this.logger = logger;
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onLootGenerate(LootGenerateEvent event) {
        if (event.isCancelled()) return;
        UUID holder = event.getEntity() instanceof Player player ? player.getUniqueId() : UNCLAIMED;
        var position = WorldPosition.from(event.getLootContext().getLocation());
        for (ItemStack item : event.getLoot()) stampIfEligible(item, holder, position);
    }
    /** Trial vaults and trial spawners hand out their loot here; the loot of generated chests never passes through. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onLootDispensed(BlockDispenseLootEvent event) {
        if (event.isCancelled()) return;
        UUID holder = event.getPlayer() == null ? UNCLAIMED : event.getPlayer().getUniqueId();
        var position = WorldPosition.from(event.getBlock());
        java.util.List<ItemStack> loot = event.getDispensedLoot();
        for (ItemStack item : loot) stampIfEligible(item, holder, position);
        event.setDispensedLoot(loot);
    }
    /**
     * What a monster came with becomes an artifact as soon as a player takes it, so a farm whose drops burn or pile up stores
     * nothing. Animals and helpers only carry what somebody gave them, and are left out. So is what a monster picked up: it
     * always drops that unharmed, while its own gear is always worn out a little, and a slot tells which is which.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onMonsterDrops(EntityDeathEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Enemy) || !(event.getEntity() instanceof Mob monster)) return;
        var worn = monster.getEquipment();
        var own = new java.util.ArrayList<>(CARRIED);
        own.removeIf(slot -> worn.getDropChance(slot) > 1);
        for (ItemStack item : event.getDrops()) {
            if (!isEquipment(item) || tracked.test(item) || !(item.getItemMeta() instanceof Damageable state) || !state.hasDamage() && !state.isUnbreakable()) continue;
            var from = own.stream().filter(slot -> item.isSimilar(worn.getItem(slot))).findFirst();
            if (from.isEmpty()) continue;
            own.remove(from.get());
            promise.accept(item);
        }
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player player)) return;
        var item = event.getItem().getItemStack();
        if (!promised.test(item)) return;
        stampIfEligible(item, player.getUniqueId(), WorldPosition.from(player.getLocation()));
        event.getItem().setItemStack(item);
    }
    /** A hopper may have collected it. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClosed(InventoryCloseEvent event) {
        var inventory = event.getPlayer().getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            var item = inventory.getItem(slot);
            if (!promised.test(item)) continue;
            stampIfEligible(item, event.getPlayer().getUniqueId(), WorldPosition.from(event.getPlayer().getLocation()));
            inventory.setItem(slot, item);
        }
    }
    private static final java.util.List<EquipmentSlot> CARRIED = java.util.List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onEnchant(EnchantItemEvent event) {
        if (event.isCancelled()) return;
        stampIfEligible(event.getItem(), event.getEnchanter().getUniqueId(), WorldPosition.from(event.getEnchantBlock()));
    }
    private static String material(ItemStack item) { return item.getType().name().toLowerCase(Locale.ROOT); }
    private static boolean isEquipment(ItemStack item) { return item != null && item.getAmount() == 1 && EquipmentArchetype.isEquipment(material(item)); }
    private void stampIfEligible(ItemStack item, UUID holder, WorldPosition position) {
        if (!isEquipment(item) || tracked.test(item)) return;
        try {
            var artifact = ecosystem.createEquipment(holder, EquipmentArchetype.fromId(material(item)), position);
            stamp.accept(item, artifact);
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Artifact inheritance failed; generated item left unstamped", exception);
        }
    }
}
