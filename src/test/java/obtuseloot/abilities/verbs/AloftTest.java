package obtuseloot.abilities.verbs;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A glide without wings and landings that throw back up, with a server that only writes down what it is asked. */
class AloftTest {
    /** A player of whom nothing is there but what {@link Aloft} asks. */
    private static final class Body {
        boolean online = true, dead, gliding, riding, sleeping, flying, swimming, sneaking, grounded;
        GameMode mode = GameMode.SURVIVAL;
        final UUID id = UUID.randomUUID();
        final Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "isOnline" -> online;
            case "isDead" -> dead;
            case "isGliding" -> gliding;
            case "isInsideVehicle" -> riding;
            case "isSleeping" -> sleeping;
            case "isFlying" -> flying;
            case "isSwimming" -> swimming;
            case "isSneaking" -> sneaking;
            case "getGameMode" -> mode;
            case "getLocation" -> new Location(null, 0, 64, 0);
            case "getHeight" -> 1.8;
            case "hashCode" -> id.hashCode();
            case "equals" -> proxy == args[0];
            case "toString" -> "Body";
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }
    private static final class Air implements Aloft.Server {
        final List<String> did = new ArrayList<>();
        final Map<Player, Body> bodies = new HashMap<>();
        final Aloft aloft = new Aloft(this);
        int sparks;
        Body body() { var body = new Body(); bodies.put(body.player, body); return body; }
        void ticks(int many) { for (int tick = 0; tick < many; tick++) aloft.tick(); }
        List<String> done() { var done = List.copyOf(did); did.clear(); return done; }
        @Override public void cue(Player source, Location at, Aloft.Cue cue, double tall) { did.add("cue " + cue); }
        @Override public void spark(Player source, Location at) { sparks++; }
        @Override public boolean grounded(Player player) { return bodies.get(player).grounded; }
        @Override public void spread(Player player) { bodies.get(player).gliding = true; did.add("spread"); }
        @Override public void toss(Player player, double speed, double spared) { did.add("toss " + Math.round(speed * 1000) + " spared " + Math.round(spared * 10)); }
        @Override public void spare(Player player, double fall) { did.add("spare " + Math.round(fall)); }
        @Override public void moved(Player player, int ticks) { did.add("moved " + ticks); }
        @Override public void cushion(Player player) { did.add("cushion"); }
    }

    @Test void aGlideBeginsInTheAirOrAtAJumpAndNeverFromStandingOnTheGround() {
        var air = new Air();
        var body = air.body();
        body.grounded = true;
        assertFalse(air.aloft.mayGlide(body.player, false), "standing: nothing to glide from");
        assertTrue(air.aloft.mayGlide(body.player, true), "at a jump the server still has them on the ground they are leaving");
        body.grounded = false;
        assertTrue(air.aloft.mayGlide(body.player, false));
        // Every state that has its own way of moving, and those in which there is nobody to move.
        body.gliding = true; assertFalse(air.aloft.mayGlide(body.player, false), "on wings already"); body.gliding = false;
        body.riding = true; assertFalse(air.aloft.mayGlide(body.player, false)); body.riding = false;
        body.flying = true; assertFalse(air.aloft.mayGlide(body.player, false)); body.flying = false;
        body.swimming = true; assertFalse(air.aloft.mayGlide(body.player, false)); body.swimming = false;
        body.sleeping = true; assertFalse(air.aloft.mayGlide(body.player, false)); body.sleeping = false;
        body.mode = GameMode.SPECTATOR; assertFalse(air.aloft.mayGlide(body.player, false)); body.mode = GameMode.SURVIVAL;
        body.dead = true; assertFalse(air.aloft.mayGlide(body.player, false)); body.dead = false;
        air.aloft.glide(body.player, 100);
        assertFalse(air.aloft.mayGlide(body.player, false), "one glide at a time");
    }

