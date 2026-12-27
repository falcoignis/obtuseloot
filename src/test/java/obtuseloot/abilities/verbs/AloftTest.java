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
        boolean online = true, dead, gliding, riding, sleeping, flying, swimming, sneaking, grounded, caught, away;
        /** How far they have fallen so far, as the game counts it. */
        double fallen;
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
        @Override public boolean caught(Player player) { return bodies.get(player).caught; }
        @Override public void spread(Player player) { bodies.get(player).gliding = true; did.add("spread"); }
        @Override public void toss(Player player, double speed, double spared) { did.add("toss " + Math.round(speed * 1000) + " spared " + Math.round(spared * 10)); }
        @Override public void spare(Player player, double fall) { did.add("spare " + Math.round(fall)); }
        @Override public void moved(Player player, int ticks) { did.add("moved " + ticks); }
        @Override public boolean away(Player player) { return bodies.get(player).away; }
        @Override public boolean down(Player player) { var body = bodies.get(player); return body.grounded && body.fallen == 0; }
        @Override public void owe(Player player, double fall, long ticks) { did.add("owe " + Math.round(fall) + " for " + ticks); }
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
        // In water, in lava, on a ladder: the game glides nobody there, whatever they stand on or leave.
        body.caught = true; assertFalse(air.aloft.mayGlide(body.player, false)); assertFalse(air.aloft.mayGlide(body.player, true), "nor at a jump"); body.caught = false;
        air.aloft.glide(body.player, 100);
        assertFalse(air.aloft.mayGlide(body.player, false), "one glide at a time");
    }

    @Test void aGlideIsKeptUpInTheAirUntilItsTimeIsUpAndWhoeverIsStillUpThenComesDownUnhurt() {
        var air = new Air();
        var body = air.body();
        air.aloft.glide(body.player, 40);
        assertEquals(List.of("moved 60", "spread", "cue SPREAD"), air.done(), "marked a little ahead, begun, shown");
        assertTrue(body.gliding);
        for (int tick = 0; tick < 39; tick++) {
            air.aloft.tick();
            assertTrue(air.aloft.keeps(body.player), "the game may not fold it at tick " + tick);
        }
        assertEquals(List.of("moved 60"), air.done(), "marked again after a second");
        assertTrue(air.sparks >= 15, "a trail while it lasts");
        air.aloft.tick();
        assertFalse(air.aloft.keeps(body.player), "its time is up: the game is let fold it");
        assertFalse(air.aloft.gliding(body.player));
        assertEquals(List.of("moved 60", "spare 512", "cue FOLDED"), air.done(), "let go of in the air: the way down is marked and does not hurt");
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
        assertEquals(List.of("moved 60", "cue FOLDED"), air.done());
    }

    @Test void aGlideIsMarkedAsItGoesAndNotForItsWholeDialAtOnce() {
        var air = new Air();
        var body = air.body();
        air.aloft.glide(body.player, 400);
        air.ticks(100);
        assertEquals(6, air.done().stream().filter("moved 60"::equals).count(), "at the start and once a second");
        // It ends early: one more mark for the way down, and then none.
        body.grounded = true;
        air.ticks(1);
        assertEquals(List.of("moved 60", "cue FOLDED"), air.done());
        air.ticks(200);
        assertEquals(List.of(), air.done(), "nothing is marked for a glide that is over");
    }

    @Test void aGlideThatReachesWaterOrALadderIsOverAndTheWayDownBeyondItIsSpared() {
        var air = new Air();
        var body = air.body();
        air.aloft.glide(body.player, 400);
        air.ticks(2);
        air.done();
        body.caught = true;
        assertFalse(air.aloft.keeps(body.player), "the game may fold it at once, even before the lift-off is over");
        air.aloft.tick();
        assertFalse(air.aloft.gliding(body.player));
        assertEquals(List.of("moved 60", "spare 512", "cue FOLDED"), air.done(), "a waterfall high up is not the ground: what lies beyond it is a fall they were let go into");
        // The fall beyond it is the server's to spare from here on, in water or out of it: nothing of it is kept here.
        air.ticks(5);
        air.aloft.left(body.player, null);
        assertEquals(List.of(), air.done());
        air.aloft.left(body.player, new Aloft.Spared(512, 395));
        assertEquals(List.of("owe 512 for 395"), air.done(), "what whoever calls says was spared is kept as they say it");

        // On the ground under the water, or anywhere else, it is over for good.
        var waded = air.body();
        air.aloft.glide(waded.player, 400);
        air.ticks(10);
        waded.caught = true;
        air.ticks(2);
        waded.grounded = true;
        air.ticks(1);
        waded.caught = false; waded.grounded = false;
        assertEquals(List.of("moved 60", "spread", "cue SPREAD", "moved 60", "spare 512", "cue FOLDED"), air.done(), "nothing more once they stood");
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
        assertEquals(List.of("moved 60", "spare 512", "cue FOLDED"), air.done());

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
        air.aloft.stop(Map.of());
        assertEquals(0, air.aloft.sprung(died.player));
    }

    @Test void whenThePluginStopsWhatFallWasToBeSparedIsKeptWithWhoeverHasItBeforeThem() {
        var air = new Air();
        var up = air.body();
        var down = air.body();
        var left = air.body();
        var wet = air.body();
        for (var body : List.of(up, down, left, wet)) air.aloft.glide(body.player, 400);
        air.ticks(3);
        down.grounded = true;
        left.online = false;
        wet.caught = true;
        // Let go of by a glide a while ago, thrown by something else, the same but back on the ground, and one a spring waits for.
        var falling = air.body();
        var thrown = air.body();
        var stood = air.body();
        stood.grounded = true;
        var coiled = air.body();
        air.aloft.spring(coiled.player, 2);
        air.done();
        var spared = new java.util.LinkedHashMap<Player, Aloft.Spared>();
        spared.put(falling.player, new Aloft.Spared(512, 120));
        spared.put(thrown.player, new Aloft.Spared(9, 380));
        spared.put(stood.player, new Aloft.Spared(9, 380));
        // Whoever glides is let go of now, whatever else was spared them before.
        spared.put(up.player, new Aloft.Spared(9, 50));
        air.aloft.stop(spared);
        var kept = new ArrayList<>(air.done());
        kept.sort(null);
        assertEquals(List.of("owe 512 for 120", "owe 512 for 400", "owe 512 for 400", "owe 512 for 400", "owe 9 for 380"), kept,
                "any fall, for as long as one is spared from its beginning, for whoever glides, in water or not, and whoever a spring waits for; "
                        + "what was left of theirs for one let go of earlier and one thrown; nothing for those on the ground and one gone");
        for (var body : List.of(up, down, left, wet)) assertFalse(air.aloft.keeps(body.player));
        assertEquals(0, air.aloft.sprung(coiled.player));
        air.aloft.stop(Map.of());
        assertEquals(List.of(), air.done(), "and nothing is left to do it twice");
    }

    @Test void whoeverLeavesTheServerWithASparedFallBeforeThemHasItKeptForTheirReturn() {
        var air = new Air();
        var glides = air.body();
        air.aloft.glide(glides.player, 400);
        air.ticks(10);
        air.done();
        air.aloft.left(glides.player, null);
        assertEquals(List.of("owe 512 for 400"), air.done(), "they come back into the air with no glide, as if let go of now");
        assertFalse(air.aloft.gliding(glides.player));

        // Thrown up by a spring that still waits: the same as after a glide.
        var bouncing = air.body();
        air.aloft.spring(bouncing.player, 3);
        assertTrue(air.aloft.lands(bouncing.player, 10));
        air.done();
        air.aloft.left(bouncing.player, null);
        assertEquals(List.of("owe 512 for 400"), air.done());
        assertEquals(0, air.aloft.sprung(bouncing.player));
        // With a fall spared by whoever calls: so many blocks for so long and no more. Nothing is measured here; a longer
        // fall is paid when they are back as it would have been had they stayed.
        var pushed = air.body();
        air.aloft.left(pushed.player, new Aloft.Spared(9, 250));
        assertEquals(List.of("owe 9 for 250"), air.done());
        var late = air.body();
        air.aloft.left(late.player, new Aloft.Spared(9, 0));
        assertEquals(List.of(), air.done(), "what has run out is not kept");
        // Never more than any fall is.
        var far = air.body();
        air.aloft.left(far.player, new Aloft.Spared(4000, 100));
        assertEquals(List.of("owe 512 for 100"), air.done());
        // Whoever flies as the game lets them has no fall before them.
        var flier = air.body();
        flier.flying = true;
        air.aloft.left(flier.player, new Aloft.Spared(512, 100));
        assertEquals(List.of(), air.done());

        // In the last blocks of a fall the server takes them for standing, from a step it tried for them. With a fall
        // behind them they are not down, and it is kept.
        var nearly = air.body();
        nearly.grounded = true;
        nearly.fallen = 30;
        air.aloft.left(nearly.player, new Aloft.Spared(512, 100));
        assertEquals(List.of("owe 512 for 100"), air.done());

        // On the ground with a spring, at the start of a glide, with nothing at all, or dead: nothing.
        var coiled = air.body();
        coiled.grounded = true;
        air.aloft.spring(coiled.player, 3);
        air.done();
        air.aloft.left(coiled.player, null);
        var stands = air.body();
        stands.grounded = true;
        air.aloft.glide(stands.player, 400);
        air.done();
        air.aloft.left(stands.player, new Aloft.Spared(512, 100));
        air.aloft.left(air.body().player, null);
        var died = air.body();
        air.aloft.glide(died.player, 400);
        air.done();
        died.dead = true;
        air.aloft.left(died.player, new Aloft.Spared(512, 100));
        assertEquals(List.of(), air.done());
        // A death or another world only ends it.
        var moved = air.body();
        air.aloft.glide(moved.player, 400);
        air.done();
        air.aloft.gone(moved.player);
        assertEquals(List.of(), air.done());
    }

    @Test void aSpringsMinuteDoesNotRunWhileItsHolderLooksFromElsewhere() {
        var air = new Air();
        var body = air.body();
        air.aloft.spring(body.player, 2);
        body.away = true;
        air.ticks(1300);
        assertEquals(2, air.aloft.sprung(body.player), "more than a minute on, and they could land nowhere in it");
        body.away = false;
        air.ticks(1100);
        assertEquals(2, air.aloft.sprung(body.player), "back in the fall they left, with what was left of the minute");
        air.ticks(120);
        assertEquals(0, air.aloft.sprung(body.player), "and then it runs out as any does");
        // One that has run out is not brought back by looking away.
        var late = air.body();
        air.aloft.spring(late.player, 1);
        air.ticks(1201);
        late.away = true;
        air.ticks(5);
        assertEquals(0, air.aloft.sprung(late.player));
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
