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
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

/** Identity only: it does not add, replace or duplicate any generated item. */
public final class LootInsertionListener implements Listener {
    private static final UUID UNCLAIMED = new UUID(0, 0);
    private final obtuseloot.ecology.LocalEcosystem ecosystem;
    private final java.util.function.Predicate<ItemStack> tracked;
    private final java.util.function.BiConsumer<ItemStack, Artifact> stamp;
    private final java.util.logging.Logger logger;
    public LootInsertionListener() {
        this(ObtuseLoot.get().getLocalEcosystem(), ObtuseLoot.get().getArtifactItemStorage()::isArtifactItem,
                ObtuseLoot.get().getArtifactItemStorage()::stampIdentity, ObtuseLoot.get().getLogger());
    }
    public LootInsertionListener(obtuseloot.ecology.LocalEcosystem ecosystem, java.util.function.Predicate<ItemStack> tracked,
                                 java.util.function.BiConsumer<ItemStack, Artifact> stamp, java.util.logging.Logger logger) {
        this.ecosystem = ecosystem; this.tracked = tracked; this.stamp = stamp; this.logger = logger;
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
     * What a monster came with. Animals and helpers only carry what somebody gave them, and are left out. So is what a monster
     * picked up: it always drops that unharmed, and its slots, which are emptied after this event, tell the two apart.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onMonsterDrops(EntityDeathEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Enemy) || !(event.getEntity() instanceof Mob monster)) return;
        Player killer = monster.getKiller();
        UUID holder = killer == null ? UNCLAIMED : killer.getUniqueId();
        for (ItemStack item : event.getDrops())
            if (item != null && cameWith(monster.getEquipment(), item)) stampIfEligible(item, holder, WorldPosition.from(monster.getLocation()));
    }
    private static boolean cameWith(EntityEquipment worn, ItemStack drop) {
        for (EquipmentSlot slot : CARRIED)
            if (worn.getDropChance(slot) <= 1 && drop.isSimilar(worn.getItem(slot))) return true;
        return false;
    }
    private static final java.util.List<EquipmentSlot> CARRIED = java.util.List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onEnchant(EnchantItemEvent event) {
        if (event.isCancelled()) return;
        stampIfEligible(event.getItem(), event.getEnchanter().getUniqueId(), WorldPosition.from(event.getEnchantBlock()));
    }
    private void stampIfEligible(ItemStack item, UUID holder, WorldPosition position) {
        if (item == null || item.getAmount() != 1 || tracked.test(item)) return;
        String material = item.getType().name().toLowerCase(Locale.ROOT);
        if (!EquipmentArchetype.isEquipment(material)) return;
        try {
            var artifact = ecosystem.createEquipment(holder, EquipmentArchetype.fromId(material), position);
            stamp.accept(item, artifact);
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Artifact inheritance failed; generated item left unstamped", exception);
        }
    }
}