    @Test void aGlideIsKeptUpInTheAirUntilItsTimeIsUpAndWhoeverIsStillUpThenComesDownUnhurt() {
        var air = new Air();
        var body = air.body();
        air.aloft.glide(body.player, 40);
        assertEquals(List.of("moved 100", "spread", "cue SPREAD"), air.done(), "marked for the glide and the way down, begun, shown");
        assertTrue(body.gliding);
        for (int tick = 0; tick < 39; tick++) {
            air.aloft.tick();
            assertTrue(air.aloft.keeps(body.player), "the game may not fold it at tick " + tick);
        }
        assertEquals(List.of(), air.done());
        assertTrue(air.sparks >= 15, "a trail while it lasts");
        air.aloft.tick();
        assertFalse(air.aloft.keeps(body.player), "its time is up: the game is let fold it");
        assertFalse(air.aloft.gliding(body.player));
        assertEquals(List.of("spare 512", "cue FOLDED"), air.done(), "let go of in the air: the way down does not hurt");
        // The glide itself is the game's to end, which it does for whoever has no wings.
        assertTrue(body.gliding);
    }

    @Test void aGlideEndsOnTheGroundAndALandingIsNoFallToSpare() {
        var air = new Air();
        var body = air.body();
        air.aloft.glide(body.player, 400);
        air.ticks(20);
        air.done();
        body.grounded = true;
        assertFalse(air.aloft.keeps(body.player), "on the ground the game may fold it at once");
        air.aloft.tick();
        assertFalse(air.aloft.gliding(body.player));
        assertEquals(List.of("cue FOLDED"), air.done());
    }

    @Test void atAJumpTheGroundTheServerStillKnowsOfDoesNotEndTheGlideBeforeTheBodyHasLeftIt() {
        var air = new Air();
        var body = air.body();
        body.grounded = true;
        air.aloft.glide(body.player, 400);
        for (int tick = 1; tick < Aloft.LIFT_OFF; tick++) {
            assertTrue(air.aloft.keeps(body.player), "kept at tick " + tick);
            air.aloft.tick();
            assertTrue(air.aloft.gliding(body.player));
        }
        body.grounded = false;
        air.ticks(30);
        assertTrue(air.aloft.gliding(body.player) && air.aloft.keeps(body.player), "they left the ground in time");
        // One who never left it: the glide is over once the lift-off is.
        var stays = air.body();
        stays.grounded = true;
        air.aloft.glide(stays.player, 400);
        air.ticks(Aloft.LIFT_OFF);
        assertFalse(air.aloft.gliding(stays.player));
        assertFalse(air.done().contains("spare 512"), "nobody on the ground is spared a fall");
    }

    @Test void aGlideSomethingElseFoldedOrThatMetAnotherWayOfMovingIsOverAndStillSparesTheFall() {
        var air = new Air();
        var folded = air.body();
        air.aloft.glide(folded.player, 400);
        air.ticks(10);
        air.done();
        folded.gliding = false;
        air.aloft.tick();
        assertFalse(air.aloft.gliding(folded.player));
        assertEquals(List.of("spare 512", "cue FOLDED"), air.done());

        var mounted = air.body();
        air.aloft.glide(mounted.player, 400);
        air.ticks(10);
        air.done();
        mounted.riding = true;
        air.aloft.tick();
        assertFalse(air.aloft.gliding(mounted.player));

        var flies = air.body();
        air.aloft.glide(flies.player, 400);
        air.ticks(2);
        flies.flying = true;
        air.aloft.tick();
        assertFalse(air.aloft.gliding(flies.player));
    }

    @Test void whoeverLeavesOrDiesGlidesNoLongerAndNothingIsShownForThem() {
        var air = new Air();
        var left = air.body();
        var died = air.body();
        var moved = air.body();
        for (var body : List.of(left, died, moved)) { air.aloft.glide(body.player, 400); air.aloft.spring(body.player, 3); }
        air.ticks(10);
        air.done();
        left.online = false;
        died.dead = true;
        air.aloft.gone(moved.player);
        air.aloft.tick();
        for (var body : List.of(left, died, moved)) {
            assertFalse(air.aloft.gliding(body.player));
            assertFalse(air.aloft.keeps(body.player));
        }
        assertEquals(List.of(), air.done());
        assertEquals(0, air.aloft.sprung(moved.player));
        assertFalse(air.aloft.lands(left.player, 10), "nobody who is gone is thrown");
        assertFalse(air.aloft.lands(died.player, 10));
        air.aloft.stop();
        assertEquals(0, air.aloft.sprung(died.player));
    }

