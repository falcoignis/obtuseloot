package obtuseloot.commands;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityProfile;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.ItemAbilityManager;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactItemStorage;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.awakening.AwakeningEngine;
import obtuseloot.combat.CombatContextManager;
import obtuseloot.convergence.ConvergenceEngine;
import obtuseloot.drift.DriftEngine;
import obtuseloot.equipment.EquipmentAbilityService;
import obtuseloot.evolution.ArchetypeResolver;
import obtuseloot.evolution.ArtifactUsageTracker;
import obtuseloot.evolution.EvolutionEngine;
import obtuseloot.evolution.HybridEvolutionResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.lore.LoreEngine;
import obtuseloot.memory.ArtifactMemoryEngine;
import obtuseloot.persistence.PersistenceManager;
import obtuseloot.persistence.PersistenceProvider;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.reputation.ReputationManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the commands that act on a held artifact against the real managers, with a stand-in server. */
class HeldArtifactCommandTest {
    private static final UUID STEVE = new UUID(0, 1);
    private static final UUID FORMER_OWNER = new UUID(0, 2);

    private final List<String> messages = new ArrayList<>();
    private final Store store = new Store();
    private final ArtifactManager artifacts = new ArtifactManager(store);
    private final ReputationManager reputations = new ReputationManager(store);
    private final CommandSender console = api(ConsoleCommandSender.class, this::hear);
    private final Player steve = player(STEVE, "Steve");
    private ItemStack held;
    private Object previousServer;
    private Object previousPlugin;
    private ObtuseLoot plugin;

    @BeforeEach
    void startServer() throws Exception {
        plugin = (ObtuseLoot) sun.reflect.ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(ObtuseLoot.class, Object.class.getDeclaredConstructor()).newInstance();
        set(JavaPlugin.class, plugin, "pluginMeta", new PluginDescriptionFile("ObtuseLoot", "test", "obtuseloot.ObtuseLoot"));
        set(JavaPlugin.class, plugin, "logger", Logger.getAnonymousLogger());
        previousPlugin = set(ObtuseLoot.class, null, "instance", plugin);
        previousServer = set(Bukkit.class, null, "server", api(Server.class, (name, args) -> switch (name) {
            case "getPlayerExact" -> "Steve".equals(args[0]) ? steve : null;
            case "getPlayer" -> steve;
            default -> unexpected(name);
        }));

        var usage = new ArtifactUsageTracker();
        var combat = new CombatContextManager();
        var abilities = new ItemAbilityManager((artifact, reputation) -> new AbilityProfile("profile-of-" + artifact.getOwnerId(), List.of()),
                new AbilityRegistry(List.of()), usage); // the built-in passive effects need a running server
        var storage = new ArtifactItemStorage(plugin);
        var persistence = new PersistenceManager(plugin, null);
        set(PersistenceManager.class, persistence, "provider", api(PersistenceProvider.class, (name, args) -> switch (name) {
            case "backendName" -> "mysql";
            case "statusMessage" -> "connected at startup";
            default -> unexpected(name);
        }));
        inject("artifactUsageTracker", usage);
        inject("combatContextManager", combat);
        inject("itemAbilityManager", abilities);
        inject("artifactItemStorage", storage);
        inject("persistenceManager", persistence);
        inject("playerStateStore", store);
        inject("artifactManager", artifacts);
        inject("reputationManager", reputations);
        inject("evolutionEngine", new EvolutionEngine(new ArchetypeResolver(), new HybridEvolutionResolver()));
        inject("driftEngine", new DriftEngine());
        inject("awakeningEngine", new AwakeningEngine());
        inject("convergenceEngine", new ConvergenceEngine());
        inject("loreEngine", new LoreEngine());
        inject("artifactMemoryEngine", new ArtifactMemoryEngine());
        inject("lineageRegistry", new LineageRegistry());
        inject("equipmentAbilities", new EquipmentAbilityService(artifacts, abilities, reputations, combat, usage,
                storage::readStorageKey, artifact -> { }, (player, artifact) -> { }, plugin.getLogger(), () -> List.of(steve)));
    }

    @AfterEach
    void stopServer() throws Exception {
        set(ObtuseLoot.class, null, "instance", previousPlugin);
        set(Bukkit.class, null, "server", previousServer);
    }

