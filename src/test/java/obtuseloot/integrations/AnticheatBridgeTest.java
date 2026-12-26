package obtuseloot.integrations;

import obtuseloot.movement.Moved;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.EventExecutor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * An anticheat's complaint about a movement of ours is taken back, and no other. The complaints are a made-up event of
 * the shape such events have: it can be cancelled and names its player. No anticheat was run for this.
 */
class AnticheatBridgeTest {
    /** A complaint as an anticheat would announce it. */
    public static class Flag extends Event implements Cancellable {
        private static final HandlerList HANDLERS = new HandlerList();
        private final Player player;
        private boolean cancelled;
        public Flag(Player player) { super(true); this.player = player; }
        public Player getPlayer() { return player; }
        @Override public boolean isCancelled() { return cancelled; }
        @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
        @Override public HandlerList getHandlers() { return HANDLERS; }
        public static HandlerList getHandlerList() { return HANDLERS; }
    }
    public static class OtherFlag extends Flag { public OtherFlag(Player player) { super(player); } }
    /** An event that tells of something and cannot be taken back. */
    public static class Notice extends Event {
        private static final HandlerList HANDLERS = new HandlerList();
        public Player getPlayer() { return null; }
        @Override public HandlerList getHandlers() { return HANDLERS; }
    }
    /** One that can be taken back but is about nobody. */
    public static class Nameless extends Event implements Cancellable {
        private static final HandlerList HANDLERS = new HandlerList();
        @Override public boolean isCancelled() { return false; }
        @Override public void setCancelled(boolean cancel) { }
        @Override public HandlerList getHandlers() { return HANDLERS; }
    }
    /** An anticheat's own record of a player, as some hand out in place of the player. */
    public interface User { UUID getUniqueId(); }
    public static class UserFlag extends Event implements Cancellable {
        private static final HandlerList HANDLERS = new HandlerList();
        private final User user;
        private boolean cancelled;
        public UserFlag(User user) { this.user = user; }
        public User getPlayer() { return user; }
        @Override public boolean isCancelled() { return cancelled; }
        @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
        @Override public HandlerList getHandlers() { return HANDLERS; }
    }
    /** One whose player is a name and nothing to know them by. */
    public static class NamedFlag extends Nameless { public String getPlayer() { return "Steve"; } }
    /** One whose player cannot be read. */
    public static class Broken extends Flag {
        public Broken() { super(null); }
        @Override public Player getPlayer() { throw new IllegalStateException("not on this thread"); }
    }

    private static final String FLAG = Flag.class.getName(), OTHER = OtherFlag.class.getName(), ABSENT = "me.frep.vulcan.api.event.VulcanFlagEvent";
    private final Map<Class<? extends Event>, EventExecutor> bound = new HashMap<>();
    private final List<String> logged = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();
    private boolean enabled = true;

