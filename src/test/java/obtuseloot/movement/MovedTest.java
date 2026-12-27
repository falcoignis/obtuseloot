package obtuseloot.movement;

import obtuseloot.abilities.verbs.Motion;
import obtuseloot.config.RuntimeSettings;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Whom the plugin has just moved, and the one way it gives a player a speed. */
class MovedTest {
    private RuntimeSettings.Snapshot previous;
    private final List<Vector> set = new ArrayList<>();

    @BeforeEach void setUp() { previous = RuntimeSettings.get(); RuntimeSettings.load(new YamlConfiguration()); Moved.forget(); }
    @AfterEach void tearDown() throws Exception {
        Moved.forget();
        var field = RuntimeSettings.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, previous);
    }

    private Player player(UUID id) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (self, method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "setVelocity" -> { set.add(((Vector) args[0]).clone()); yield null; }
            case "equals" -> self == args[0];
            case "hashCode" -> id.hashCode();
            default -> throw new AssertionError("Unexpected API call: " + method.getName());
        });
    }
    private static void ticks(int many) { for (int i = 0; i < many; i++) Moved.tick(); }

    @Test void aMarkLastsForItsTicksAndNoLonger() {
        var id = UUID.randomUUID();
        assertFalse(Moved.lately(id));
        assertFalse(Moved.lately(null));
        Moved.mark(player(id), 20);
        assertTrue(Moved.lately(id));
        assertFalse(Moved.lately(UUID.randomUUID()), "nobody else is excused");
        ticks(20);
        assertTrue(Moved.lately(id), "the twentieth tick is still within twenty ticks");
        ticks(1);
        assertFalse(Moved.lately(id));
    }

    @Test void aLongerMarkIsNotCutShortByAShorterOne() {
        var id = UUID.randomUUID();
        Moved.mark(player(id), 100);
        Moved.mark(player(id), 5);
        ticks(50);
        assertTrue(Moved.lately(id));
        Moved.mark(player(id), 100);
        ticks(100);
        assertTrue(Moved.lately(id), "and a later one adds to it");
        ticks(1);
        assertFalse(Moved.lately(id));
        Moved.mark(player(id), -5);
        assertTrue(Moved.lately(id), "no ticks is this tick");
        ticks(1);
        assertFalse(Moved.lately(id));
    }

    @Test void marksThatRanOutAreDroppedAndForgettingStartsOver() {
        var id = UUID.randomUUID();
        Moved.mark(player(id), 3);
        ticks(400);
        assertFalse(Moved.lately(id));
        assertEquals(400, Moved.now());
        Moved.mark(player(id), 3);
        Moved.forget();
        assertEquals(0, Moved.now());
        assertFalse(Moved.lately(id));
    }

    /** An anticheat reports from a thread of its own. */
    @Test void anyThreadMayAsk() throws Exception {
        var id = UUID.randomUUID();
        Moved.mark(player(id), 1000);
        var failure = new AtomicReference<Throwable>();
        var start = new CountDownLatch(1);
        var threads = new ArrayList<Thread>();
        for (int i = 0; i < 4; i++) {
            var thread = new Thread(() -> {
                try { start.await(); for (int n = 0; n < 2000; n++) if (!Moved.lately(id) || Moved.lately(UUID.randomUUID())) throw new AssertionError("wrong answer"); }
                catch (Throwable thrown) { failure.set(thrown); }
            });
            threads.add(thread); thread.start();
        }
        start.countDown();
        for (int n = 0; n < 600; n++) { Moved.tick(); Moved.mark(player(UUID.randomUUID()), 1); }
        for (var thread : threads) thread.join();
        assertNull(failure.get());
    }

    // ------------------------------------------------------------------ throws

    @Test void aThrowIsCutDownToTheSpeedTheServerAllowsAndKeepsItsDirection() {
        assertEquals(new Vector(0, 2, 0), Thrown.capped(new Vector(0, 2, 0), 3));
        var fast = Thrown.capped(new Vector(6, 8, 0), 3);
        assertEquals(3, fast.length(), 1e-9);
        assertEquals(1.8, fast.getX(), 1e-9); assertEquals(2.4, fast.getY(), 1e-9);
        assertEquals(3, Thrown.capped(new Vector(0, -40, 0), 3).length(), 1e-9, "down is a speed like any other");
        assertNull(Thrown.capped(new Vector(Double.NaN, 0, 0), 3));
        assertNull(Thrown.capped(new Vector(Double.POSITIVE_INFINITY, 0, 0), 3));
        var given = new Vector(1, 1, 1);
        assertNotSame(given, Thrown.capped(given, 3), "what the caller holds is left alone");
    }

    @Test void aPlayerIsThrownNoFasterThanMotionMaxSpeedAndIsMarkedUntilTheyAreDownAgain() {
        var id = UUID.randomUUID(); var thrown = player(id);
        assertEquals(3.0, RuntimeSettings.get().motionMaxSpeed(), "three blocks a tick unless a server says otherwise");
        ticks(5);
        var speed = Thrown.player(thrown, new Vector(0, 10, 0));
        assertEquals(new Vector(0, 3, 0), speed);
        assertEquals(List.of(new Vector(0, 3, 0)), set);
        int flight = Motion.flight(3);
        assertTrue(flight > 0);
        ticks(40 + flight);
        assertTrue(Moved.lately(id), "while in the air, and for two seconds after");
        ticks(1);
        assertFalse(Moved.lately(id));
        var settings = new YamlConfiguration(); settings.set("motion.max-speed", 0.5);
        RuntimeSettings.load(settings);
        assertEquals(0.5, Thrown.player(thrown, new Vector(4, 0, 3)).length(), 1e-9);
        assertNull(Thrown.player(thrown, new Vector(Double.NaN, 0, 0)));
        assertEquals(2, set.size());
    }

    @Test void aPlayerIsNotThrownAgainInTheSameTickOrTheNext() {
        var id = UUID.randomUUID(); var thrown = player(id); var other = player(UUID.randomUUID());
        ticks(1);
        assertTrue(Thrown.ready(thrown));
        assertNotNull(Thrown.player(thrown, new Vector(0, 1, 0)));
        assertFalse(Thrown.ready(thrown));
        assertNull(Thrown.player(thrown, new Vector(1, 0, 0)), "the same tick");
        assertNotNull(Thrown.player(other, new Vector(1, 0, 0)), "somebody else is somebody else");
        ticks(1);
        assertNull(Thrown.player(thrown, new Vector(1, 0, 0)), "the tick after");
        assertFalse(Thrown.entity(thrown, new Vector(1, 0, 0)), "by whatever way it is asked");
        ticks(1);
        assertTrue(Thrown.ready(thrown));
        assertTrue(Thrown.entity(thrown, new Vector(1, 0, 0)));
        assertEquals(3, set.size(), "two throws of the one, one of the other");
        ticks(1);
        assertNull(Thrown.player(thrown, new Vector(1, 0, 0)), "and the rule starts over with every throw");
    }

    @Test void aThrowIsKnownOfForAFewTicksSoThatItIsNotTakenForAJump() {
        var thrown = player(UUID.randomUUID()); var other = player(UUID.randomUUID());
        ticks(3);
        assertFalse(Thrown.lately(thrown, 8), "never thrown");
        assertNotNull(Thrown.player(thrown, new Vector(0, 1, 0)));
        assertTrue(Thrown.lately(thrown, 8), "in the tick of the throw");
        assertFalse(Thrown.lately(other, 8));
        ticks(8);
        assertTrue(Thrown.lately(thrown, 8), "eight ticks on");
        ticks(1);
        assertFalse(Thrown.lately(thrown, 8), "after that a jump is a jump");
    }

    @Test void whatIsNoPlayerIsThrownAsAsked() {
        var velocities = new ArrayList<Vector>();
        var cow = (Cow) Proxy.newProxyInstance(Cow.class.getClassLoader(), new Class<?>[]{Cow.class}, (self, method, args) -> {
            if (method.getName().equals("setVelocity")) { velocities.add((Vector) args[0]); return null; }
            throw new AssertionError("Unexpected API call: " + method.getName());
        });
        ticks(1);
        assertTrue(Thrown.entity(cow, new Vector(0, 9, 0)));
        assertTrue(Thrown.entity(cow, new Vector(0, 9, 0)));
        assertEquals(List.of(new Vector(0, 9, 0), new Vector(0, 9, 0)), velocities, "an anticheat watches players, and a creature's speed is the game's to limit");
    }
}