    @Test
    void debugCommandsNeverInventAnArtifactForAPlayerWhoHoldsNone() {
        for (String command : List.of("inspect", "rep reset", "rep set kills 5", "rep add kills 5", "evolve", "drift", "awaken", "fuse",
                "lore", "reset", "save", "instability clear", "archetype set ravager", "path set tempered",
                "seed show", "seed reroll", "seed set 5", "seed import 5", "seed export",
                "ability", "ability show", "ability refresh", "ability explain", "ability tree", "memory", "lineage", "subscriptions",
                "simulate hit 5", "simulate move 5", "simulate lowhp", "simulate kill", "simulate multikill 2", "simulate bosses 2",
                "simulate chaos", "simulate cycle", "simulate path precision", "simulate path awaken", "simulate path drift")) {
            assertEquals(List.of("§cSteve isn't holding an artifact."), debug(command + " Steve"), command);
        }
        assertEquals(List.of("§cSteve isn't holding an artifact.", "§7mainHand=§fnone"), debug("artifact storage Steve"));
        assertEquals(List.of("§cCould not resolve artifact from main-hand item."), debug("artifact resolve Steve"));
        debug("artifact cache Steve");

        assertTrue(artifacts.getLoadedArtifacts().isEmpty());
        assertTrue(reputations.getLoadedReputations().isEmpty());
        assertEquals(0, artifacts.cacheStats().entries());
        assertTrue(store.items.isEmpty());
    }

    @Test
    void debugCommandsStillChangeTheHeldArtifact() {
        Artifact artifact = wield("diamond_sword");
        assertEquals(List.of("§aset Steve kills: 0 -> 7"), debug("rep set kills 7 Steve"));
        assertEquals(7, artifact.getItemReputation().getKills());
        assertEquals("§aSimulated 3 boss kills for Steve.", debug("simulate bosses 3 Steve").getLast()); // the item may also drift
        assertEquals(3, artifacts.getLoadedArtifacts().get(STEVE).getItemReputation().getBossKills());
        assertSame(artifacts.getLoadedArtifacts().get(STEVE), store.items.get(artifact.getArtifactStorageKey()));
    }

    @Test
    void aNewIdentityKeepsTheHeldEquipmentType() {
        wield("bow");
        for (String command : List.of("reset", "seed reroll", "seed set 5", "seed import 6")) {
            debug(command + " Steve");
            assertEquals("bow", artifacts.getLoadedArtifacts().get(STEVE).getItemCategory(), command);
        }
        assertEquals(6L, artifacts.getLoadedArtifacts().get(STEVE).getArtifactSeed());
    }

    @Test
    void theAbilityCommandsReadTheNamedPlayer() {
        wield("bow");
        String profile = "profile-of-" + STEVE;
        assertEquals("§6Ability explain for Steve: id=" + profile, debug("ability explain Steve").getFirst());
        assertTrue(debug("ability tree Steve").getFirst().startsWith("§6Ability tree for Steve: "));
        assertEquals("§6Ability profile for Steve: §f" + profile, debug("ability show Steve").getFirst());
        assertEquals("§6Ability profile for Steve: §f" + profile, debug("ability Steve").getFirst());
        assertEquals(List.of("§cPlayer not found: Alex"), debug("ability explain Alex"));
        assertEquals(List.of("§cConsole must provide a player: /ol debug ability explain <player>"), debug("ability explain"));

        Player alex = player(new UUID(0, 3), "Alex");
        messages.clear();
        new DebugCommand(plugin).execute(alex, "ol", new String[]{"ability", "explain", "Steve"});
        assertEquals("§6Ability explain for Steve: id=" + profile, messages.getFirst());
    }

    @Test
    void awakenSaysWhyNothingHappened() {
        Artifact artifact = wield("diamond_sword");
        assertEquals(List.of("§eNo awakening path fits Steve's artifact yet (archetype: unformed)."), debug("awaken Steve"));
        artifact.setAwakeningPath("Stormblade");
        assertEquals(List.of("§eAwakening already active: Stormblade."), debug("awaken Steve"));
    }

    @Test
    void simulatedKillsAreBounded() {
        Artifact artifact = wield("diamond_sword");
        for (String command : List.of("simulate bosses 101", "simulate multikill 2000000000", "simulate bosses 0")) {
            assertEquals(List.of("§cCount must be between 1 and 100."), debug(command + " Steve"));
        }
        assertEquals(0, artifact.getItemReputation().getKills());
    }

    @Test
    void storageNamesTheCurrentOwnerNotTheOneWrittenOnTheItem() {
        Artifact artifact = wield("diamond_sword");
        List<String> lines = debug("artifact storage Steve");
        assertTrue(lines.contains("§7owner=§f" + STEVE + " §7mainHand=§fkey=" + artifact.getArtifactStorageKey() + ", version=3"), lines.toString());
        assertFalse(String.join("\n", lines).contains(FORMER_OWNER.toString()), lines.toString());
    }

    @Test
    void thePersistenceTestReadsTheStorage() {
        assertEquals(List.of("§aPersistence test: reading from mysql works."), debug("persistence test"));
        store.outage = new IllegalStateException("Failed loading niches", new java.sql.SQLException("Connection refused"));
        assertEquals(List.of("§cPersistence test: reading from mysql failed. Failed loading niches: Connection refused"), debug("persistence test"));
    }

