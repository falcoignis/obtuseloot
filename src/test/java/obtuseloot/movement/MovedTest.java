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
    /** What the server takes a message there and back to need, in milliseconds. */
    private int ping;

    @BeforeEach void setUp() { previous = RuntimeSettings.get(); RuntimeSettings.load(new YamlConfiguration()); Moved.forget(); }
    @AfterEach void tearDown() throws Exception {
        Moved.forget();
        var field = RuntimeSettings.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, previous);
    }

    private Player player(UUID id) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (self, method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "setVelocity" -> { set.add(((Vector) args[0]).clone()); yield null; }
            case "getPing" -> ping;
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

    /** A jump of the player's own takes them this far up in its first tick; a throw's first step is the speed it was sent with. */
    private static final double JUMP = 0.42;
    /** The jump the server sees is the first step of a throw of that speed. */
    private static boolean lifted(Player player, double step) { return Thrown.lifted(player, step, JUMP); }

    @Test void theFirstJumpRightAfterASpeedUpwardWasSentIsThatSpeedAndIsTakenForItOnce() {
        var thrown = player(UUID.randomUUID()); var other = player(UUID.randomUUID());
        ticks(3);
        assertFalse(lifted(thrown, 1), "never sent anything");
        Thrown.sent(thrown, 1);
        assertFalse(lifted(other, 1), "somebody else is somebody else");
        ticks(3);
        assertTrue(lifted(thrown, 1), "their game said it stood and then that it rose, before the speed can have reached it and been answered");
        assertFalse(lifted(thrown, 1), "once: the next jump is a jump");
        // Any speed with a way up in it, whoever set it: the knock of a blow lifts a player as a throw does.
        ticks(2);
        Thrown.sent(other, 0.36);
        ticks(4);
        assertTrue(lifted(other, 0.36), "four ticks are allowed a connection that answers at once");
    }

    @Test void aJumpAfterTheyCanHaveComeDownAgainIsAJump() {
        var thrown = player(UUID.randomUUID());
        ticks(3);
        // Mostly the server sees no jump for a speed it sent: it has the player in the air from the tick it moved them by it.
        // They rise, come down, and jump: that one is theirs, however soon after the landing.
        Thrown.sent(thrown, 0.89);
        ticks(5);
        assertFalse(lifted(thrown, JUMP), "five ticks on, with a connection that answers at once, the speed has long reached them");
        Thrown.sent(thrown, 0.89);
        ticks(25);
        assertFalse(lifted(thrown, JUMP), "back on the ground after a throw of five blocks and jumping at once");
        assertFalse(lifted(thrown, JUMP));
    }

    @Test void aJumpOfTheirOwnIsToldByItsFirstStepEvenRightAfterASpeedWasSent() {
        var hurt = player(UUID.randomUUID()); var boosted = player(UUID.randomUUID());
        ticks(3);
        // Hurt on the way up from a jump: the server sends what speed they have, a little of it still upward. Their game is
        // in the air and leaves no ground by it. On a slow connection they are down and jump again within the time allowed.
        ping = 400;
        Thrown.sent(hurt, 0.08);
        ticks(9);
        assertFalse(lifted(hurt, JUMP), "a first step of exactly a jump's, after a speed that was plainly another, is a jump");
        assertFalse(lifted(hurt, 0.08), "and with it the speed is done with: they were in the air when it came");
        // Where the step tells nothing, it is the speed: under a low roof a jump and a throw both end at the roof.
        Thrown.sent(hurt, 0.9);
        ticks(2);
        assertTrue(lifted(hurt, 0.2), "a step that is neither's");
        Thrown.sent(hurt, 0.9);
        ticks(2);
        assertTrue(lifted(hurt, 0.9), "the throw's own");
        // A speed as large as a jump cannot be told from one.
        Thrown.sent(hurt, 0.43);
        ticks(2);
        assertTrue(lifted(hurt, JUMP));
        // The game's own measure of a jump, not a fixed one: with a jump boost a jump's first step is larger.
        ping = 0;
        Thrown.sent(boosted, 0.36);
        ticks(2);
        assertFalse(Thrown.lifted(boosted, 0.52, 0.52), "their jump");
        Thrown.sent(boosted, 0.36);
        ticks(2);
        assertTrue(Thrown.lifted(boosted, 0.42, 0.52), "no jump of theirs is that small");
    }

    @Test void aSlowConnectionIsGivenAsLongAsAMessageNeedsThereAndBackAndNeverMoreThanTwoSeconds() {
        var slow = player(UUID.randomUUID());
        ticks(3);
        // 400 ms there and back are eight ticks; a quarter more and four ticks over are allowed.
        ping = 400;
        Thrown.sent(slow, 1);
        ticks(14);
        assertTrue(lifted(slow, 1));
        Thrown.sent(slow, 1);
        ticks(15);
        assertFalse(lifted(slow, 1), "and no longer");
        ping = 5000;
        Thrown.sent(slow, 1);
        ticks(40);
        assertTrue(lifted(slow, 1), "two seconds");
        Thrown.sent(slow, 1);
        ticks(41);
        assertFalse(lifted(slow, 1), "and never more");
        // A connection the server has measured nothing of yet, or wrongly.
        ping = -1;
        Thrown.sent(slow, 1);
        ticks(4);
        assertTrue(lifted(slow, 1));
    }

    @Test void aSpeedThatLiftsNobodyAndAThrowThatIsNeverSentAreFollowedByNoJumpToMistake() {
        var slid = player(UUID.randomUUID()); var slammed = player(UUID.randomUUID()); var refused = player(UUID.randomUUID());
        ticks(3);
        // Along the ground, as a slide: the game's own pull on one who stands is all there is of up or down.
        Thrown.sent(slid, -0.0784);
        assertFalse(lifted(slid, 0.3), "a jump right after a slide is a jump");
        Thrown.sent(slammed, -2);
        assertFalse(lifted(slammed, 0.3), "and so is one after a dive");
        Thrown.sent(slid, 0);
        assertFalse(lifted(slid, 0.3));
        Thrown.sent(slid, Double.NaN);
        assertFalse(lifted(slid, 0.3), "nor a speed that is no number");
        // Set, and refused by somebody else before it was sent: the server tells nobody of a speed that is not let through.
        assertNotNull(Thrown.player(refused, new Vector(0, 1, 0)));
        ticks(1);
        assertFalse(lifted(refused, 1), "the next jump is the player's own");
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

    @Test void whereHoneyIsUnderThemBothFirstStepsAreAJumps() {
        Player sticky = player(UUID.randomUUID());
        Thrown.sent(sticky, 0.9);
        assertFalse(Thrown.lifted(sticky, 0.21, 0.42, 0.21), "off the honey, half a jump");
        Thrown.sent(sticky, 0.9);
        assertFalse(Thrown.lifted(sticky, 0.42, 0.42, 0.21), "off the block beside it, a whole one");
        Thrown.sent(sticky, 0.9);
        assertTrue(Thrown.lifted(sticky, 0.3, 0.42, 0.21), "neither");
        // A speed as large as one of them tells nothing for that one, and is still told from the other.
        Thrown.sent(sticky, 0.21);
        assertTrue(Thrown.lifted(sticky, 0.21, 0.42, 0.21));
        Thrown.sent(sticky, 0.21);
        assertFalse(Thrown.lifted(sticky, 0.42, 0.42, 0.21));
    }

    @Test void whatIsSentAfterAPlayersBlowIsTheKnockUnlessSomebodyChangedTheSpeedAskedAbout() {
        var before = new org.bukkit.util.Vector(0, -0.0784, 0);
        var knocked = new org.bukkit.util.Vector(0.2, 0.4, 0.1);
        // No blow by a player: what is asked about is what is sent, whoever changed it.
        assertEquals(0.9, Thrown.rise(null, new org.bukkit.util.Vector(0, 0.9, 0), new org.bukkit.util.Vector(0, 0.9, 0)), 1e-9);
        assertEquals(0, Thrown.rise(null, new org.bukkit.util.Vector(0, 0, 0), knocked), 1e-9);
        // A blow by a player, and nobody changed the speed from before it: the knock goes out.
        assertEquals(0.4, Thrown.rise(before, before.clone(), knocked), 1e-9);
        // Somebody changed it, at whatever point among those asked: the changed one goes out.
        assertEquals(0, Thrown.rise(before, new org.bukkit.util.Vector(0.2, 0, 0.1), knocked), 1e-9);
        assertEquals(0.6, Thrown.rise(before, new org.bukkit.util.Vector(0, 0.6, 0), knocked), 1e-9);
    }
}
