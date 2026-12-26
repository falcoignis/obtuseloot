package obtuseloot.ecology;

import obtuseloot.artifacts.*;
import obtuseloot.events.LootInsertionListener;
import obtuseloot.persistence.*;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.*;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class LootInheritanceIntegrationTest {
    @TempDir Path temp;
    private final UUID worldId = new UUID(0, 10);
    private final WorldPosition origin = new WorldPosition(worldId, 0, 0);
    private final Map<ItemStack, Artifact> stamped = new IdentityHashMap<>();
    private final Set<ItemStack> promised = Collections.newSetFromMap(new IdentityHashMap<>());
    private Integer overheadDepth;

    @Test void actualLootBirthUsesCapturedHabitatInsteadOfLargerSuccessInAnotherNearbyContext() throws Exception {
        overheadDepth = 0;
        var ecosystem = ecosystem(store());
        var low = ecosystem.createEquipment(new UUID(0, 90), EquipmentArchetype.IRON_AXE, origin, new Random(1));
        var high = ecosystem.createEquipment(new UUID(0, 90), EquipmentArchetype.IRON_AXE, origin, new Random(2));
        ecosystem.observe(LocalEcosystemHealthTest.observation(low, new WorldPosition(worldId, 0, 0, new HabitatContext(1)), .0784, 30, "low"));
        ecosystem.observe(LocalEcosystemHealthTest.observation(high, new WorldPosition(worldId, 160, 0, new HabitatContext(20)), 10, 90, "high"));
        var loot = stack(Material.IRON_AXE, 1);
        var event = event(List.of(loot));
        new LootInsertionListener(ecosystem, item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test")).onLootGenerate(event);
        assertEquals(low.getArtifactStorageKey(), stamped.get(loot).getParentStorageKey());
        assertSame(loot, event.getLoot().getFirst()); assertFalse(event.isCancelled());
    }

    @Test void actualLootEventKeepsItemsAndOnlyStampsDistinctUntrackedEquipment() throws Exception {
        var ecosystem = ecosystem(store());
        var first = stack(Material.IRON_AXE, 1);
        var second = stack(Material.DIAMOND_HELMET, 1);
        var existing = stack(Material.WOODEN_SWORD, 1);
        var food = stack(Material.WHEAT, 3);
        var stackedEquipment = stack(Material.IRON_AXE, 2);
        var items = List.of(first, second, existing, food, stackedEquipment);
        var listener = new LootInsertionListener(ecosystem, item -> item == existing, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var event = event(items);
        listener.onLootGenerate(event);
        assertEquals(items.size(), event.getLoot().size());
        for (int i = 0; i < items.size(); i++) assertSame(items.get(i), event.getLoot().get(i));
        assertEquals(2, stamped.size());
        assertTrue(stamped.containsKey(first)); assertTrue(stamped.containsKey(second));
        assertNotEquals(stamped.get(first).getArtifactStorageKey(), stamped.get(second).getArtifactStorageKey());
        assertEquals("iron_axe", stamped.get(first).getItemCategory());
        assertEquals("diamond_helmet", stamped.get(second).getItemCategory());
        assertEquals(3, food.getAmount()); assertEquals(2, stackedEquipment.getAmount());
        assertFalse(event.isCancelled());
    }

    @Test void lootGenerationPositionSelectsParentEvenWithoutAPlayerEntity() throws Exception {
        var ecosystem = ecosystem(store());
        var parent = ecosystem.createEquipment(new UUID(0, 90), EquipmentArchetype.IRON_AXE, origin, new Random(1));
        ecosystem.observe(LocalInheritancePoolTest.observation(parent, new WorldPosition(worldId, 320, 0), true, 1, 1, "success"));
        var listener = new LootInsertionListener(ecosystem, item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var loot = stack(Material.IRON_AXE, 1);
        listener.onLootGenerate(event(List.of(loot)));
        assertEquals(parent.getArtifactStorageKey(), stamped.get(loot).getParentStorageKey());
    }

    @Test void cancelledLootDoesNotCreateOrStampProfiles() throws Exception {
        var ecosystem = ecosystem(store());
        var listener = new LootInsertionListener(ecosystem, item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var event = event(List.of(stack(Material.IRON_AXE, 1)));
        event.setCancelled(true); listener.onLootGenerate(event);
        assertTrue(stamped.isEmpty());
    }

    @Test void failedProfileSaveLeavesOriginalLootAvailableAndUnstamped() {
        var refusingStore = new PlayerStateStore() {
            public void saveArtifact(UUID owner, Artifact artifact) { throw new AssertionError(); }
            public Artifact loadArtifact(UUID owner) { throw new AssertionError(); }
            public void saveReputation(UUID owner, ArtifactReputation reputation) { throw new AssertionError(); }
            public ArtifactReputation loadReputation(UUID owner) { throw new AssertionError(); }
            public String loadEcologyState() { return null; }
            public Artifact loadArtifactProfile(String key) { return null; }
            public void saveArtifactProfile(Artifact artifact) { throw new IllegalStateException("test disk failure"); }
        };
        var listener = new LootInsertionListener(ecosystem(refusingStore), item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var loot = stack(Material.IRON_AXE, 1);
        var event = event(List.of(loot));
        listener.onLootGenerate(event);
        assertTrue(stamped.isEmpty()); assertSame(loot, event.getLoot().getFirst());
        assertEquals(Material.IRON_AXE, loot.getType()); assertFalse(event.isCancelled());
    }

    /** The 0.9.50 notes promised artifacts from trial vaults; vault loot has its own event, which nothing listened to. */
    @Test void trialVaultRewardsBecomeArtifactsOfThePlayerWhoOpenedTheVault() throws Exception {
        var ecosystem = ecosystem(store());
        var listener = new LootInsertionListener(ecosystem, item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var player = new UUID(0, 77);
        var weapon = stack(Material.CROSSBOW, 1);
        var gem = stack(Material.EMERALD, 4);
        var event = dispensed(player, List.of(weapon, gem));
        listener.onLootDispensed(event);
        assertEquals(1, stamped.size()); assertTrue(stamped.containsKey(weapon));
        assertEquals("crossbow", stamped.get(weapon).getItemCategory());
        assertEquals(player, stamped.get(weapon).getOwnerId());
        assertEquals(2, event.getDispensedLoot().size());
        assertSame(weapon, event.getDispensedLoot().getFirst()); assertSame(gem, event.getDispensedLoot().getLast());

        stamped.clear();
        listener.onLootDispensed(dispensed(null, List.of(stack(Material.IRON_AXE, 1))));
        assertEquals(1, stamped.size(), "a trial spawner has no single player");
        stamped.clear();
        var cancelled = dispensed(player, List.of(stack(Material.IRON_AXE, 1)));
        cancelled.setCancelled(true); listener.onLootDispensed(cancelled);
        assertTrue(stamped.isEmpty());
    }

    /** The owner, 2026-12-23: equipment from mobs too, but not from villagers or fishing. */
    @Test void onlyWhatAMonsterCameWithIsPromisedToWhoeverTakesIt() throws Exception {
        var listener = new LootInsertionListener(ecosystem(store()), item -> item == artifact, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var sword = worn(Material.IRON_SWORD); var sameButNew = stack(Material.IRON_SWORD, 1); var pickedUp = worn(Material.DIAMOND_HELMET); var foreign = worn(Material.IRON_AXE);
        var carried = Map.of(org.bukkit.inventory.EquipmentSlot.HAND, sword, org.bukkit.inventory.EquipmentSlot.HEAD, pickedUp);
        var drops = new ArrayList<>(List.of(sameButNew, sword, worn(Material.IRON_SWORD), pickedUp, foreign, stack(Material.ROTTEN_FLESH, 2)));
        listener.onMonsterDrops(death(org.bukkit.entity.Zombie.class, carried, drops));
        assertEquals(1, promised.size(), "one sword, not a second one, not what it picked up, not what it never carried");
        assertTrue(promised.contains(sword)); assertEquals(6, drops.size());
        assertTrue(stamped.isEmpty(), "nothing is stored before somebody takes it");

        promised.clear();
        for (var other : List.of(org.bukkit.entity.Allay.class, org.bukkit.entity.Player.class, org.bukkit.entity.ArmorStand.class))
            listener.onMonsterDrops(death(other, carried, List.of(sword)));
        listener.onMonsterDrops(death(org.bukkit.entity.Zombie.class, Map.of(org.bukkit.inventory.EquipmentSlot.HAND, artifact), List.of(artifact)));
        var cancelled = death(org.bukkit.entity.Zombie.class, carried, List.of(sword));
        cancelled.setCancelled(true); listener.onMonsterDrops(cancelled);
        assertTrue(promised.isEmpty());
    }
    private final ItemStack artifact = worn(Material.IRON_SWORD);

    @Test void aPromisedItemBecomesAnArtifactWhenAPlayerPicksItUpOrTakesItFromAChest() throws Exception {
        var listener = new LootInsertionListener(ecosystem(store()), item -> false, stamped::put, promised::add, promised::contains, Logger.getLogger("loot-test"));
        var finder = new UUID(0, 77);
        var bow = worn(Material.BOW); var plain = worn(Material.BOW); var axe = worn(Material.GOLDEN_AXE);
        promised.add(bow); promised.add(axe);
        for (var item : List.of(bow, plain)) listener.onPickup(new org.bukkit.event.entity.EntityPickupItemEvent(player(finder, List.of()), ground(item), 0));
        listener.onPickup(new org.bukkit.event.entity.EntityPickupItemEvent(fake(org.bukkit.entity.Zombie.class, Map.of()), ground(axe), 0));
        assertEquals(1, stamped.size()); assertEquals(finder, stamped.get(bow).getOwnerId()); assertEquals("bow", stamped.get(bow).getItemCategory());

        stamped.clear();
        promised.remove(bow);
        listener.onInventoryClosed(new org.bukkit.event.inventory.InventoryCloseEvent(fake(org.bukkit.inventory.InventoryView.class, Map.of("getPlayer", player(finder, Arrays.asList(plain, null, axe))))));
        assertEquals(1, stamped.size()); assertEquals(finder, stamped.get(axe).getOwnerId());
    }

    private org.bukkit.entity.Item ground(ItemStack item) { return fake(org.bukkit.entity.Item.class, Map.of("getItemStack", item, "setItemStack", item)); }
    private org.bukkit.entity.Player player(UUID id, List<ItemStack> items) {
        var inventory = (org.bukkit.inventory.PlayerInventory) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{org.bukkit.inventory.PlayerInventory.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getSize" -> items.size();
            case "getItem" -> items.get((int) args[0]);
            case "setItem" -> { assertSame(items.get((int) args[0]), args[1]); yield null; }
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        });
        return fake(org.bukkit.entity.Player.class, Map.of("getUniqueId", id, "getLocation", new Location(api(World.class), 0, 64, 0), "getInventory", inventory));
    }
    private <T> T fake(Class<T> type, Map<String, Object> answers) {
        return type.cast(Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (!answers.containsKey(method.getName())) throw new AssertionError("Unexpected API call " + method.getName());
            return method.getReturnType() == void.class ? null : answers.get(method.getName());
        }));
    }
    /** A monster's own gear is never as new. */
    private ItemStack worn(Material material) {
        var meta = fake(org.bukkit.inventory.meta.Damageable.class, Map.of("hasDamage", true));
        return new ItemStack() {
            @Override public Material getType() { return material; }
            @Override public int getAmount() { return 1; }
            @Override public boolean hasItemMeta() { return true; }
            @Override public org.bukkit.inventory.meta.ItemMeta getItemMeta() { return meta; }
            @Override public boolean isSimilar(ItemStack other) { return other.getType() == material && other.hasItemMeta(); }
            @Override public String toString() { return "worn " + material; }
        };
    }

    private org.bukkit.event.entity.EntityDeathEvent death(Class<? extends org.bukkit.entity.LivingEntity> type,
                                                           Map<org.bukkit.inventory.EquipmentSlot, ItemStack> carried, List<ItemStack> drops) {
        var worn = Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{org.bukkit.inventory.EntityEquipment.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getItem" -> carried.getOrDefault((org.bukkit.inventory.EquipmentSlot) args[0], stack(Material.AIR, 1));
            case "getDropChance" -> args[0] == org.bukkit.inventory.EquipmentSlot.HEAD ? 2f : 0.085f;
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        });
        return new org.bukkit.event.entity.EntityDeathEvent(fake(type, Map.of("getEquipment", worn)), api(org.bukkit.damage.DamageSource.class), drops);
    }

    private org.bukkit.event.block.BlockDispenseLootEvent dispensed(UUID player, List<ItemStack> items) {
        World world = api(World.class);
        var block = (org.bukkit.block.Block) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> world;
                    case "getLocation" -> new Location(world, 0, 64, 0);
                    case "getX", "getZ" -> 0;
                    case "getY" -> 64;
                    default -> throw new AssertionError("Unexpected API call " + method.getName());
                });
        var opener = player == null ? null : (org.bukkit.entity.Player) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.entity.Player.class}, (proxy, method, args) -> {
                    assertEquals("getUniqueId", method.getName()); return player; });
        return new org.bukkit.event.block.BlockDispenseLootEvent(opener, block, items, api(LootTable.class));
    }

    private ItemStack stack(Material material, int initialAmount) {
        return new ItemStack() {
            private int amount = initialAmount;
            @Override public Material getType() { return material; }
            @Override public int getAmount() { return amount; }
            @Override public void setAmount(int value) { amount = value; }
            @Override public boolean hasItemMeta() { return false; }
            @Override public org.bukkit.inventory.meta.ItemMeta getItemMeta() { return fake(org.bukkit.inventory.meta.Damageable.class, Map.of("hasDamage", false, "isUnbreakable", false)); }
            @Override public boolean isSimilar(ItemStack other) { return other.getType() == material && !other.hasItemMeta(); }
            @Override public ItemStack clone() { return stack(material, amount); }
        };
    }

    private LocalEcosystem ecosystem(PlayerStateStore store) { return new LocalEcosystem(store, new ArtifactManager(store)); }
    private PlayerStateStore store() throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("loot.db"), null, null);
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        return new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
    }
    private LootGenerateEvent event(List<ItemStack> items) {
        World world = api(World.class);
        var location = new Location(world, 0, 64, 0);
        return new LootGenerateEvent(world, null, null, api(LootTable.class), new LootContext.Builder(location).build(), items, false);
    }
    /** A Location holds its world weakly, so a world that nothing else holds can be gone before the listener asks for it. */
    private final List<Object> held = new ArrayList<>();
    private <T> T api(Class<T> type) {
        T made = make(type);
        held.add(made);
        return made;
    }
    private <T> T make(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "isChunkLoaded" -> overheadDepth != null;
            case "getMinHeight" -> -64;
            case "getMaxHeight" -> 320;
            case "getHighestBlockYAt" -> 319;
            case "getBlockAt" -> {
                int y = (Integer) args[1];
                yield Proxy.newProxyInstance(org.bukkit.block.Block.class.getClassLoader(), new Class<?>[]{org.bukkit.block.Block.class},
                        (block, query, ignored) -> { assertEquals("isPassable", query.getName()); return y > 63 && y < 65 + overheadDepth; });
            }
            case "getUID" -> worldId;
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> type.getSimpleName() + " fixture";
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        }));
    }
}
