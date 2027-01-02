package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.*;
import obtuseloot.artifacts.*;
import obtuseloot.awakening.AwakeningEngine;
import obtuseloot.combat.*;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.convergence.ConvergenceEngine;
import obtuseloot.drift.DriftEngine;
import obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine;
import obtuseloot.equipment.EquipmentAbilityService;
import obtuseloot.evolution.*;
import obtuseloot.lineage.*;
import obtuseloot.lore.LoreEngine;
import obtuseloot.memory.ArtifactMemoryEngine;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.*;
import org.bukkit.*;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.*;

import java.io.File;
import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * One player whose hits, wounds and kills reach the plugin's own combat listeners, in the order a server calls them.
 * Uses the shipped config.yml without random drift. Nothing here records progress on the plugin's behalf, so what an
 * artifact becomes in these tests is what it can become in play.
 */
final class LivePlay implements AutoCloseable {
    final UUID owner = new UUID(0, 77);
    final Player player;
    final List<String> messages = new ArrayList<>();
    double health = 20;
    /** Milliseconds; it moves only when a test lets time pass. */
    long time = 1_000_000;
    private final Map<EquipmentSlot, ItemStack> gear = new EnumMap<>(EquipmentSlot.class);
    private final Store store = new Store();
    /** Another plugin's listeners may be added. */
    final List<Listener> listeners;
    private final ReputationFeedListener feed = new ReputationFeedListener();
    private final ObtuseLoot plugin;
    private final World world = api(World.class, (name, args) -> name.equals("getUID") ? new UUID(0, 5) : unexpected(name));
    private final RuntimeSettings.Snapshot previousSettings = RuntimeSettings.get();
    private final Object previousPlugin, previousServer;
    private final List<Object> previousAbilities;

    LivePlay() throws Exception {
        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        config.set("drift.base-chance", 0); config.set("drift.chaos-multiplier", 0);
        RuntimeSettings.load(config);
        var inventory = api(PlayerInventory.class, (name, args) -> switch (name) {
            case "getItem" -> gear.get(args[0]); case "setItem" -> { gear.put((EquipmentSlot) args[0], (ItemStack) args[1]); yield null; }
            case "getItemInMainHand" -> gear.get(EquipmentSlot.HAND); default -> unexpected(name); });
        player = api(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> owner; case "getName" -> "Tester"; case "getInventory" -> inventory; case "getWorld" -> world;
            case "getKiller" -> null;
            case "getHealth" -> health; case "isOnline", "hasPermission" -> true; case "isDead" -> false;
            case "getLocation" -> new Location(world, 1, 64, 1);
            case "sendMessage" -> { messages.add(String.valueOf(args[0])); yield null; }
            default -> unexpected(name);
        });
        var server = api(Server.class, (name, args) -> switch (name) {
            case "getPlayer" -> owner.equals(args[0]) ? player : null; case "getOnlinePlayers" -> List.of(player);
            case "isPrimaryThread" -> true; case "getLogger" -> Logger.getLogger("ObtuseLoot"); default -> unexpected(name); });
        previousServer = field(Bukkit.class, "server").get(null);
        previousAbilities = List.copyOf(recentAbilities());
        previousPlugin = field(ObtuseLoot.class, "instance").get(null);
        field(Bukkit.class, "server").set(null, server);