    @Test
    void anUnreadableHeldArtifactIsReportedInsteadOfFailingTheCommand() {
        Artifact artifact = hold("diamond_sword");
        store.outage = new IllegalStateException("simulated outage");
        var command = new ObtuseLootCommand(plugin);
        for (String name : List.of("inspect", "reroll", "debug-profile", "dump-held", "repair-state", "force-awaken", "force-converge")) {
            messages.clear();
            assertTrue(command.onCommand(steve, null, "ol", new String[]{name}));
            assertEquals(List.of("§cThis artifact can't be read right now. Try again shortly."), messages, name);
        }
        assertEquals(List.of("§cThe artifact Steve is holding can't be used right now."), debug("inspect Steve"));
        assertTrue(debug("artifact storage Steve").getLast().contains(artifact.getArtifactStorageKey()));
    }

    private List<String> debug(String command) {
        messages.clear();
        assertTrue(new DebugCommand(plugin).execute(console, "ol", command.split(" ")));
        return List.copyOf(messages);
    }

    /** Like {@link #hold}, a few ticks later: the server has noticed the item. */
    private Artifact wield(String category) {
        Artifact artifact = hold(category);
        assertSame(artifact, plugin.getArtifactItemStorage().activateHeld(steve));
        return artifact;
    }

    /** Puts a stored artifact in Steve's hand. Its item still carries the name of the player it was made for. */
    private Artifact hold(String category) {
        Artifact artifact = new Artifact(FORMER_OWNER, category);
        artifact.setArtifactStorageKey("artifact:" + new UUID(0, 9));
        artifact.setArtifactSeed(-777L);
        store.items.put(artifact.getArtifactStorageKey(), artifact);
        Map<String, Object> tags = new HashMap<>();
        PersistentDataContainer pdc = api(PersistentDataContainer.class, (name, args) -> switch (name) {
            case "get" -> tags.get(args[0].toString());
            case "set" -> tags.put(args[0].toString(), args[2]);
            case "remove" -> tags.remove(args[0].toString());
            default -> unexpected(name);
        });
        ItemMeta meta = api(ItemMeta.class, (name, args) -> name.equals("getPersistentDataContainer") ? pdc : unexpected(name));
        held = new ItemStack() {
            @Override public Material getType() { return Material.DIAMOND_SWORD; }
            @Override public boolean hasItemMeta() { return true; }
            @Override public ItemMeta getItemMeta() { return meta; }
            @Override public boolean setItemMeta(ItemMeta ignored) { return true; }
            @Override public boolean isEmpty() { return false; }
            @Override public io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer() { return pdc; }
        };
        plugin.getArtifactItemStorage().stampMinimalIdentity(held, artifact);
        return artifact;
    }

    private Player player(UUID id, String name) {
        PlayerInventory inventory = api(PlayerInventory.class, (method, args) -> switch (method) {
            case "getItemInMainHand" -> held;
            case "getItem" -> args[0] == EquipmentSlot.HAND ? held : null;
            default -> unexpected(method);
        });
        World world = api(World.class, (method, args) -> method.equals("getUID") ? new UUID(0, 5) : unexpected(method));
        return api(Player.class, (method, args) -> switch (method) {
            case "getUniqueId" -> id;
            case "getName" -> name;
            case "getInventory" -> inventory;
            case "getWorld" -> world;
            case "getLocation" -> new org.bukkit.Location(world, 0, 64, 0);
            case "isOnline", "hasPermission" -> true;
            case "isDead" -> false;
            case "getHealth" -> 20.0D;
            default -> hear(method, args);
        });
    }

    private Object hear(String method, Object[] args) {
        if (!method.equals("sendMessage")) return unexpected(method);
        messages.add((String) args[0]);
        return null;
    }

    private void inject(String field, Object value) throws Exception {
        set(ObtuseLoot.class, plugin, field, value);
    }

    private static Object set(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        Object previous = field.get(target);
        field.set(target, value);
        return previous;
    }

    @FunctionalInterface
    private interface Call {
        Object call(String method, Object[] args);
    }

    private static <T> T api(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "toString" -> type.getSimpleName();
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> call.call(method.getName(), args);
        }));
    }

    private static Object unexpected(String method) {
        throw new AssertionError(method);
    }

    /** Holds item profiles only: a player-level record would belong to no item. */
    private static final class Store implements PlayerStateStore {
        private final Map<String, Artifact> items = new HashMap<>();
        private RuntimeException outage;

        @Override public Artifact loadArtifactProfile(String key) { check(); return items.get(key); }
        @Override public void saveArtifactProfile(Artifact artifact) { check(); items.put(artifact.getArtifactStorageKey(), artifact); }
        @Override public String loadNicheState() { check(); return null; }
        @Override public Artifact loadArtifact(UUID player) { throw new AssertionError("player-level artifact"); }
        @Override public void saveArtifact(UUID player, Artifact artifact) { throw new AssertionError("player-level artifact"); }
        @Override public ArtifactReputation loadReputation(UUID player) { throw new AssertionError("player-level reputation"); }
        @Override public void saveReputation(UUID player, ArtifactReputation reputation) { throw new AssertionError("player-level reputation"); }

        private void check() {
            if (outage != null) throw outage;
        }
    }
}