    @BeforeEach void setUp() {
        Moved.forget();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord entry) { logged.add(entry.getLevel() + " " + entry.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
    }
    @AfterEach void tearDown() { Moved.forget(); }

    /**
     * Started the way the plugin starts it, with an anticheat's event really there. Seen on a server beside Vulcan
     * on 2026-12-26: the binder reached for the bridge before there was one, and nothing was listened to.
     */
    @Test void startedOnAServerItListensToAnEventThatIsThere() {
        var registered = new ArrayList<Object[]>();
        ClassLoader loader = getClass().getClassLoader();
        Object manager = Proxy.newProxyInstance(loader, new Class<?>[]{org.bukkit.plugin.PluginManager.class}, (self, method, args) -> {
            if (method.getName().equals("registerEvent")) { registered.add(args); return null; }
            throw new UnsupportedOperationException(method.getName());
        });
        Object server = Proxy.newProxyInstance(loader, new Class<?>[]{org.bukkit.Server.class}, (self, method, args) -> {
            if (method.getName().equals("getPluginManager")) return manager;
            throw new UnsupportedOperationException(method.getName());
        });
        var plugin = (org.bukkit.plugin.Plugin) Proxy.newProxyInstance(loader, new Class<?>[]{org.bukkit.plugin.Plugin.class}, (self, method, args) -> switch (method.getName()) {
            case "getServer" -> server;
            case "getLogger" -> logger;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        var bridge = AnticheatBridge.start(plugin, List.of(FLAG, ABSENT), () -> true);
        assertEquals(List.of("INFO Anticheat flag event " + FLAG + ": listening", "INFO Anticheat flag event " + ABSENT + ": not installed"), logged);
        assertEquals(1, registered.size());
        assertEquals(Flag.class, registered.getFirst()[0]);
        assertNotNull(registered.getFirst()[1], "the listener it is registered under");
        assertEquals(org.bukkit.event.EventPriority.LOWEST, registered.getFirst()[2]);
        // What was registered takes a complaint back.
        var moved = UUID.randomUUID();
        Moved.mark(player(moved), 20);
        var complaint = new Flag(player(moved));
        try { ((EventExecutor) registered.getFirst()[3]).execute((org.bukkit.event.Listener) registered.getFirst()[1], complaint); }
        catch (org.bukkit.event.EventException failure) { throw new AssertionError(failure); }
        assertTrue(complaint.isCancelled());
        assertNotNull(bridge);
    }

    private AnticheatBridge bridge(String... names) {
        return new AnticheatBridge(List.of(names), getClass().getClassLoader(), bound::put, () -> enabled, logger);
    }
    private static Player player(UUID id) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (self, method, args) -> {
            if (method.getName().equals("getUniqueId")) return id;
            throw new AssertionError("Unexpected API call: " + method.getName() + " (a complaint may come from any thread)");
        });
    }
    private Flag complain(Flag flag) throws Exception { bound.get(flag.getClass()).execute(null, flag); return flag; }

    @Test void aComplaintAboutSomebodyWeJustMovedIsTakenBackAndCounted() throws Exception {
        var bridge = bridge(FLAG);
        assertEquals(List.of(FLAG + ": listening, 0 excused"), bridge.status());
        var moved = player(UUID.randomUUID()); var cheat = player(UUID.randomUUID());
        Moved.mark(moved, 20);
        assertTrue(complain(new Flag(moved)).isCancelled());
        assertFalse(complain(new Flag(cheat)).isCancelled(), "somebody we did not move answers for themselves");
        assertFalse(complain(new Flag(null)).isCancelled());
        assertTrue(complain(new Flag(moved)).isCancelled());
        assertEquals(2, bridge.excused(FLAG));
        assertEquals(List.of(FLAG + ": listening, 2 excused"), bridge.status());
        for (int i = 0; i < 21; i++) Moved.tick();
        assertFalse(complain(new Flag(moved)).isCancelled(), "the mark has run out: what they do now is their own");
        assertEquals(2, bridge.excused(FLAG));
        assertEquals(List.of("INFO Anticheat flag event " + FLAG + ": listening"), logged);
    }

    @Test void aServerCanSwitchItOffWhileItRuns() throws Exception {
        var bridge = bridge(FLAG);
        var moved = player(UUID.randomUUID());
        Moved.mark(moved, 20);
        enabled = false;
        assertFalse(complain(new Flag(moved)).isCancelled());
        enabled = true;
        assertTrue(complain(new Flag(moved)).isCancelled());
        assertEquals(1, bridge.excused(FLAG));
    }

    @Test void eachNamedEventIsLookedForOnceAndSaidHowItStands() {
        var bridge = bridge(ABSENT, " " + FLAG + " ", FLAG, "", Notice.class.getName(), Nameless.class.getName(), String.class.getName(), OTHER);
        assertEquals(List.of(ABSENT + ": not installed",
                FLAG + ": listening, 0 excused",
                Notice.class.getName() + ": not an event that can be cancelled",
                Nameless.class.getName() + ": does not name a player",
                String.class.getName() + ": not an event that can be cancelled",
                OTHER + ": listening, 0 excused"), bridge.status());
        assertEquals(java.util.Set.of(Flag.class, OtherFlag.class), bound.keySet());
        assertEquals(6, logged.size(), "one line each, whichever way it went: " + logged);
        assertEquals("INFO Anticheat flag event " + ABSENT + ": not installed", logged.getFirst());
        assertEquals(0, bridge.excused(ABSENT));
        assertEquals(List.of(), bridge(/* nothing named */).status());
    }

    @Test void aComplaintThatNamesTheAnticheatsOwnRecordOfThePlayerIsReadToo() throws Exception {
        var bridge = bridge(UserFlag.class.getName(), NamedFlag.class.getName());
        assertEquals(List.of(UserFlag.class.getName() + ": listening, 0 excused", NamedFlag.class.getName() + ": does not name a player"), bridge.status());
        var moved = UUID.randomUUID();
        Moved.mark(player(moved), 20);
        var ours = new UserFlag(() -> moved); var theirs = new UserFlag(UUID::randomUUID); var nobodys = new UserFlag(null);
        for (var flag : List.of(ours, theirs, nobodys)) bound.get(UserFlag.class).execute(null, flag);
        assertTrue(ours.isCancelled());
        assertFalse(theirs.isCancelled());
        assertFalse(nobodys.isCancelled());
        assertEquals(1, bridge.excused(UserFlag.class.getName()));
        assertEquals(2, logged.size(), "nothing went wrong: " + logged);
    }

    @Test void complaintsAreCountedByTheirKind() throws Exception {
        var bridge = bridge(FLAG, OTHER);
        var moved = player(UUID.randomUUID());
        Moved.mark(moved, 20);
        complain(new OtherFlag(moved)); complain(new OtherFlag(moved)); complain(new Flag(moved));
        assertEquals(1, bridge.excused(FLAG));
        assertEquals(2, bridge.excused(OTHER));
        // An event of another kind handed to the wrong listener is left alone.
        var stray = new Flag(moved);
        bound.get(OtherFlag.class).execute(null, stray);
        assertFalse(stray.isCancelled());
    }

    @Test void aComplaintThatCannotBeReadIsLeftAsItIsAndSaidOnce() throws Exception {
        var bridge = bridge(Broken.class.getName());
        logged.clear();
        for (int i = 0; i < 3; i++) assertFalse(complain(new Broken()).isCancelled());
        assertEquals(1, logged.size(), logged.toString());
        assertTrue(logged.getFirst().startsWith("WARNING Could not read " + Broken.class.getName()), logged.getFirst());
        assertEquals(0, bridge.excused(Broken.class.getName()));
    }

    @Test void anEventThatCannotBeListenedToIsNamedAndTheRestStillAre() {
        var bridge = new AnticheatBridge(List.of(FLAG, OTHER), getClass().getClassLoader(), (type, executor) -> {
            if (type == Flag.class) throw new IllegalStateException("no handler list");
            bound.put(type, executor);
        }, () -> true, logger);
        assertEquals(List.of(FLAG + ": could not be listened to (java.lang.IllegalStateException: no handler list)", OTHER + ": listening, 0 excused"), bridge.status());
    }
}