        plugin = (ObtuseLoot) unsafe().allocateInstance(ObtuseLoot.class);
        field(ObtuseLoot.class, "instance").set(null, plugin);
        var base = org.bukkit.plugin.java.JavaPlugin.class;
        field(base, "logger").set(plugin, Logger.getLogger("ObtuseLoot"));
        var artifacts = new ArtifactManager(store); var reputations = new ReputationManager(store);
        var contexts = new CombatContextManager(() -> time); var usage = new ArtifactUsageTracker(); var memory = new ArtifactMemoryEngine();
        var lineages = new LineageRegistry(); var influence = new LineageInfluenceResolver();
        // Without Fleetfoot: attributes need a server's registry.
        var registry = new AbilityRegistry(new AbilityRegistry().implementedOnly().registrations().stream()
                .filter(ability -> ability.passiveEffect() == null).toList());
        var ecosystem = new ArtifactEcosystemSelfBalancingEngine();
        var genomes = new GenomeEvolutionEngine(registry, memory, lineages, influence, null, ScoringMode.PROJECTION_WITH_CACHE);
        var abilities = new ItemAbilityManager(new SeededAbilityResolver(registry, memory, ecosystem, lineages, influence, null), registry, usage);
        set("artifactManager", artifacts); set("reputationManager", reputations); set("combatContextManager", contexts);
        set("artifactUsageTracker", usage); set("artifactMemoryEngine", memory); set("lineageRegistry", lineages);
        set("lineageInfluenceResolver", influence); set("itemAbilityManager", abilities); set("loreEngine", new LoreEngine());
        set("evolutionEngine", new EvolutionEngine(new ArchetypeResolver(), new HybridEvolutionResolver(), genomes));
        set("driftEngine", new DriftEngine(genomes)); set("awakeningEngine", new AwakeningEngine(genomes));
        set("convergenceEngine", new ConvergenceEngine(genomes));
        field(base, "pluginMeta").set(plugin, new org.bukkit.plugin.PluginDescriptionFile("ObtuseLoot", "test", "obtuseloot.ObtuseLoot"));
        field(base, "server").set(plugin, server);
        set("artifactItemStorage", new ArtifactItemStorage(plugin));
        set("equipmentAbilities", new EquipmentAbilityService(artifacts, abilities, reputations, contexts, usage, plugin.getArtifactItemStorage()::readStorageKey,
                item -> { }, plugin.getArtifactItemStorage()::refreshCarried, Logger.getLogger("ObtuseLoot"), () -> List.of(player)));
        listeners = new ArrayList<>(List.of(feed, new EquipmentAbilityListener.Deaths(), new CombatCore(), new EventCore()));
    }

    /** Puts a new artifact of this kind in the main hand. */
    Artifact hold(String type, long seed) {
        var item = new Artifact(owner, type);
        item.setArtifactSeed(seed); item.setArtifactStorageKey("artifact:" + new UUID(1, seed));
        item.setLatentLineage("lineage-" + seed); item.setNaming(obtuseloot.names.ArtifactNameResolver.initialize(item));
        plugin.getArtifactManager().registerItem(item);
        holdAgain(item);
        return item;
    }
    /** The server notices a new item in the hand within five ticks. */
    void holdAgain(Artifact item) { gear.put(EquipmentSlot.HAND, stack(item)); plugin.getEquipmentAbilities().reconcile(player); }
    private Stack stack(Artifact item) {
        var stack = new Stack();
        plugin.getArtifactItemStorage().stampIdentity(stack, item);
        return stack;
    }
    void emptyHand() { gear.remove(EquipmentSlot.HAND); plugin.getEquipmentAbilities().reconcile(player); }
    /** What the player reads on the held item. */
    String text() { var stack = (Stack) gear.get(EquipmentSlot.HAND); return stack.name + "\n" + String.join("\n", stack.lore); }
    /** The held item's current identity: an awakening replaces it. */
    Artifact held() { return plugin.getEquipmentAbilities().mainHand(player); }
    Map<EquipmentSlot, obtuseloot.equipment.EquippedArtifact> equipped() { return plugin.getEquipmentAbilities().equipped(owner); }
    ArtifactUsageTracker usage() { return plugin.getArtifactUsageTracker(); }

    LivingEntity mob(EntityType type) { return entity(LivingEntity.class, type); }
    <T extends Entity> T entity(Class<T> kind, EntityType type) {
        var id = UUID.randomUUID();
        return api(kind, (name, args) -> switch (name) {
            case "getUniqueId" -> id; case "getType" -> type; case "getKiller" -> player; default -> unexpected(name); });
    }
    /** An arrow or trident of this weapon that the player has already sent off. */
    AbstractArrow shotFrom(Artifact weapon) {
        return api(AbstractArrow.class, (name, args) -> switch (name) {
            case "getShooter" -> player; case "getWeapon" -> stack(weapon);
            default -> unexpected(name); });
    }
    void hit(LivingEntity target, double damage) { hit(player, target, damage); }
    void hit(Entity damager, LivingEntity target, double damage) { call(damage(damager, target, damage)); }
    EntityDamageByEntityEvent damage(Entity damager, Entity target, double damage) {
        return new EntityDamageByEntityEvent(damager, target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, source(damager), damage);
    }
    void kill(LivingEntity target) { kill(player, target); }
    void kill(Entity direct, LivingEntity target) { call(new EntityDeathEvent(target, source(direct), new ArrayList<>())); }
    void die() { feed.recordHeldDeath(player); health = 20; }
    /** The server's own event of a death, which another plugin may still call off. */
    void dying() { call(new org.bukkit.event.entity.PlayerDeathEvent(player, source(null), new ArrayList<>(), 0, "")); }
    /** As the shipped config.yml has it. */
    void withDrift() { RuntimeSettings.load(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"))); }
    /** Walks this far in a straight line. */
    void walk(double blocks) {
        call(new org.bukkit.event.player.PlayerMoveEvent(player, new Location(world, 0, 64, 0), new Location(world, blocks, 64, 0)));
    }
    void wound(double damage) {
        call(new EntityDamageEvent(player, EntityDamageEvent.DamageCause.ENTITY_ATTACK, source(null), damage));
        health -= damage;
    }
    void call(Event event) {
        record Handler(Listener listener, Method method, EventHandler rule) { }
        var handlers = new ArrayList<Handler>();
        for (var listener : listeners) for (var method : listener.getClass().getDeclaredMethods()) {
            var rule = method.getAnnotation(EventHandler.class);
            // Like the server: only handlers registered for the class that declares the event's handler list.
            if (rule != null && method.getParameterTypes()[0].isInstance(event)) handlers.add(new Handler(listener, method, rule));
        }
        handlers.sort(Comparator.comparing(handler -> handler.rule().priority()));
        for (var handler : handlers) {
            if (handler.rule().ignoreCancelled() && event instanceof Cancellable cancellable && cancellable.isCancelled()) continue;
            try { handler.method().invoke(handler.listener(), event); }
            catch (InvocationTargetException failed) { throw new AssertionError(handler.method().toString(), failed.getCause()); }
            catch (IllegalAccessException denied) { throw new AssertionError(denied); }
        }
    }
    private DamageSource source(Entity direct) {
        return api(DamageSource.class, (name, args) -> name.equals("getDirectEntity") ? direct : unexpected(name));
    }

    @Override public void close() throws Exception {
        field(ObtuseLoot.class, "instance").set(null, previousPlugin);
        field(Bukkit.class, "server").set(null, previousServer);
        field(RuntimeSettings.class, "current").set(null, previousSettings);
        recentAbilities().clear(); recentAbilities().addAll(previousAbilities);
    }
    private void set(String name, Object value) throws Exception { field(ObtuseLoot.class, name).set(plugin, value); }
    /** The process-wide list of recently generated abilities, which new items try to differ from. */
    @SuppressWarnings("unchecked") private static java.util.Deque<Object> recentAbilities() throws Exception {
        var type = obtuseloot.abilities.AbilityDiversityIndex.class;
        return (java.util.Deque<Object>) field(type, "recent").get(obtuseloot.abilities.AbilityDiversityIndex.instance());
    }
    private static Field field(Class<?> type, String name) throws Exception {
        var field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }
    private static sun.misc.Unsafe unsafe() throws Exception { return (sun.misc.Unsafe) field(sun.misc.Unsafe.class, "theUnsafe").get(null); }
    /** An item stack without a server: it keeps the name, lore and tags the plugin gives it. */
    private static final class Stack extends ItemStack {
        String name;
        List<String> lore = List.of();
        org.bukkit.inventory.ItemRarity rarity;
        private final Map<NamespacedKey, Object> tags = new HashMap<>();
        private final org.bukkit.persistence.PersistentDataContainer data = api(org.bukkit.persistence.PersistentDataContainer.class,
                (method, args) -> switch (method) {
                    case "get" -> tags.get(args[0]); case "has" -> tags.containsKey(args[0]);
                    case "set" -> { tags.put((NamespacedKey) args[0], args[2]); yield null; }
                    case "remove" -> { tags.remove(args[0]); yield null; } default -> unexpected(method); });
        private final org.bukkit.inventory.meta.ItemMeta meta = api(org.bukkit.inventory.meta.ItemMeta.class, (method, args) -> switch (method) {
            case "getPersistentDataContainer" -> data;
            case "hasDisplayName" -> name != null; case "getDisplayName" -> name; case "setDisplayName" -> { name = (String) args[0]; yield null; }
            case "hasLore" -> !lore.isEmpty(); case "getLore" -> lore; case "setLore" -> { lore = castLore(args[0]); yield null; }
            case "hasRarity" -> rarity != null; case "getRarity" -> rarity; case "setRarity" -> { rarity = (org.bukkit.inventory.ItemRarity) args[0]; yield null; }
            default -> unexpected(method);
        });
        @SuppressWarnings("unchecked") private static List<String> castLore(Object value) { return (List<String>) value; }
        @Override public Material getType() { return Material.DIAMOND_SWORD; }
        @Override public boolean hasItemMeta() { return true; }
        @Override public org.bukkit.inventory.meta.ItemMeta getItemMeta() { return meta; }
        @Override public boolean setItemMeta(org.bukkit.inventory.meta.ItemMeta changed) { return true; }
        // The plugin reads an item's identity from the stack's own view of its data, without a copy of the meta.
        @Override public boolean isEmpty() { return false; }
        @Override public io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer() { return data; }
    }
    private static final class Store implements PlayerStateStore {
        final Map<String, Artifact> items = new HashMap<>();
        public Artifact loadArtifact(UUID id) { throw new AssertionError("player-level artifact"); }
        public void saveArtifact(UUID id, Artifact artifact) { throw new AssertionError("player-level artifact"); }
        public ArtifactReputation loadReputation(UUID id) { throw new AssertionError("player-level reputation"); }
        public void saveReputation(UUID id, ArtifactReputation reputation) { throw new AssertionError("player-level reputation"); }
        public Artifact loadArtifactProfile(String key) { return items.get(key); }
        public void saveArtifactProfile(Artifact artifact) { items.put(artifact.getArtifactStorageKey(), artifact); }
    }
    private interface Call { Object call(String name, Object[] args); }
    private static <T> T api(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "toString" -> type.getSimpleName(); case "hashCode" -> System.identityHashCode(proxy); case "equals" -> proxy == args[0];
            default -> call.call(method.getName(), args);
        }));
    }
    private static Object unexpected(String name) { throw new AssertionError("Unexpected API call " + name); }
}