    @Test void whenThePluginStopsWhoeverGlidesInTheAirIsHandedToTheGamesOwnSlowFall() {
        var air = new Air();
        var up = air.body();
        var down = air.body();
        var left = air.body();
        for (var body : List.of(up, down, left)) air.aloft.glide(body.player, 400);
        air.ticks(3);
        air.done();
        down.grounded = true;
        left.online = false;
        air.aloft.stop();
        assertEquals(List.of("cushion"), air.done(), "the one in the air, and nobody else");
        for (var body : List.of(up, down, left)) assertFalse(air.aloft.keeps(body.player));
    }

    @Test void aSpringThrowsItsHolderBackUpByAShareOfTheFallAndTheLastThrowComesDownUnhurt() {
        var air = new Air();
        var body = air.body();
        assertFalse(air.aloft.lands(body.player, 10), "no spring: the fall is the game's");
        air.aloft.spring(body.player, 2);
        assertEquals(List.of("cue COILED"), air.done());
        assertEquals(2, air.aloft.sprung(body.player));

        assertTrue(air.aloft.lands(body.player, 10));
        assertEquals(List.of("toss " + Math.round(Motion.rise(6) * 1000) + " spared 0", "cue SPRUNG"), air.done(), "six tenths of ten blocks; the next landing is the spring's own");
        assertEquals(1, air.aloft.sprung(body.player));

        assertTrue(air.aloft.lands(body.player, 6));
        assertEquals(List.of("toss " + Math.round(Motion.rise(3.6) * 1000) + " spared 66", "cue SPRUNG"), air.done(), "the last: what goes up 3.6 blocks comes down unhurt");
        assertEquals(0, air.aloft.sprung(body.player));
        assertFalse(air.aloft.lands(body.player, 10), "spent");
    }

    @Test void noSpringThrowsHigherThanItsMostAndOneNewlySetReplacesTheOld() {
        var air = new Air();
        var body = air.body();
        air.aloft.spring(body.player, 5);
        assertTrue(air.aloft.lands(body.player, 200));
        assertEquals("toss " + Math.round(Motion.rise(Aloft.HIGHEST) * 1000) + " spared 0", air.done().get(1));
        air.aloft.spring(body.player, 1);
        assertEquals(1, air.aloft.sprung(body.player));
        air.aloft.spring(body.player, 0);
        assertEquals(1, air.aloft.sprung(body.player), "a spring of no landings is none");
    }

    @Test void whoeverCrouchesStaysDownUnhurtAndTheSpringIsSpentWhole() {
        var air = new Air();
        var body = air.body();
        air.aloft.spring(body.player, 3);
        air.done();
        body.sneaking = true;
        assertTrue(air.aloft.lands(body.player, 30), "unhurt");
        assertEquals(List.of("cue SETTLED"), air.done(), "and not thrown");
        assertEquals(0, air.aloft.sprung(body.player));
    }

    @Test void aSpringWaitsAMinuteForALandingAndOneInTheAirIsNotLetRunOut() {
        var air = new Air();
        var waits = air.body();
        air.aloft.spring(waits.player, 3);
        air.ticks((int) Aloft.WAITS);
        assertEquals(3, air.aloft.sprung(waits.player));
        air.ticks(1);
        assertEquals(0, air.aloft.sprung(waits.player));
        assertFalse(air.aloft.lands(waits.player, 10));

        var bounces = air.body();
        air.aloft.spring(bounces.player, 3);
        air.ticks((int) Aloft.WAITS - 5);
        assertTrue(air.aloft.lands(bounces.player, 20));
        air.ticks(100);
        assertEquals(2, air.aloft.sprung(bounces.player), "thrown twelve blocks up five ticks before the minute was over: it is there when they come down");
        assertTrue(air.aloft.lands(bounces.player, 12));
    }
}
