package obtuseloot.protection;

import obtuseloot.protection.ArtifactActEvent.Kind;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The order in which the guards of a server are asked, and that the first refusal is the answer. Other plugins are a
 * reaction to each event called; the claim plugins that are asked directly are stand-ins of the same shape.
 */
class ServerWardensTest {
    private final List<Event> called = new ArrayList<>();
    private final List<String> hooked = new ArrayList<>(), logged = new ArrayList<>();
    /** What other plugins do when they hear an event. */
    private Consumer<Event> others = event -> { };
    /** Whether the listener that takes questions back is registered, as on a server. */
    private boolean listening = true;
    private boolean useHooks = true, askByEvents = true, bypass, op, sees = true, pvp = true;
    private GameMode mode = GameMode.SURVIVAL;
    /** What a claim plugin that tells breaking from placing says about breaking. */
    private boolean breaks = true;
    private int tick = 100, spawnRadius, creatures;
    private final List<Hook> hooks = new ArrayList<>();
    private final Questions questions = new Questions();
    private final Logger logger = Logger.getAnonymousLogger();
    private World world;
    private Player actor;
    private boolean seated; private int stoodUp;
    private ServerWardens wardens;
    private Object previousServer;

    @BeforeEach void setUp() throws Exception {
        Field server = Bukkit.class.getDeclaredField("server"); server.setAccessible(true); previousServer = server.get(null);
        server.set(null, fake(Server.class, "server", "getSpawnRadius", (Supplier<?>) () -> spawnRadius, "getCurrentTick", (Supplier<?>) () -> tick));
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord entry) { logged.add(entry.getLevel() + " " + entry.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        world = fake(World.class, "world", "getUID", new UUID(0, 1), "getEnvironment", World.Environment.NORMAL,
                "getPVP", (Supplier<?>) () -> pvp, "getSpawnLocation", (Supplier<?>) () -> new Location(world, 0, 64, 0));
        actor = fake(Player.class, "Actor", "getUniqueId", new UUID(0, 2), "hasPermission", (Supplier<?>) () -> bypass, "isOp", (Supplier<?>) () -> op,
                "canSee", (Supplier<?>) () -> sees, "getWorld", world, "getGameMode", (Supplier<?>) () -> mode,
                "isInsideVehicle", (Supplier<?>) () -> seated, "leaveVehicle", (Supplier<?>) () -> { seated = false; stoodUp++; return true; },
                "getInventory", fake(PlayerInventory.class, "pockets", "getItemInMainHand", (Supplier<?>) () -> null));
    }
    @AfterEach void tearDown() throws Exception {
        Field server = Bukkit.class.getDeclaredField("server"); server.setAccessible(true); server.set(null, previousServer);
    }

    /** The guards as the plugin starts them, with this test for a server. */
    private ServerWardens wardens() {
        if (wardens == null) wardens = new ServerWardens(logger, this::call, hooks, () -> useHooks, () -> askByEvents, () -> tick,
                by -> fake(DamageSource.class, "a blow by " + by));
        return wardens;
    }
    /**
     * As the server calls an event: everybody else first, and the listener that takes a question back last of all. Each
     * of its methods is called as the server calls it: where it is on the event's own list of listeners and the event is
     * of the kind it names. (A hand at a spot on something has no list of its own: a second method for it was called
     * after the first, found the question taken back and heard a no. Every armor stand was refused, seen on a server
     * 2026-12-29, and this test had each method called by hand.)
     */
    private void call(Event event) {
        called.add(event);
        if (!(event instanceof ArtifactActEvent)) assertTrue(Questions.asked(event), "our own listeners can tell a question from what happened");
        others.accept(event);
        if (!listening) return;
        for (var method : Questions.class.getMethods()) {
            if (!method.isAnnotationPresent(org.bukkit.event.EventHandler.class)) continue;
            var kind = method.getParameterTypes()[0];
            try { if (kind.isInstance(event) && kind.getMethod("getHandlerList").invoke(null) == event.getHandlers()) method.invoke(questions, event); }
            catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        }
    }
    private List<String> names() { return called.stream().map(event -> event.getClass().getSimpleName()).toList(); }
    private static void refuse(Event event, Class<? extends Event> kind) { if (kind.isInstance(event)) ((Cancellable) event).setCancelled(true); }

    private Hook hook(String name, boolean allows) {
        return new Hook() {
            @Override public String plugin() { return name; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { hooked.add(name + " " + kind); return allows; }
        };
    }
    /** A claim plugin that tells a block broken from a block placed. */
    private Hook breaker(String name) {
        return new Hook() {
            @Override public String plugin() { return name; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { hooked.add(name + " " + kind); return true; }
            @Override public boolean allowsBreaking(Player by, Block block) { hooked.add(name + " break"); return breaks; }
        };
    }
    private Block block(int x, int z) {
        return fake(Block.class, "block " + x + "," + z, "getWorld", world, "getX", x, "getY", 64, "getZ", z, "getType", Material.STONE,
                "getLocation", (Supplier<?>) () -> new Location(world, x, 64, z), "getState", (Supplier<?>) () -> fake(BlockState.class, "stone as it is"),
                "getRelative", (Supplier<?>) () -> fake(Block.class, "beneath"));
    }
    private <T extends Entity> T creature(Class<T> type, Object... more) {
        var pairs = new ArrayList<Object>(List.of("getUniqueId", new UUID(7, ++creatures), "getHeight", 1.4, "hasMetadata", false, "isInvulnerable", false, "getWorld", world,
                "getGameMode", GameMode.SURVIVAL, "getLocation", (Supplier<?>) () -> new Location(world, 3, 64, 0)));
        pairs.addAll(List.of(more));
        return fake(type, type.getSimpleName().toLowerCase(), pairs.toArray());
    }

    // ------------------------------------------------------------------ the order

    @Test void everyQuestionGoesToTheOwnEventThenTheClaimPluginsThenTheEventOfTheSameThingDoneByHand() {
        hooks.add(hook("Claims", true));
        var stone = block(5, 0); var cow = creature(Cow.class);
        assertTrue(wardens().mayBuild(actor, stone));
        assertTrue(wardens().mayUse(actor, stone));
        assertTrue(wardens().mayTend(actor, cow));
        assertTrue(wardens().mayHarm(actor, cow));
        assertTrue(wardens().mayEnter(actor, new Location(world, 9, 64, 9)));
        assertEquals(List.of("ArtifactActEvent", "BlockPlaceEvent", "ArtifactActEvent", "PlayerInteractEvent", "ArtifactActEvent", "PlayerInteractAtEntityEvent",
                "ArtifactActEvent", "EntityDamageByEntityEvent", "ArtifactActEvent"), names());
        assertEquals(List.of("Claims BUILD", "Claims USE", "Claims TEND", "Claims HARM"), hooked, "nobody can be asked directly about arriving somewhere");
        var own = called.stream().filter(ArtifactActEvent.class::isInstance).map(ArtifactActEvent.class::cast).toList();
        assertEquals(List.of(Kind.BUILD, Kind.USE, Kind.TEND, Kind.HARM, Kind.ENTER), own.stream().map(ArtifactActEvent::getKind).toList());
        assertSame(actor, own.getFirst().getActor());
        assertSame(stone, own.get(0).getBlock());
        assertSame(cow, own.get(3).getEntity());
        assertEquals(new Location(world, 9, 64, 9), own.get(4).getPlace());
        assertEquals(new Location(world, 5, 64, 0), own.get(1).getPlace(), "a block or a creature is asked about where it is");
    }

    @Test void theQuestionsAreTheEventsOfAHandDoingTheSameAndAreTakenBackOnceAnswered() {
        var stone = block(5, 0); var cow = creature(Cow.class);
        wardens().mayBuild(actor, stone); wardens().mayUse(actor, stone); wardens().mayTend(actor, cow); wardens().mayHarm(actor, cow);
        var build = (BlockPlaceEvent) called.get(1);
        assertSame(stone, build.getBlockPlaced()); assertSame(actor, build.getPlayer()); assertTrue(build.canBuild());
        var use = (PlayerInteractEvent) called.get(3);
        assertEquals(Action.RIGHT_CLICK_BLOCK, use.getAction()); assertSame(stone, use.getClickedBlock()); assertNull(use.getItem(), "about the block, not about what is held");
        // Every click on a creature is a hand at a spot on it to the server, so a guard may listen for that alone.
        var tend = (org.bukkit.event.player.PlayerInteractAtEntityEvent) called.get(5);
        assertSame(cow, tend.getRightClicked());
        var harm = (EntityDamageByEntityEvent) called.get(7);
        assertSame(actor, harm.getDamager()); assertSame(cow, harm.getEntity());
        assertEquals(EntityDamageEvent.DamageCause.ENTITY_ATTACK, harm.getCause());
        assertEquals(0.0, harm.getDamage(), "a blow that takes nothing");
        // Nothing was placed, clicked or struck: whoever looks after everybody else finds the event cancelled.
        for (Event question : List.of(build, use, tend, harm)) {
            assertTrue(((Cancellable) question).isCancelled(), question.getClass().getSimpleName());
            assertFalse(Questions.asked(question), "and it is no question any more once it is answered");
        }
    }

    /**
     * Found by a review (2026-12-28): a fire put out was asked about as a fire placed, which GriefPrevention answers by
     * its rule against lighting fires near other players and WorldGuard by its lighter flag.
     */
    @Test void aBlockTakenAwayIsAskedAboutAsABlockBrokenAndNotAsOnePlaced() {
        hooks.add(hook("Claims", true)); hooks.add(breaker("Regions"));
        var fire = block(5, 0);
        for (boolean registered : new boolean[]{true, false}) {
            listening = registered; tick++; called.clear(); hooked.clear();
            others = event -> { };
            assertTrue(wardens().mayBreak(actor, fire));
            assertEquals(List.of("ArtifactActEvent", "BlockBreakEvent"), names());
            assertEquals(List.of("Claims BUILD", "Regions break"), hooked, "a plugin that knows no other question is asked as for any change of a block");
            assertEquals(Kind.BUILD, ((ArtifactActEvent) called.get(0)).getKind());
            var broken = (BlockBreakEvent) called.get(1);
            assertSame(fire, broken.getBlock()); assertSame(actor, broken.getPlayer());
            assertEquals(registered, broken.isCancelled(), "nothing was broken: on a server the question is taken back");
            assertFalse(Questions.asked(broken));
            // The two questions about one block are two questions, in the same tick too.
            others = event -> refuse(event, BlockPlaceEvent.class);
            assertFalse(wardens().mayBuild(actor, fire));
            assertTrue(wardens().mayBreak(actor, fire), "whoever refuses a placement has not refused a break");
            tick++;
            others = event -> refuse(event, BlockBreakEvent.class);
            assertFalse(wardens().mayBreak(actor, fire));
            assertTrue(wardens().mayBuild(actor, fire));
        }
        listening = true; tick++; others = event -> { };
        breaks = false;
        called.clear();
        assertFalse(wardens().mayBreak(actor, fire));
        assertEquals(List.of("ArtifactActEvent"), names(), "refused directly, no event of a hand is called");
        assertTrue(wardens().mayBuild(actor, fire), "and its answer about breaking is not its answer about placing");
        tick++; askByEvents = false; breaks = true; called.clear();
        assertTrue(wardens().mayBreak(actor, fire));
        assertEquals(List.of("ArtifactActEvent"), names(), "with questions by event off, none is asked");
        assertFalse(wardens().mayBreak(actor, null));
        assertFalse(wardens().mayBreak(null, fire));
        assertTrue(Wardens.NONE.mayBreak(actor, fire));
        assertTrue(Wardens.NONE.mayChange(actor, fire));
    }

    @Test void theOwnEventIsAskedFirstAndItsRefusalIsTheAnswer() {
        hooks.add(hook("Claims", true));
        others = event -> refuse(event, ArtifactActEvent.class);
        assertFalse(wardens().mayBuild(actor, block(5, 0)));
        assertFalse(wardens().mayEnter(actor, new Location(world, 9, 64, 9)));
        assertEquals(List.of("ArtifactActEvent", "ArtifactActEvent"), names(), "nobody else is asked once somebody has refused");
        assertEquals(List.of(), hooked);
    }

    @Test void aClaimPluginThatIsAskedDirectlyRefusesBeforeAnyEventOfAHandIsCalled() {
        hooks.add(hook("Open", true)); hooks.add(hook("Claims", false)); hooks.add(hook("Later", true));
        assertFalse(wardens().mayUse(actor, block(5, 0)));
        assertEquals(List.of("Open USE", "Claims USE"), hooked);
        assertEquals(List.of("ArtifactActEvent"), names());
    }

    @Test void anyPluginThatCancelsTheEventOfAHandRefuses() {
        var stone = block(5, 0); var cow = creature(Cow.class);
        for (boolean registered : new boolean[]{true, false}) {
            listening = registered; tick++;
            others = event -> refuse(event, BlockPlaceEvent.class);
            assertFalse(wardens().mayBuild(actor, stone));
            assertTrue(wardens().mayUse(actor, stone), "each question is its own");
            others = event -> { if (event instanceof BlockPlaceEvent build) build.setBuild(false); };
            tick++;
            assertFalse(wardens().mayBuild(actor, stone), "a placement that may not be built is refused though nobody cancelled it");
            others = event -> { if (event instanceof PlayerInteractEvent use) use.setUseInteractedBlock(Event.Result.DENY); };
            assertFalse(wardens().mayUse(actor, block(6, 0)));
            others = event -> refuse(event, PlayerInteractEntityEvent.class);
            assertFalse(wardens().mayTend(actor, cow));
            assertTrue(wardens().mayHarm(actor, cow));
            others = event -> refuse(event, EntityDamageByEntityEvent.class);
            assertFalse(wardens().mayHarm(actor, creature(Cow.class)));
        }
    }

    /** Seen beside GSit on 2026-12-26: the question about a stair sat the player down, and the cancelled click read as a refusal. */
    @Test void aSittingPluginThatSeatsThePlayerOnTheQuestionIsNoRefusalAndThePlayerStandsUpAgain() {
        others = event -> { if (event instanceof PlayerInteractEvent use) { seated = true; use.setCancelled(true); } };
        assertTrue(wardens().mayUse(actor, block(5, 0)), "a seat is given only where nobody before refused");
        assertFalse(seated);
        assertEquals(1, stoodUp);
        // The same with a click on somebody or something.
        others = event -> { if (event instanceof PlayerInteractEntityEvent hand) { seated = true; hand.setCancelled(true); } };
        assertTrue(wardens().mayTend(actor, creature(Cow.class)));
        assertFalse(seated);
        assertEquals(2, stoodUp);
        // Somebody who already sat is left sitting, and a refusal stays one.
        seated = true; tick++;
        others = event -> { if (event instanceof PlayerInteractEvent use) use.setCancelled(true); };
        assertFalse(wardens().mayUse(actor, block(5, 0)));
        assertTrue(seated);
        assertEquals(2, stoodUp);
        seated = false;
    }

    /** A stand-in with the shape of what AuraSkills 2.4.2 has for this, as read from its jar. */
    public static final class Skills {
        public final Regions regions = new Regions();
        public Regions getRegionManager() { return regions; }
        public static final class Regions {
            public final List<Block> placed = new ArrayList<>();
            public int removed;
            public boolean isPlacedBlock(Block block) { return placed.contains(block); }
            public void removePlacedBlock(Block block) { placed.remove(block); removed++; }
        }
    }

    /** Seen beside AuraSkills on 2026-12-26: the question about a log left it marked as placed by a player. */
    @Test void aMarkThatAQuestionAboutBuildingLeavesInAnotherPluginsRecordIsTakenOffAgain() throws Exception {
        var skills = new Skills();
        wardens().marks(PlacedMarks.auraSkills((Object) skills, logger));
        var log = block(5, 0);
        others = event -> { if (event instanceof BlockPlaceEvent build) skills.regions.placed.add(build.getBlock()); };
        assertTrue(wardens().mayBuild(actor, log));
        assertEquals(List.of(), skills.regions.placed, "nothing was placed");
        assertEquals(1, skills.regions.removed);
        // A block a player did place stays marked.
        var plank = block(6, 0);
        skills.regions.placed.add(plank);
        others = event -> { };
        assertTrue(wardens().mayBuild(actor, plank));
        assertEquals(List.of(plank), skills.regions.placed);
        assertEquals(1, skills.regions.removed);
        // A version that names things otherwise is named once and changes nothing.
        assertThrows(NoSuchMethodException.class, () -> PlacedMarks.auraSkills(new Object(), logger));
        assertSame(PlacedMarks.NONE, PlacedMarks.auraSkills((org.bukkit.plugin.Plugin) null, logger));
    }

    @Test void questionsByEventCanBeAskedForSomeKindsOfActOnly() {
        var some = new ServerWardens(logger, this::call, hooks, () -> useHooks, (java.util.function.Predicate<Kind>) kind -> kind == Kind.HARM, () -> tick,
                by -> fake(DamageSource.class, "a blow by " + by));
        others = event -> refuse(event, BlockPlaceEvent.class);
        assertTrue(some.mayBuild(actor, block(5, 0)), "building is not asked about by event");
        assertEquals(List.of("ArtifactActEvent"), names());
        others = event -> refuse(event, EntityDamageByEntityEvent.class);
        assertFalse(some.mayHarm(actor, creature(Cow.class)), "a blow is");
    }

    /**
     * A seat is asked about with a guard's own rule for getting onto something and with nothing else: no made-up
     * click, which a guard would answer by the block underfoot and the thing in hand (a review of round 20).
     */
    @Test void aSeatIsAskedAboutOnlyOfAGuardThatHasARuleForIt() {
        boolean[] seats = {true};
        hooks.add(hook("Claims", false));
        hooks.add(new Hook() {
            @Override public String plugin() { return "Regions"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { hooked.add("Regions " + kind); return true; }
            @Override public boolean allowsSeat(Player by, Location at) { hooked.add("Regions seat " + at.getBlockX()); return seats[0]; }
        });
        var here = new Location(world, 9, 64, 9);
        assertTrue(wardens().maySit(actor, here), "a guard that refuses every block has no say about a seat; the one with a rule allows it");
        seats[0] = false;
        assertFalse(wardens().maySit(actor, here));
        assertEquals(List.of("Regions seat 9", "Regions seat 9"), hooked, "asked each time, and of nobody about a block");
        assertEquals(List.of(), names(), "and no event is made up for it");
        bypass = true;
        assertTrue(wardens().maySit(actor, here), "whoever passes every guard of ours is not asked about");
        bypass = false; useHooks = false;
        assertTrue(wardens().maySit(actor, here), "with the hooks off nobody can be asked: the game's own announcement of the seating is all there is");
        useHooks = true;
        assertFalse(wardens().maySit(actor, null));
        assertFalse(wardens().maySit(null, here));
        // A guard that cannot be asked is named once and does not refuse.
        hooks.clear(); wardens = null; hooked.clear();
        hooks.add(new Hook() {
            @Override public String plugin() { return "Broken"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { return true; }
            @Override public boolean allowsSeat(Player by, Location at) throws Exception { throw new NoSuchMethodException("gone"); }
        });
        assertTrue(wardens().maySit(actor, here));
        assertEquals(List.of(), wardens().hooks());
        assertEquals(1, logged.size(), logged.toString());
        // A guard that can no longer be asked about seats and can about everything else stays, and says so once (a third review of round 20).
        hooks.clear(); wardens = null; hooked.clear(); logged.clear();
        boolean[] failing = {true};
        hooks.add(new Hook() {
            @Override public String plugin() { return "Half"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { hooked.add("Half " + kind); return true; }
            @Override public boolean allowsSeat(Player by, Location at) throws Unasked {
                if (!failing[0]) return true;
                failing[0] = false; throw new Unasked(new IllegalStateException("its platform is gone"));
            }
        });
        assertTrue(wardens().maySit(actor, here), "it does not refuse");
        assertTrue(wardens().maySit(actor, here));
        assertEquals(List.of("Half"), wardens().hooks(), "and is still asked about blocks and creatures");
        assertEquals(1, logged.size(), logged.toString());
        assertTrue(logged.getFirst().contains("seat"), logged.toString());
    }

    /** WorldGuard's plugin object with the one more method its seat question needs. */
    public static final class Seats {
        final Regions regions = new Regions();
        public Query createProtectionQuery() { return new Query(regions); }
        public com.sk89q.worldguard.LocalPlayer wrapPlayer(Player player) {
            return new com.sk89q.worldguard.LocalPlayer() {
                @Override public com.sk89q.worldedit.world.World getWorld() { return () -> "world"; }
                @Override public String getName() { return "Actor"; }
            };
        }
    }

    /**
     * The question itself, run against stand-ins that have WorldGuard's names and shapes (src/test/java/com/sk89q):
     * what is asked, in which order, about which place, and what each answer comes to. What WorldGuard's own two
     * listeners do with a seating was read in its code (7.0.19) and is what the order here follows; a third review of
     * round 20 found that nothing ran this question in a unit test, and that a world with its regions switched off
     * refused every seat.
     */
    @Test void worldGuardIsAskedAboutASeatAsItsOwnListenersAskAboutOne() throws Exception {
        var asked = new ArrayList<String>();
        boolean[] passes = {false}, builds = {true}, enters = {true};
        var ofWorld = new com.sk89q.worldguard.config.WorldConfiguration();
        var settings = new com.sk89q.worldguard.config.ConfigurationManager() {
            @Override public com.sk89q.worldguard.config.WorldConfiguration get(com.sk89q.worldedit.world.World of) { asked.add("regions on"); return ofWorld; }
        };
        var query = new com.sk89q.worldguard.protection.regions.RegionQuery() {
            private String said(String what, com.sk89q.worldedit.util.Location at, com.sk89q.worldguard.protection.flags.StateFlag[] flags) {
                var names = new ArrayList<String>();
                for (var flag : flags) names.add(flag.getName());
                return what + " " + String.join(" or ", names) + " at " + at.x() + " " + at.y() + " " + at.z();
            }
            @Override public boolean testBuild(com.sk89q.worldedit.util.Location at, com.sk89q.worldguard.LocalPlayer player,
                    com.sk89q.worldguard.protection.flags.StateFlag... flags) { asked.add(said("build or", at, flags)); return builds[0]; }
            @Override public boolean testState(com.sk89q.worldedit.util.Location at, com.sk89q.worldguard.LocalPlayer player,
                    com.sk89q.worldguard.protection.flags.StateFlag... flags) { asked.add(said("state", at, flags)); return enters[0]; }
        };
        var platform = new com.sk89q.worldguard.internal.platform.WorldGuardPlatform() {
            @Override public com.sk89q.worldguard.config.ConfigurationManager getGlobalStateManager() { return settings; }
            @Override public com.sk89q.worldguard.session.SessionManager getSessionManager() { return (player, in) -> { asked.add("passes everything"); return passes[0]; }; }
            @Override public com.sk89q.worldguard.protection.regions.RegionContainer getRegionContainer() {
                return new com.sk89q.worldguard.protection.regions.RegionContainer() {
                    @Override public com.sk89q.worldguard.protection.regions.RegionQuery createQuery() { return query; }
                };
            }
        };
        com.sk89q.worldguard.WorldGuard.platform = platform;
        try {
            var hook = Hook.worldGuard(new Seats());
            assertNull(hook.unasked(), "this WorldGuard has what the question needs");
            var named = fake(World.class, "named world", "getName", "world");
            var here = new Location(named, 9.5, 64, -2.5);
            String build = "build or ride or interact at 9.5 64.0 -2.5", entry = "state entry at 9.5 64.0 -2.5";
            assertTrue(hook.allowsSeat(actor, here));
            assertEquals(List.of("regions on", "passes everything", build, entry), asked, "asked of the place of the seat, in the listeners' order");
            asked.clear(); builds[0] = false;
            assertFalse(hook.allowsSeat(actor, here), "may not build there and neither riding nor interacting is allowed");
            assertEquals(List.of("regions on", "passes everything", build), asked);
            asked.clear(); builds[0] = true; enters[0] = false;
            assertFalse(hook.allowsSeat(actor, here), "may not enter there: its watch on moving would call the seating off");
            settings.usePlayerMove = false;
            asked.clear();
            assertTrue(hook.allowsSeat(actor, here), "with that watch switched off nothing calls it off");
            assertEquals(List.of("regions on", "passes everything", build), asked);
            settings.usePlayerMove = true;
            asked.clear(); passes[0] = true; builds[0] = false;
            assertTrue(hook.allowsSeat(actor, here), "whoever it lets pass everything");
            assertEquals(List.of("regions on", "passes everything"), asked);
            asked.clear(); passes[0] = false; ofWorld.useRegions = false;
            assertTrue(hook.allowsSeat(actor, here), "where the world's regions are switched off it guards nothing, though the same question would say no");
            assertEquals(List.of("regions on"), asked);
            ofWorld.useRegions = true; builds[0] = true; enters[0] = true;
            // A boat set down there is a second question, put as its listener for whatever somebody puts into the world has it.
            asked.clear();
            assertTrue(hook.allowsBoat(actor, here));
            assertEquals(List.of("regions on", "passes everything", "build or vehicle-place at 9.5 64.0 -2.5"), asked);
            builds[0] = false; assertFalse(hook.allowsBoat(actor, here)); builds[0] = true;
            // A failure when asked: this one question is given up and the rest of the hook is as it was.
            com.sk89q.worldguard.WorldGuard.platform = null;
            assertThrows(Hook.Unasked.class, () -> hook.allowsSeat(actor, here));
            com.sk89q.worldguard.WorldGuard.platform = platform;
            asked.clear();
            assertTrue(hook.allowsSeat(actor, here));
            assertTrue(hook.allowsBoat(actor, here));
            assertEquals(List.of(), asked, "not asked again");
            assertNotNull(hook.unasked());
            assertTrue(hook.allows(Kind.USE, actor, block(5, 0), null));
        } finally { com.sk89q.worldguard.WorldGuard.platform = null; }
        // Another version, without the plugin's method for it: its seats are not asked about, and the start says so.
        var old = Hook.worldGuard(new Regions());
        assertNotNull(old.unasked());
        assertTrue(old.allowsSeat(actor, new Location(world, 9.5, 64, -2.5)));
    }

    @Test void aClaimPluginThatThrowsIsNamedOnceAndNotAskedAgainWhileEverythingElseCarriesOn() {
        hooks.add(new Hook() {
            @Override public String plugin() { return "Broken"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) throws Exception { hooked.add("Broken " + kind); throw new NoSuchMethodException("gone"); }
        });
        hooks.add(hook("Claims", true));
        assertEquals(List.of("Broken", "Claims"), wardens().hooks());
        assertTrue(wardens().mayBuild(actor, block(5, 0)), "what cannot be asked does not refuse");
        assertEquals(List.of("Broken BUILD", "Claims BUILD"), hooked);
        assertEquals(List.of("ArtifactActEvent", "BlockPlaceEvent"), names(), "and the events still ask whoever listens");
        assertEquals(List.of("Claims"), wardens().hooks());
        assertTrue(wardens().mayBuild(actor, block(6, 0)));
        assertTrue(wardens().mayUse(actor, block(6, 0)));
        assertEquals(List.of("Broken BUILD", "Claims BUILD", "Claims BUILD", "Claims USE"), hooked);
        assertEquals(1, logged.size(), logged.toString());
        assertTrue(logged.getFirst().startsWith("WARNING Broken could not be asked"), logged.getFirst());
        // With questions by event turned off, the ground the lost hook guarded is still asked about by events.
        askByEvents = false;
        others = event -> refuse(event, BlockPlaceEvent.class);
        assertFalse(wardens().mayBuild(actor, block(7, 0)), "asked by event although that is off");
        others = event -> { }; askByEvents = true;
        // An error of the other plugin's classes is no more reason for an ability to fail than an exception is.
        hooks.clear(); wardens = null;
        hooks.add(new Hook() {
            @Override public String plugin() { return "Older"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { throw new NoSuchMethodError("moved"); }
        });
        assertTrue(wardens().mayBuild(actor, block(7, 0)));
        assertEquals(List.of(), wardens().hooks());
        assertEquals(2, logged.size());
    }

    @Test void aServerCanSwitchTheDirectQuestionsAndTheEventsOfAHandOff() {
        hooks.add(hook("Claims", false));
        useHooks = false;
        assertTrue(wardens().mayBuild(actor, block(5, 0)));
        assertEquals(List.of(), hooked);
        assertEquals(List.of("ArtifactActEvent", "BlockPlaceEvent"), names());
        called.clear(); askByEvents = false; tick++;
        others = event -> refuse(event, BlockPlaceEvent.class);
        assertTrue(wardens().mayBuild(actor, block(5, 0)));
        assertEquals(List.of("ArtifactActEvent"), names(), "the own event is always called");
        useHooks = true; tick++;
        assertFalse(wardens().mayBuild(actor, block(5, 0)), "both settings are read each time");
    }

    // ------------------------------------------------------------------ what needs no asking

    @Test void whatTheGameItselfWouldNotAllowIsRefusedWithoutAskingAnybody() {
        hooks.add(hook("Claims", true));
        var friend = creature(Player.class);
        pvp = false;
        assertFalse(wardens().mayHarm(actor, friend), "the world has no fights");
        pvp = true; sees = false; tick++;
        assertFalse(wardens().mayHarm(actor, friend), "nobody strikes at whom they cannot see");
        assertFalse(wardens().mayTend(actor, friend));
        sees = true;
        assertFalse(wardens().mayHarm(actor, creature(Player.class, "getGameMode", GameMode.CREATIVE)));
        assertFalse(wardens().mayHarm(actor, creature(Player.class, "getGameMode", GameMode.SPECTATOR)));
        assertFalse(wardens().mayTend(actor, creature(Player.class, "getGameMode", GameMode.SPECTATOR)));
        assertFalse(wardens().mayHarm(actor, creature(Player.class, "isInvulnerable", true)));
        assertFalse(wardens().mayHarm(actor, creature(Player.class, "hasMetadata", true)), "a figure another plugin put there");
        assertFalse(wardens().mayHarm(actor, creature(Cow.class, "hasMetadata", true)));
        assertFalse(wardens().mayTend(actor, creature(Cow.class, "hasMetadata", true)));
        assertFalse(wardens().mayHarm(actor, creature(Cow.class, "isInvulnerable", true)));
        for (var notACreature : List.of(ArmorStand.class, ItemDisplay.class, Marker.class, Mannequin.class)) {
            assertFalse(wardens().mayHarm(actor, creature(notACreature)), notACreature.getSimpleName());
            assertFalse(wardens().mayTend(actor, creature(notACreature)), notACreature.getSimpleName());
        }
        // In adventure mode the game lets a hand change and break no block, and use everything (a review, 2026-12-28).
        mode = GameMode.ADVENTURE;
        assertFalse(wardens().mayChange(actor, block(40, 0)), "adventure mode: no block is lit, grown or set down");
        assertFalse(wardens().mayBreak(actor, block(40, 0)), "adventure mode: none is taken away");
        assertEquals(List.of(), names());
        assertEquals(List.of(), hooked);
        assertTrue(wardens().mayUse(actor, block(40, 0)), "a door opens in adventure mode");
        // An act that changes no block and only needs ground its holder may build on is no hand at a block: a third
        // review found a likeness and loose things drawn in stopped by the first form of this rule.
        assertTrue(wardens().mayBuild(actor, block(40, 0)), "whose ground it is can be asked in any game mode");
        assertEquals(List.of("ArtifactActEvent", "PlayerInteractEvent", "ArtifactActEvent", "BlockPlaceEvent"), names());
        mode = GameMode.SURVIVAL; tick++; called.clear(); hooked.clear();
        assertTrue(wardens().mayChange(actor, block(40, 0)));
        assertEquals(List.of("ArtifactActEvent", "BlockPlaceEvent"), names(), "a block changed is asked about as placed where it is, as before");
        assertEquals(List.of("Claims BUILD"), hooked);
        assertTrue(wardens().mayBuild(actor, block(40, 0)), "and the two are two questions");
        assertEquals(4, called.size());
        tick++; called.clear(); hooked.clear();
        spawnRadius = 16;
        assertFalse(wardens().mayBuild(actor, block(16, -16)), "inside the server's spawn protection");
        assertFalse(wardens().mayBreak(actor, block(16, -16)), "inside the server's spawn protection");
        assertFalse(wardens().mayChange(actor, block(16, -16)), "inside the server's spawn protection");
        assertFalse(wardens().mayUse(actor, block(3, 3)));
        assertEquals(List.of(), names());
        assertEquals(List.of(), hooked);
        assertTrue(wardens().mayBuild(actor, block(17, 0)), "just outside");
        op = true;
        assertTrue(wardens().mayBuild(actor, block(2, 2)), "those who run the server build at spawn");
        tick++;
        assertTrue(wardens().mayHarm(actor, friend));
        assertTrue(wardens().mayTend(actor, friend));
        assertFalse(wardens().mayBuild(null, block(40, 0)));
        assertFalse(wardens().mayBuild(actor, null));
        assertFalse(wardens().mayHarm(actor, null));
        assertFalse(wardens().mayEnter(actor, null));
    }

    @Test void thePermissionToBypassSkipsEveryPluginButNotTheGame() {
        hooks.add(hook("Claims", false));
        others = event -> refuse(event, ArtifactActEvent.class);
        bypass = true;
        assertTrue(wardens().mayBuild(actor, block(5, 0)));
        assertTrue(wardens().mayHarm(actor, creature(Cow.class)));
        assertEquals(List.of(), names());
        assertEquals(List.of(), hooked);
        pvp = false;
        assertFalse(wardens().mayHarm(actor, creature(Player.class)));
        spawnRadius = 16;
        assertFalse(wardens().mayBuild(actor, block(1, 1)));
    }

    @Test void anAnswerIsRememberedForTheRestOfTheTick() {
        var stone = block(5, 0); var cow = creature(Cow.class);
        others = event -> refuse(event, BlockPlaceEvent.class);
        assertFalse(wardens().mayBuild(actor, stone));
        others = event -> { };
        assertFalse(wardens().mayBuild(actor, block(5, 0)), "the same block, the same question, the same tick");
        assertEquals(2, called.size());
        assertTrue(wardens().mayUse(actor, stone), "another question");
        assertTrue(wardens().mayBuild(actor, block(6, 0)), "another block");
        assertTrue(wardens().mayHarm(actor, cow)); assertTrue(wardens().mayHarm(actor, cow)); assertTrue(wardens().mayTend(actor, cow));
        var other = fake(Player.class, "Other", "getUniqueId", new UUID(0, 3), "hasPermission", false, "isOp", false, "getGameMode", GameMode.SURVIVAL,
                "getInventory", fake(PlayerInventory.class, "pockets", "getItemInMainHand", (Supplier<?>) () -> null));
        assertTrue(wardens().mayBuild(other, stone), "another player");
        assertEquals(List.of("ArtifactActEvent", "BlockPlaceEvent", "ArtifactActEvent", "PlayerInteractEvent", "ArtifactActEvent", "BlockPlaceEvent",
                "ArtifactActEvent", "EntityDamageByEntityEvent", "ArtifactActEvent", "PlayerInteractAtEntityEvent", "ArtifactActEvent", "BlockPlaceEvent"), names());
        called.clear(); tick++;
        assertTrue(wardens().mayBuild(actor, stone), "asked again in the next tick");
        assertEquals(2, called.size());
    }

    // ------------------------------------------------------------------ the claim plugins asked directly

    /** The shape of WorldGuard's plugin and of what it hands out to ask with. */
    public static final class Regions {
        final List<String> asked = new ArrayList<>();
        boolean allow = true;
        public Query createProtectionQuery() { return new Query(this); }
    }
    public static final class Query {
        private final Regions regions;
        Query(Regions regions) { this.regions = regions; }
        public boolean testBlockPlace(Object cause, Location at, Material type) { return said("place " + type + " " + at.getBlockX()); }
        public boolean testBlockBreak(Object cause, Block block) { return said("break " + block.getX()); }
        public boolean testBlockInteract(Object cause, Block block) { return said("interact"); }
        public boolean testEntityInteract(Object cause, Entity entity) { return said("entity"); }
        public boolean testEntityDamage(Object cause, Entity entity) { return said("damage"); }
        private boolean said(String what) { regions.asked.add(what); return regions.allow; }
    }

    @Test void worldGuardIsAskedInItsOwnTermsForEachKindOfAct() throws Exception {
        var regions = new Regions();
        var hook = Hook.worldGuard(regions);
        assertEquals("WorldGuard", hook.plugin());
        var stone = block(5, 0); var cow = creature(Cow.class);
        assertTrue(hook.allows(Kind.BUILD, actor, stone, null));
        assertTrue(hook.allows(Kind.USE, actor, stone, null));
        assertTrue(hook.allows(Kind.TEND, actor, null, cow));
        assertTrue(hook.allows(Kind.HARM, actor, null, cow));
        assertTrue(hook.allows(Kind.ENTER, actor, null, null));
        assertEquals(List.of("place STONE 5", "interact", "entity", "damage"), regions.asked);
        assertTrue(hook.allowsBreaking(actor, stone));
        assertEquals("break 5", regions.asked.getLast(), "a block taken away is a block broken, not one placed");
        regions.allow = false;
        assertFalse(hook.allowsBreaking(actor, stone));
        for (Kind kind : List.of(Kind.BUILD, Kind.USE)) assertFalse(hook.allows(kind, actor, stone, null), kind.name());
        for (Kind kind : List.of(Kind.TEND, Kind.HARM)) assertFalse(hook.allows(kind, actor, null, cow), kind.name());
        assertTrue(hook.allows(Kind.ENTER, actor, null, null));
        assertThrows(NoSuchMethodException.class, () -> Hook.worldGuard(new Object()), "another version, another shape: found out when the plugin starts");
    }

    /**
     * An armor stand is refused to every ability that tends or harms, as what only looks like a creature. The ability
     * that turns its limbs has a question of its own, and guards are asked as about a hand on the stand (round 23: asked
     * as something tended, it was refused everywhere, and no unit test of the ability could tell).
     */
    @Test void anArmorStandIsAskedAboutAsAHandOnItAndCountsAsBuilding() throws Exception {
        var at = block(3, 0);
        var stand = creature(ArmorStand.class, "getHeight", 2.0, "getLocation", fake(at));
        hooks.add(hook("Claims", true));
        assertTrue(wardens().mayArrange(actor, stand)); assertTrue(wardens().mayArrange(actor, stand));
        assertEquals(List.of("Claims BUILD"), hooked, "asked once a tick; a plugin with no rule of its own for a stand is asked about building there");
        assertEquals(List.of("ArtifactActEvent", "PlayerInteractAtEntityEvent"), names());
        var act = (ArtifactActEvent) called.getFirst();
        assertEquals(Kind.BUILD, act.getKind()); assertSame(stand, act.getEntity()); assertSame(at, act.getBlock());
        assertTrue(called.stream().skip(1).allMatch(event -> ((Cancellable) event).isCancelled()), "the hand is taken back");
        for (var kind : List.of(ArtifactActEvent.class, org.bukkit.event.player.PlayerInteractAtEntityEvent.class, PlayerInteractEntityEvent.class)) {
            tick++; others = event -> refuse(event, kind);
            assertFalse(wardens().mayArrange(actor, stand), "refused by whoever hears " + kind.getSimpleName());
        }
        others = event -> { };
        // The game's own rules, whoever guards the ground: adventure mode, spawn protection, somebody's figure, a stand nobody is meant to touch.
        called.clear();
        tick++; mode = GameMode.ADVENTURE; assertFalse(wardens().mayArrange(actor, stand)); mode = GameMode.SURVIVAL;
        tick++; spawnRadius = 16; assertFalse(wardens().mayArrange(actor, stand)); spawnRadius = 0;
        assertFalse(wardens().mayArrange(actor, creature(ArmorStand.class, "hasMetadata", true, "getLocation", fake(at))));
        assertFalse(wardens().mayArrange(actor, creature(ArmorStand.class, "isInvulnerable", true, "getLocation", fake(at))));
        assertFalse(wardens().mayArrange(actor, null));
        assertEquals(List.of(), called, "nobody is asked about any of that");
        // WorldGuard's question about a hand on something knows a stand by itself; GriefPrevention takes one for an item frame hung there.
        var regions = new Regions();
        assertTrue(Hook.worldGuard(regions).allowsArranging(actor, stand)); assertEquals(List.of("entity"), regions.asked);
        regions.allow = false; assertFalse(Hook.worldGuard(regions).allowsArranging(actor, stand));
        var answering = new AnsweringClaims();
        assertTrue(Hook.griefPrevention(answering).allowsArranging(actor, stand)); assertEquals(List.of("build 3 ITEM_FRAME"), answering.asked);
        answering.reason = "no"; assertFalse(Hook.griefPrevention(answering).allowsArranging(actor, stand));
        var claims = new Claims(); var claim = claims.dataStore.here = new Claim();
        assertFalse(Hook.griefPrevention(claims).allowsArranging(actor, stand)); assertEquals(List.of("Build"), claim.asked, "a version without that question: the trust to build");
        // A boat set down in a claim wants the trust for things that hold things, as GriefPrevention has it for a boat in the hand; ground nobody claimed is free.
        claim.asked.clear();
        assertFalse(Hook.griefPrevention(claims).allowsBoat(actor, fake(at))); assertEquals(List.of("Inventory"), claim.asked);
        claims.dataStore.here = null; assertTrue(Hook.griefPrevention(claims).allowsBoat(actor, fake(at)));
        // And a guard that says no is the end of it: the hand is not asked about.
        tick++; hooks.add(hook("Regions", false)); wardens = null; called.clear();
        assertFalse(wardens().mayArrange(actor, stand)); assertEquals(List.of("ArtifactActEvent"), names());
    }
    /**
     * A boat set down where one swims: each guard is asked about the seat and about the boat, one without a rule of its
     * own about boats as for building there. Nobody is asked by a made-up event: the boat itself is announced.
     */
    @Test void aBoatIsAskedAboutAsASeatAndAsSomethingSetDown() {
        var at = fake(block(3, 0));
        boolean[] seat = {true};
        hooks.add(new Hook() {
            @Override public String plugin() { return "Claims"; }
            @Override public boolean allows(Kind kind, Player by, Block block, Entity entity) { hooked.add("Claims " + kind + " " + block.getX()); return breaks; }
            @Override public boolean allowsSeat(Player by, Location where) { hooked.add("Claims seat"); return seat[0]; }
        });
        assertTrue(wardens().mayLaunch(actor, at));
        assertEquals(List.of("Claims seat", "Claims BUILD 3"), hooked);
        assertEquals(List.of(), names());
        breaks = false; assertFalse(wardens().mayLaunch(actor, at)); assertTrue(wardens().maySit(actor, at), "a seat is no boat");
        breaks = true; seat[0] = false; assertFalse(wardens().mayLaunch(actor, at));
        seat[0] = true; spawnRadius = 16; assertTrue(wardens().mayLaunch(actor, at), "as the game has it for a boat in the hand"); spawnRadius = 0;
        breaks = false; bypass = true; assertTrue(wardens().mayLaunch(actor, at)); bypass = false;
        useHooks = false; assertTrue(wardens().mayLaunch(actor, at));
        assertFalse(wardens().mayLaunch(actor, null));
    }

    /** A place whose block is that one. */
    private Location fake(Block block) { return new Location(world, 3, 64, 0) { @Override public Block getBlock() { return block; } }; }

    /** The shape of GriefPrevention's plugin, its store of claims, a claim and the kinds of trust. */
    public static final class Claims {
        public Store dataStore = new Store();
    }
    /** GriefPrevention as it is now, with its own two questions about a block: the reason for a refusal, or nothing. */
    public static final class AnsweringClaims {
        public Store dataStore = new Store();
        final List<String> asked = new ArrayList<>();
        String reason;
        public String allowBreak(Player player, Block block, Location at) { asked.add("break " + at.getBlockX()); return reason; }
        public String allowBuild(Player player, Location at, Material what) { asked.add("build " + at.getBlockX() + " " + what); return reason; }
        public String allowBuild(Player player, Location at) { throw new AssertionError("the other one"); }
    }
    public static final class Store {
        Claim here;
        final List<Location> looked = new ArrayList<>();
        public Claim getClaimAt(Location at, boolean ignoreHeight, Claim cached) { assertFalse(ignoreHeight); assertNull(cached); looked.add(at); return here; }
        public Claim getClaimAt(Location at, boolean ignoreHeight, boolean ignoreSubclaims, Claim cached) { throw new AssertionError("the other one"); }
    }
    public enum Trust { Edit, Build, Inventory, Access, Manage }
    public static final class Claim {
        final List<String> asked = new ArrayList<>();
        Trust held = Trust.Access;
        public Supplier<String> checkPermission(Player player, Trust needed, Event why) {
            asked.add(needed.name());
            // The trusts are a ladder: who may build may open chests, and who may open chests may use doors.
            return held.ordinal() <= needed.ordinal() ? null : () -> "You don't have permission";
        }
        public Supplier<String> checkPermission(UUID player, Trust needed, Event why) { throw new AssertionError("the other one"); }
    }

    @Test void griefPreventionIsAskedForTheTrustEachKindOfActNeeds() throws Exception {
        var claims = new Claims();
        var hook = Hook.griefPrevention(claims);
        assertEquals("GriefPrevention", hook.plugin());
        var stone = block(5, 0); var cow = creature(Cow.class);
        var chest = fake(Block.class, "chest", "getLocation", (Supplier<?>) () -> new Location(world, 6, 64, 0), "getState", fake(Chest.class, "chest as it is"));
        for (Kind kind : List.of(Kind.BUILD, Kind.USE)) assertTrue(hook.allows(kind, actor, stone, null), "ground nobody claimed is free");
        assertEquals(1, claims.dataStore.looked.size(), "a door is GriefPrevention's own settings' business: the claim is not even looked up");
        var claim = claims.dataStore.here = new Claim();
        assertFalse(hook.allows(Kind.BUILD, actor, stone, null));
        assertTrue(hook.allows(Kind.USE, actor, stone, null), "a door or a button: nothing is answered here, the question by event gets GriefPrevention's own answer");
        assertFalse(hook.allows(Kind.USE, actor, chest, null), "what holds things");
        var bell = fake(Block.class, "bell", "getLocation", (Supplier<?>) () -> new Location(world, 7, 64, 0), "getState", (Supplier<?>) () -> null, "getType", (Supplier<?>) () -> Material.BELL);
        assertFalse(hook.allows(Kind.USE, actor, bell, null), "a bell is rung with the trust for chests, as GriefPrevention has it for a hand, and asked here it tells the player nothing");
        assertEquals("Inventory", claim.asked.removeLast());
        assertFalse(hook.allows(Kind.TEND, actor, null, cow));
        assertFalse(hook.allows(Kind.HARM, actor, null, cow));
        assertEquals(List.of("Build", "Inventory", "Inventory", "Inventory"), claim.asked);
        assertFalse(hook.allowsBreaking(actor, stone), "a version without a question of its own about a break is asked for the trust to build");
        assertEquals("Build", claim.asked.removeLast());
        // A block placed or taken away is asked about with GriefPrevention's own questions where it has them. They tell
        // the player nothing and also answer for ground nobody claimed where it lets nobody build outside a claim (a
        // third and a fourth review: asked by event, that refusal came with a line in chat at every try).
        var answering = new AnsweringClaims(); var theirs = answering.dataStore.here = new Claim();
        var asking = Hook.griefPrevention(answering);
        assertTrue(asking.allows(Kind.BUILD, actor, stone, null));
        assertTrue(asking.allowsBreaking(actor, stone));
        answering.reason = "You can't build here unless you claim some land first.";
        assertFalse(asking.allows(Kind.BUILD, actor, stone, null));
        assertFalse(asking.allowsBreaking(actor, stone));
        assertEquals(List.of("build 5 STONE", "break 5", "build 5 STONE", "break 5"), answering.asked);
        assertEquals(List.of(), theirs.asked, "the claim is not asked by us as well");
        assertFalse(asking.allows(Kind.USE, actor, chest, null), "what holds things is still a matter of trust");
        assertEquals(List.of("Inventory"), theirs.asked);
        // It lets anyone fight monsters inside a claim, has its own rules for players, and none for arriving.
        assertTrue(hook.allows(Kind.HARM, actor, null, creature(Zombie.class)));
        assertTrue(hook.allows(Kind.HARM, actor, null, creature(Player.class)));
        assertTrue(hook.allows(Kind.TEND, actor, null, creature(Player.class)));
        assertTrue(hook.allows(Kind.ENTER, actor, null, null));
        assertEquals(4, claim.asked.size());
        claim.held = Trust.Build;
        assertTrue(hook.allows(Kind.BUILD, actor, stone, null));
        assertTrue(hook.allows(Kind.USE, actor, chest, null));
        assertTrue(hook.allows(Kind.HARM, actor, null, cow));
        assertThrows(NoSuchFieldException.class, () -> Hook.griefPrevention(new Object()));
    }

    @Test void griefDefenderIsAskedItsOwnQuestionsForEachKindOfAct() throws Exception {
        var asked = new ArrayList<String>();
        var allow = new boolean[] {true};
        var known = new boolean[] {true};
        com.griefdefender.api.User user = new com.griefdefender.api.User() {
            @Override public boolean canBreak(Object location) { asked.add("break " + (location instanceof Location)); return allow[0]; }
            @Override public boolean canPlace(Object placed, Object location) { asked.add("place " + (placed instanceof Block) + " " + (location instanceof Location)); return allow[0]; }
            @Override public boolean canUseBlock(Object location, com.griefdefender.api.claim.TrustType trust, boolean left, boolean right) {
                asked.add("use " + (location instanceof Location) + " " + trust.name() + " " + left + " " + right); return allow[0]; }
            @Override public boolean canInteractWithEntity(Object with, Object entity, com.griefdefender.api.claim.TrustType trust) { asked.add("tend " + (entity instanceof Entity) + " " + trust.name()); return allow[0]; }
            @Override public boolean canHurtEntity(Object with, Object entity) { asked.add("hurt " + (entity instanceof Entity)); return allow[0]; }
        };
        com.griefdefender.api.GriefDefender.core = id -> known[0] && id.equals(actor.getUniqueId()) ? user : null;
        try {
            var hook = Hook.griefDefender(getClass().getClassLoader());
            assertEquals("GriefDefender", hook.plugin());
            var stone = block(5, 0); var cow = creature(Cow.class);
            var chest = fake(Block.class, "chest", "getLocation", (Supplier<?>) () -> new Location(world, 6, 64, 0), "getState", fake(Chest.class, "chest as it is"));
            assertTrue(hook.allows(Kind.BUILD, actor, stone, null));
            assertTrue(hook.allows(Kind.USE, actor, stone, null));
            assertTrue(hook.allows(Kind.USE, actor, chest, null));
            assertTrue(hook.allows(Kind.TEND, actor, null, cow));
            assertTrue(hook.allows(Kind.HARM, actor, null, cow));
            assertEquals(List.of("break true", "place true true", "use true accessor false true", "use true container false true", "tend true container", "hurt true"), asked);
            asked.clear();
            assertTrue(hook.allowsBreaking(actor, stone));
            assertEquals(List.of("break true"), asked, "a block taken away: whether it could be placed there is not asked");
            asked.clear();
            assertTrue(hook.allows(Kind.TEND, actor, null, creature(Player.class)), "help for another player is no matter for a claim");
            assertTrue(hook.allows(Kind.ENTER, actor, null, null));
            assertEquals(List.of(), asked);
            assertTrue(hook.allows(Kind.HARM, actor, null, creature(Player.class)));
            assertEquals(List.of("hurt true"), asked, "whom one may hurt is GriefDefender's to say, players included");
            allow[0] = false;
            asked.clear();
            for (Kind kind : List.of(Kind.BUILD, Kind.USE)) assertFalse(hook.allows(kind, actor, stone, null));
            assertEquals(List.of("break true", "use true accessor false true"), asked, "refused to break, placing is not asked any more");
            for (Kind kind : List.of(Kind.TEND, Kind.HARM)) assertFalse(hook.allows(kind, actor, null, cow));
            assertFalse(hook.allowsBreaking(actor, stone));
            known[0] = false;
            assertTrue(hook.allowsBreaking(actor, stone));
            assertTrue(hook.allows(Kind.BUILD, actor, stone, null), "somebody it does not know: it has nothing to say, the question by event follows");
            com.griefdefender.api.GriefDefender.core = null;
            assertTrue(hook.allows(Kind.BUILD, actor, stone, null), "not running");
            assertThrows(ClassNotFoundException.class, () -> Hook.griefDefender(new ClassLoader(null) { }));
        } finally { com.griefdefender.api.GriefDefender.core = null; }
    }

    // ------------------------------------------------------------------ starting on a server

    public interface RegionsPlugin extends Plugin { Query createProtectionQuery(); }

    @Test void startingLooksOnceForTheClaimPluginsThatAreThereAndNamesOneItCannotAsk() {
        var regions = new Regions();
        var installed = new HashMap<String, Plugin>();
        installed.put("WorldGuard", fake(RegionsPlugin.class, "WorldGuard", "isEnabled", true, "createProtectionQuery", (Supplier<?>) regions::createProtectionQuery));
        installed.put("GriefPrevention", fake(Plugin.class, "GriefPrevention", "isEnabled", true));
        var registered = new ArrayList<Object>();
        var manager = fake(PluginManager.class, "plugins", "getPlugin", (Function<Object[], Object>) args -> installed.get((String) args[0]),
                "registerEvents", (Function<Object[], Object>) args -> { registered.add(args[0]); return null; },
                "callEvent", (Function<Object[], Object>) args -> { call((Event) args[0]); return null; });
        var plugin = fake(Plugin.class, "ObtuseLoot", "getLogger", logger, "getServer", fake(Server.class, "server", "getPluginManager", manager));
        var started = ServerWardens.start(plugin, () -> true, () -> true);
        assertEquals(List.of("WorldGuard"), started.hooks());
        assertEquals(1, registered.size());
        assertInstanceOf(Questions.class, registered.getFirst());
        assertEquals(3, logged.size(), logged.toString());
        assertTrue(logged.get(0).startsWith("INFO WorldGuard found"), logged.get(0));
        assertTrue(logged.get(1).startsWith("WARNING WorldGuard cannot be asked about its rules for whoever gets onto something"),
                "this stand-in has not what the seat question needs, and the start says so: " + logged.get(1));
        assertTrue(logged.get(2).startsWith("WARNING GriefPrevention is installed but could not be asked directly"), logged.get(2));
        regions.allow = false;
        assertFalse(started.mayUse(actor, block(5, 0)));
        assertEquals(List.of("interact"), regions.asked);
        // A plugin that is installed but switched off guards nothing.
        logged.clear();
        installed.put("WorldGuard", fake(RegionsPlugin.class, "WorldGuard", "isEnabled", false));
        installed.remove("GriefPrevention");
        assertEquals(List.of(), ServerWardens.start(plugin, () -> true, () -> true).hooks());
        assertEquals(List.of(), logged);
    }

    @Test void untilThePluginSetsItsOwnNobodyGuardsAnything() {
        assertSame(Wardens.NONE, Wardens.get());
        try {
            Wardens.set(wardens());
            assertSame(wardens(), Wardens.get());
            others = event -> refuse(event, ArtifactActEvent.class);
            Ask.begin();
            assertFalse(Ask.build(actor, block(5, 0)));
            assertTrue(Ask.refused(), "whoever ran the ability can tell a refusal from nothing to do");
            Ask.begin();
            assertFalse(Ask.refused());
        } finally { Wardens.set(null); }
        assertSame(Wardens.NONE, Wardens.get());
        assertTrue(Ask.build(actor, block(5, 0)));
    }

    // ------------------------------------------------------------------ stand-ins

    /** Answers by the name of the method: a value, what a {@link Supplier} gives now, or what a {@link Function} makes of the arguments. */
    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, String name, Object... pairs) {
        Map<String, Object> answers = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) answers.put((String) pairs[i], pairs[i + 1]);
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            String call = method.getName();
            if (call.equals("equals")) return proxy == args[0];
            if (call.equals("hashCode")) return System.identityHashCode(proxy);
            if (call.equals("toString")) return name;
            if (!answers.containsKey(call)) throw new AssertionError("Unexpected API call: " + name + "." + call);
            Object answer = answers.get(call);
            return answer instanceof Supplier<?> now ? now.get() : answer instanceof Function<?, ?> made ? ((Function<Object[], Object>) made).apply(args) : answer;
        }));
    }
}
