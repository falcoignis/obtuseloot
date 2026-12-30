package obtuseloot.abilities.verbs;

import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Round 24. A ghost of the holder's way, the land as a model and the images of lost blocks, with a server that only writes down what it is asked. */
class ImagesTest {
    @SuppressWarnings("unchecked") private static <T> T fake(Class<T> type, String name, Map<String, java.util.function.Function<Object[], Object>> answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            case "toString" -> name;
            default -> {
                var answer = answers.get(method.getName());
                if (answer == null) throw new UnsupportedOperationException(name + "." + method.getName());
                yield answer.apply(args);
            }
        });
    }
    private static World world(String name) { var id = UUID.randomUUID(); return fake(World.class, name, Map.of("getUID", args -> id)); }
    private static BlockData look(String name) { return fake(BlockData.class, name, Map.of()); }

    private static final class Body {
        World world; double x, y = 64, z, eyes = 1.6; float yaw; boolean online = true, dead;
        final UUID id = UUID.randomUUID();
        final Player player = fake(Player.class, "Body", Map.of("getUniqueId", args -> id, "isOnline", args -> online, "isDead", args -> dead, "getHeight", args -> 1.8,
                "getWorld", args -> world, "getLocation", args -> new Location(world, x, y, z, yaw, 0), "getEyeLocation", args -> new Location(world, x, y + eyes, z, yaw, 0)));
        Body(World world) { this.world = world; }
        void at(double x, double z) { this.x = x; this.z = z; }
    }
    /** Something shown: where, how it is shaped now, and who sees it. */
    private static final class Shown {
        final String what; final Entity entity; Location at; Images.Box box; double[] figure; boolean there = true;
        final Set<Player> seen = new LinkedHashSet<>();
        Shown(String what, Location at) { this.what = what; this.at = at; this.entity = fake(Entity.class, what, Map.of("isValid", args -> there)); }
    }
    private static final class Small implements Images.Server {
        final World world = world("world");
        final List<Player> online = new ArrayList<>(), near = new ArrayList<>();
        final Set<Player> retraces = new HashSet<>(), away = new HashSet<>();
        final Set<Location> filled = new HashSet<>();
        final List<String> did = new ArrayList<>();
        final List<Shown> shown = new ArrayList<>();
        Images.Top[][] land; boolean refuses, asleep;
        int wisps, placed;
        final Images images = Images.start(this);
        Body body() { var body = new Body(world); online.add(body.player); near.add(body.player); return body; }
        void ticks(int many) { for (int tick = 0; tick < many; tick++) images.tick(); }
        List<Shown> there() { return shown.stream().filter(one -> one.there).toList(); }
        long cues(Images.Cue cue) { return did.stream().filter(("cue " + cue)::equals).count(); }
        private Shown of(Entity entity) { return shown.stream().filter(one -> one.entity == entity).findFirst().orElseThrow(); }
        private Entity made(String what, Location at, Images.Box box) {
            if (refuses) return null;
            var made = new Shown(what, at); made.box = box; shown.add(made);
            return made.entity;
        }
        @Override public void cue(Player source, Location at, Images.Cue cue, double tall) { did.add("cue " + cue); }
        @Override public void wisp(Player viewer, Location at) { wisps++; }
        @Override public Collection<? extends Player> players() { return online; }
        @Override public Collection<Player> near(Player source, Location at) { return List.copyOf(near); }
        @Override public boolean retraces(Player player) { return retraces.contains(player); }
        @Override public boolean away(Player player) { return away.contains(player); }
        @Override public boolean open(Location at) { return !filled.contains(at); }
        @Override public boolean solid(BlockData look) { return !look.toString().startsWith("loose"); }
        @Override public boolean clear(Location at) { return !filled.contains(at.toBlockLocation()); }
        @Override public Entity ghost(Player of, Location eyes) { return made("ghost", eyes, null); }
        @Override public boolean glide(Entity ghost, Location eyes) { if (asleep || !of(ghost).there) return false; of(ghost).at = eyes; return true; }
        @Override public Images.Top[][] land(Location middle, int far) { return land; }
        @Override public Entity piece(Location at, BlockData look, Images.Box box) { return made("piece of " + look, at, box); }
        @Override public void shape(Entity piece, Images.Box box, int ticks) { of(piece).box = box; }
        @Override public Entity figure(Player of, Location at, double x, double y, double z, double size) { var made = made("figure", at, null); if (made != null) of(made).figure = new double[] {x, y, z}; return made; }
        @Override public void place(Entity figure, Player of, double x, double y, double z, double size, int ticks) { placed++; of(figure).figure = new double[] {x, y, z}; }
        @Override public void show(Player viewer, Entity thing) { assertTrue(of(thing).seen.add(viewer), "shown once"); }
        @Override public void hide(Player viewer, Entity thing) { assertTrue(of(thing).seen.remove(viewer), "hidden from who saw it"); }
        @Override public void remove(Entity thing) { of(thing).there = false; }
    }
    @AfterEach void nothingGoesOn() { if (Images.live() != null) Images.live().stop(); }

    private static final Thing SELF = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), 0, 64, 0);
    private static Sense.Act act(Verb verb, Body body, AbilityTrigger on, Sense.Reach reach, String... dials) {
        return verb.act(null, new Verb.Doing(body.player, on, SELF, body.player, reach), verb.skill().settled(List.of(dials)));
    }

    // ------------------------------------------------------------------ the ghost

    /** Walks that many blocks along x, half a block every four ticks. */
    private static void walk(Small small, Body body, int blocks) { for (int step = 0; step < blocks * 2; step++) { small.ticks(4); body.x += 0.5; } small.ticks(4); }

    @Test void aGhostGoesTheHoldersLastWayAgainAtTheirPaceForTheirEyesAloneAndIsGone() {
        var small = new Small();
        var body = small.body();
        small.retraces.add(body.player);
        var ghost = new ImageVerbs.Ghost();
        assertEquals("sends a ghost of you over the way you went in the last 20 s, for your eyes alone", ghost.says(List.of("20"), true, false));
        assertEquals(60 + 5 * 20, ghost.ticks(List.of("20")));
        small.ticks(20);
        assertNull(act(ghost, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "20"), "nobody has gone anywhere yet");
        walk(small, body, 10);
        var act = act(ghost, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "20");
        assertNotNull(act);
        assertEquals(List.of(), small.shown, "nothing changes before the act is carried out");
        act.commit().run();
        assertTrue(small.images.haunted(body.player));
        assertNull(act(ghost, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "20"), "one at a time");
        var shown = small.shown.getFirst();
        assertEquals(Set.of(body.player), shown.seen);
        assertEquals(0, shown.at.getX(), 0.5, "it begins where they set out");
        assertEquals(65.6, shown.at.getY(), 1e-6, "at the height of their eyes");
        double last = shown.at.getX();
        int ticks = 0;
        while (small.images.haunted(body.player)) {
            small.ticks(4); ticks += 4;
            assertTrue(shown.at.getX() >= last && shown.at.getX() - last <= 0.5 + 1e-9, "step by step, as they went");
            last = shown.at.getX();
            assertTrue(ticks < 200);
        }
        assertEquals(10, last, 0.5, "it ends where they were when it was asked for");
        assertEquals(80, ticks, 8, "ten blocks took them eighty ticks, and it as long");
        assertFalse(shown.there);
        assertEquals(1, small.cues(Images.Cue.GHOST)); assertEquals(1, small.cues(Images.Cue.GHOST_OVER));
        assertTrue(small.wisps > 10);
    }

    @Test void onlyTheAskedForSecondsAreGoneOverAndNoTeleportNoOtherWorldAndNothingFarOff() {
        var small = new Small();
        var body = small.body();
        small.retraces.add(body.player);
        small.ticks(20);
        walk(small, body, 40);
        var way = small.images.way(body.player, 5);
        assertEquals(26, way.size(), "five seconds are twenty-five steps");
        assertEquals(40 - 12.5, way.getFirst().getX(), 0.6);
        assertTrue(small.images.way(body.player, 30).size() > 70);
        // Somebody who was taken elsewhere has just arrived.
        body.at(100, 0); small.ticks(4);
        assertEquals(List.of(), small.images.way(body.player, 30));
        walk(small, body, 5);
        assertEquals(100, small.images.way(body.player, 30).getFirst().getX(), 0.6);
        // A long way is gone over only from where it came within sight.
        for (int step = 0; step < 100; step++) { body.x += 2; small.ticks(4); }
        way = small.images.way(body.player, 30);
        assertTrue(way.getFirst().getX() >= body.x - 48 && way.getFirst().getX() <= body.x - 44, () -> "" + body.x);
        // Where their eyes were on an item's account is no part of the way.
        small.away.add(body.player); body.at(body.x + 10, 9); small.ticks(20); small.away.clear(); body.at(body.x - 10, 0); small.ticks(4);
        assertTrue(small.images.way(body.player, 30).stream().allMatch(then -> then.getZ() == 0));
        body.world = world("nether"); small.ticks(4);
        assertEquals(List.of(), small.images.way(body.player, 30));
    }

    @Test void standingStillAtEitherEndIsLeftOutAndNoWayIsKeptOfWhoCouldNotUseIt() {
        var small = new Small();
        var body = small.body(); var other = small.body();
        small.retraces.add(body.player);
        small.ticks(100);
        for (int step = 0; step < 20; step++) { small.ticks(4); body.x += 0.5; other.x += 0.5; }
        small.ticks(100);
        assertTrue(small.images.way(body.player, 30).size() <= 23, () -> "" + small.images.way(body.player, 30).size());
        assertEquals(List.of(), small.images.way(other.player, 30));
        small.retraces.clear(); small.ticks(20);
        assertEquals(List.of(), small.images.way(body.player, 30), "taken off: forgotten");
    }

    @Test void crouchingAndJumpingOnOneSpotAreNoWayAndALadderIs() {
        var small = new Small();
        var body = small.body();
        small.retraces.add(body.player);
        small.ticks(20);
        for (int time = 0; time < 12; time++) { body.eyes = 1.27; small.ticks(4); body.eyes = 1.6; small.ticks(4); }
        for (int time = 0; time < 12; time++) { body.y = 65.25; small.ticks(4); body.y = 64; small.ticks(4); }
        for (int time = 0; time < 12; time++) { body.x = 1.5; small.ticks(4); body.x = 0; small.ticks(4); }
        assertEquals(List.of(), small.images.way(body.player, 30), "up and down, and to and fro, is nowhere");
        for (int step = 0; step < 10; step++) { body.y += 0.5; small.ticks(4); }
        assertEquals(69 + 1.6, small.images.way(body.player, 30).getLast().getY(), 1e-9);
        // What is seen is where the eyes were: a crouch on the way is gone over as a crouch.
        for (int step = 0; step < 10; step++) { body.eyes = step == 5 ? 1.27 : 1.6; body.x += 0.5; small.ticks(4); }
        assertEquals(1, small.images.way(body.player, 30).stream().filter(then -> Math.abs(then.getY() - 70.27) < 1e-9).count());
    }

    @Test void aGhostEndsWithTheGroundUnderItWithItsHolderAndWithThePlugin() {
        for (String how : List.of("asleep", "taken", "ended", "gone", "stop", "refused")) {
            var small = new Small();
            var body = small.body();
            small.retraces.add(body.player);
            small.ticks(20);
            walk(small, body, 10);
            small.refuses = how.equals("refused");
            small.images.ghost(body.player, small.images.way(body.player, 20));
            if (small.refuses) { assertFalse(small.images.haunted(body.player)); assertEquals(0, small.cues(Images.Cue.GHOST), "nothing is told of what is not there"); continue; }
            small.ticks(8);
            switch (how) {
                case "asleep" -> { small.asleep = true; small.ticks(4); assertEquals(1, small.cues(Images.Cue.GHOST_OVER)); }
                case "taken" -> { small.shown.getFirst().there = false; small.ticks(4); }
                case "ended" -> { small.images.ended(body.player); assertEquals(List.of(), small.images.way(body.player, 30)); }
                case "gone" -> { body.online = false; small.images.gone(body.player); }
                default -> small.images.stop();
            }
            assertEquals(List.of(), small.there(), how);
            assertFalse(small.images.haunted(body.player), how);
        }
    }

    // ------------------------------------------------------------------ the model

    private static final int N = Images.CELLS;
    private static Images.Top[][] land(java.util.function.BiFunction<Integer, Integer, Images.Top> of) {
        var land = new Images.Top[N][N];
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) land[x][z] = of.apply(x, z);
        return land;
    }

    @Test void neighboursThatAreAlikeAreOnePieceAndEveryColumnIsCoveredOnceAtItsHeight() {
        BlockData grass = look("grass"), stone = look("stone");
        var flat = Images.model(land((x, z) -> new Images.Top(64, grass)), 32);
        assertEquals(1, flat.boxes().size());
        assertEquals(new Images.Box(-0.8, 0, -0.8, 1.6, flat.tall()[0][0], 1.6), flat.boxes().getFirst());
        var random = new java.util.Random(5);
        for (int round = 0; round < 20; round++) {
            var land = land((x, z) -> random.nextInt(9) == 0 ? null : new Images.Top(60 + random.nextInt(3), random.nextBoolean() ? grass : stone));
            var model = Images.model(land, 16);
            double cell = Images.WIDE / N;
            for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) {
                double midX = (x + 0.5) * cell - 0.8, midZ = (z + 0.5) * cell - 0.8;
                int over = 0;
                for (int piece = 0; piece < model.boxes().size(); piece++) {
                    var box = model.boxes().get(piece);
                    if (midX < box.x() || midX > box.x() + box.wide() || midZ < box.z() || midZ > box.z() + box.deep()) continue;
                    over++;
                    assertSame(land[x][z].look(), model.looks().get(piece));
                    assertEquals((land[x][z].y() - 60 + 2) * 0.05, box.tall(), 1e-9, "a block is a twentieth where thirty-two are the width");
                }
                assertEquals(land[x][z] == null ? 0 : 1, over);
            }
        }
        assertEquals(0, Images.model(land((x, z) -> null), 16).boxes().size());
    }

    @Test void heightsKeepTheirProportionUnlessTheModelWouldBeTallerThanItMay() {
        BlockData stone = look("stone");
        var hill = Images.model(land((x, z) -> new Images.Top(x == 3 && z == 3 ? 72 : 64, stone)), 32);
        assertEquals(8 * 0.025, hill.tall()[3][3] - hill.tall()[0][0], 1e-9, "eight blocks up are as long as eight blocks along");
        var tower = Images.model(land((x, z) -> new Images.Top(x == 3 && z == 3 ? 264 : 64, stone)), 16);
        assertEquals(Images.TALLEST, tower.tall()[3][3], 1e-9);
        assertTrue(tower.tall()[0][0] > 0);
    }

    @Test void theLandIsSetUpBeforeTheHolderOnAClickRisesIsSeenByWhoeverIsNearAndSinksAgain() {
        var small = new Small();
        var body = small.body(); var friend = small.body();
        small.near.remove(friend.player);
        BlockData grass = look("grass"), stone = look("stone");
        small.land = land((x, z) -> new Images.Top(64 + (x + z) % 2, (x + z) % 2 == 0 ? grass : stone));
        var model = new ImageVerbs.Model();
        assertEquals(Set.of(Sense.Reach.ASKED), model.skill().reaches());
        assertEquals("sets up the land within 32 blocks as a small model before you for 20 s", model.says(List.of("32", "20"), true, false));
        assertEquals(100 + 5 * 20, model.ticks(List.of("32", "20")));
        assertNull(act(model, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "32", "20"), "never unasked");
        var act = act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20");
        assertEquals(List.of(), small.shown);
        act.commit().run();
        assertNull(act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20"), "one at a time");
        small.ticks(1);
        assertEquals(Images.A_TICK, small.shown.size(), "a few at a time");
        var first = small.shown.getFirst();
        assertEquals(new Location(small.world, 0, 64.7, 1.9), first.at, "a step before them, whoever looks south, and turned as the world is");
        assertTrue(Math.hypot(first.box.x() + first.box.wide() / 2, first.box.z() + first.box.deep() / 2) < 0.2, "from the middle outward");
        assertEquals(Images.FLAT, first.box.tall());
        small.ticks(1); assertEquals(Images.FLAT, first.box.tall(), "their game has to have seen it flat");
        small.ticks(1); assertTrue(first.box.tall() > 0.02);
        small.ticks(30);
        assertEquals(N * N, small.shown.stream().filter(one -> one.what.startsWith("piece")).count());
        assertTrue(small.shown.stream().allMatch(one -> one.seen.equals(Set.of(body.player))));
        // The holder's own small head stands in the middle, and goes where they go.
        var figure = small.shown.stream().filter(one -> one.what.equals("figure")).findFirst().orElseThrow();
        assertEquals(0, figure.figure[0]); assertEquals(0, figure.figure[2]);
        body.x = 8; small.ticks(10);
        assertEquals(8 * 0.025, figure.figure[0], 1e-9);
        assertTrue(figure.figure[1] > 0);
        assertEquals(1, small.placed);
        small.ticks(30); assertEquals(1, small.placed, "told the same again, a game would have it make its last move once more");
        body.yaw = 90; small.ticks(10); assertEquals(2, small.placed, "a turn is told");
        // Somebody comes near and goes again.
        small.near.add(friend.player); small.ticks(10);
        assertTrue(small.there().stream().allMatch(one -> one.seen.equals(Set.of(body.player, friend.player))));
        small.near.remove(friend.player); small.ticks(10);
        assertTrue(small.there().stream().allMatch(one -> one.seen.equals(Set.of(body.player))));
        while (small.cues(Images.Cue.MODEL_OVER) == 0) small.ticks(1);
        assertEquals(Images.FLAT, first.box.tall(), "it sinks");
        assertFalse(figure.there);
        assertTrue(first.there);
        small.ticks(Images.RISES + 1);
        assertEquals(List.of(), small.there());
        assertFalse(small.images.modelled(body.player));
        assertEquals(1, small.cues(Images.Cue.MODEL)); assertEquals(1, small.cues(Images.Cue.MODEL_OVER));
    }

    @Test void noModelIsPaidForWhereItWouldStandInAWallWhereThereIsNoLandOrNoRoomLeftOnTheServer() {
        var small = new Small();
        var body = small.body();
        var model = new ImageVerbs.Model();
        assertNull(act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20"), "under a ceiling, or nothing is awake");
        small.land = land((x, z) -> null);
        assertNull(act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20"), "over nothing");
        BlockData grass = look("grass");
        small.land = land((x, z) -> new Images.Top(64 + x * N + z, grass));
        body.z = 0.05;
        for (double z : new double[] {0.05, 0.5}) for (int up = 64; up < 66; up++) {
            // The place itself, 1.95 along; and a wall right before them, with the place behind it, 2.4 along, free.
            body.z = z;
            small.filled.addAll(List.of(new Location(small.world, 0, up, 1), new Location(small.world, 0, up + 1, 1)));
            assertNull(act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20"), "a wall is there, or between");
            small.filled.clear();
        }
        small.filled.add(new Location(small.world, 0, 65, 1));
        assertNull(small.images.table(body.player), "nor through a gap below something");
        small.filled.clear();
        assertEquals(64.7, small.images.table(body.player).getY(), 1e-9);
        small.filled.add(new Location(small.world, 0, 64, 1));
        assertEquals(65.1, small.images.table(body.player).getY(), 1e-9, "uphill it stands on the ground there");
        small.filled.add(new Location(small.world, 0, 66, 1));
        assertNull(small.images.table(body.player), "and not where that has no room");
        small.filled.clear(); body.z = 0;
        for (int many = 0; many < Images.MOST / (N * N); many++) {
            var one = small.body();
            act(model, one, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "60").commit().run();
        }
        assertNull(act(model, body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "20"));
        small.images.broke(body.player, new Location(small.world, 1, 64, 1), grass);
        assertNull(act(new ImageVerbs.Ruins(), body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.HOLDER, "8", "30"), "nor for anything else that is made of pieces");
    }

    @Test void aModelIsLeftBehindByWhoWalksOffAndIsGoneAtOnceWithItsHolderAndThePlugin() {
        for (String how : List.of("walked off", "ended", "gone", "stop")) {
            var small = new Small();
            var body = small.body();
            var grass = look("grass");
            small.land = land((x, z) -> new Images.Top(64, grass));
            act(new ImageVerbs.Model(), body, AbilityTrigger.ON_BLOCK_INSPECT, Sense.Reach.ASKED, "32", "60").commit().run();
            small.ticks(40);
            assertEquals(2, small.there().size());
            switch (how) {
                case "walked off" -> { body.x = 17; small.ticks(1); assertEquals(1, small.cues(Images.Cue.MODEL_OVER)); small.ticks(Images.RISES + 1); }
                case "ended" -> small.images.ended(body.player);
                case "gone" -> { body.online = false; small.images.gone(body.player); }
                default -> small.images.stop();
            }
            assertEquals(List.of(), small.there(), how);
            assertFalse(small.images.modelled(body.player), how);
        }
    }

    // ------------------------------------------------------------------ what stood here

    private static Location block(Small small, int x, int y, int z) { return new Location(small.world, x, y, z); }
    private static Block standing(Location at, String what, boolean solid) {
        var was = look(solid ? what : "loose " + what);
        return fake(Block.class, what, Map.of("getBlockData", args -> was, "getLocation", args -> at.clone()));
    }

    @Test void whatTheHolderBrokeStandsThereAgainAsSmallImagesUntilItIsBackOrTheTimeIsUp() {
        var small = new Small();
        var body = small.body(); var other = small.body();
        var ruins = new ImageVerbs.Ruins();
        assertEquals("shows you the blocks you broke or a blast took within 8 blocks, where they stood, for 30 s", ruins.says(List.of("8", "30"), true, false));
        assertEquals(60 + 2 * 30, ruins.ticks(List.of("8", "30")));
        assertNull(act(ruins, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "8", "30"), "nothing is missing");
        BlockData oak = look("oak"), glass = look("glass");
        small.images.broke(body.player, block(small, 1, 64, 0), oak);
        small.images.broke(body.player, block(small, 3, 64, 0), oak);
        small.images.broke(body.player, block(small, 3, 64, 0), glass);
        small.images.broke(body.player, block(small, 30, 64, 0), oak);
        small.filled.add(block(small, 5, 64, 0)); small.images.broke(body.player, block(small, 5, 64, 0), oak);
        small.images.broke(other.player, block(small, 2, 64, 0), oak);
        small.images.broke(body.player, block(small, 0, 64, 2), look("loose poppy"));
        var act = act(ruins, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "8", "30");
        assertEquals(List.of(), small.shown);
        act.commit().run();
        assertNull(act(ruins, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "8", "30"), "one at a time");
        small.ticks(4);
        assertEquals(List.of("piece of oak", "piece of glass"), small.shown.stream().map(one -> one.what).toList(), "the nearest first; the last that stood there; not far off, not where something stands, not what somebody else broke");
        assertEquals(new Images.Box(0.25, 0.25, 0.25, 0.5, 0.5, 0.5), small.shown.getFirst().box);
        assertEquals(block(small, 1, 64, 0), small.shown.getFirst().at);
        assertTrue(small.shown.stream().allMatch(one -> one.seen.equals(Set.of(body.player))), "for the holder's eyes alone, whoever is near");
        small.filled.add(block(small, 1, 64, 0)); small.ticks(10);
        assertFalse(small.shown.getFirst().there);
        assertEquals(1, small.cues(Images.Cue.MENDED));
        assertTrue(small.images.ruined(body.player));
        small.filled.add(block(small, 3, 64, 0)); small.ticks(10);
        assertEquals(1, small.cues(Images.Cue.RUINS_OVER), "all is back: over before its time");
        small.ticks(Images.RISES + 1);
        assertFalse(small.images.ruined(body.player));
        assertNull(act(ruins, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "8", "30"));

        small.filled.clear();
        act(ruins, body, AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "8", "10").commit().run();
        small.ticks(199); assertEquals(1, small.cues(Images.Cue.RUINS_OVER));
        small.ticks(1); assertEquals(2, small.cues(Images.Cue.RUINS_OVER));
        small.ticks(Images.RISES + 1);
        assertEquals(List.of(), small.there());
    }

    @Test void aBlastIsKnownToWhoeverWasNearAndOnlySolidBlocksAndIsForgottenInTime() {
        var small = new Small();
        var near = small.body(); var far = small.body(); var elsewhere = small.body();
        far.at(40, 0); elsewhere.world = world("nether");
        var taken = new ArrayList<Block>();
        for (int x = 0; x < 4; x++) taken.add(standing(block(small, x, 63, 0), "stone", true));
        taken.add(standing(block(small, 0, 64, 1), "grass", false));
        small.images.blast(new Location(small.world, 2, 64, 0), taken);
        assertEquals(4, small.images.lost(near.player, 8).size());
        assertEquals(0, small.images.lost(elsewhere.player, 8).size());
        far.at(0, 0); assertEquals(0, small.images.lost(far.player, 8).size());
        // A death does not make anybody forget: the hole a creeper left is what they come back to.
        small.images.ended(near.player);
        small.ticks(Images.FORGOTTEN - 1); assertEquals(4, small.images.lost(near.player, 8).size());
        small.ticks(1); assertEquals(0, small.images.lost(near.player, 8).size());
        small.images.blast(new Location(small.world, 2, 64, 0), taken);
        small.images.gone(near.player); assertEquals(0, small.images.lost(near.player, 8).size());
    }

    @Test void noMoreThanSoManyAreRememberedAndTheNearestOfThemAreShown() {
        var small = new Small();
        var body = small.body();
        var stone = look("stone");
        for (int n = 0; n < Images.REMEMBERED + 50; n++) small.images.broke(body.player, block(small, n % 20, 60 + n / 20, 0), stone);
        var lost = small.images.lost(body.player, 12);
        assertEquals(Images.SHOWN, lost.size());
        assertTrue(small.images.lost(body.player, 3).size() < Images.SHOWN);
        double before = 0;
        for (var one : lost) { double off = one.at(small.world).add(0.5, 0.5, 0.5).distance(body.player.getLocation()); assertTrue(off >= before); before = off; }
        assertTrue(lost.stream().noneMatch(one -> one.y() < 62), "the first fifty are forgotten");
    }

    @Test void aBlockInAWorldThatIsGoneIsNoTrouble() {
        var small = new Small();
        var body = small.body();
        var stone = look("stone");
        // A place in a world that was unloaded fails when it is asked for its world: nothing may ask it.
        var gone = new boolean[1];
        var id = UUID.randomUUID();
        var arena = fake(World.class, "arena", Map.of("getUID", args -> { if (gone[0]) throw new IllegalArgumentException("World unloaded"); return id; }));
        body.world = arena; small.images.broke(body.player, new Location(arena, 1, 64, 0), stone);
        assertEquals(1, small.images.lost(body.player, 8).size());
        body.world = small.world; small.images.ended(body.player); gone[0] = true;
        assertEquals(0, small.images.lost(body.player, 8).size());
        small.images.broke(body.player, block(small, 2, 64, 0), stone);
        assertEquals(1, small.images.lost(body.player, 8).size());
    }

    @Test void eachIsOneAtATimeAndNoneIsForShowOnlySpentOrKeptUpByWearing() {
        for (var verb : List.of(new ImageVerbs.Ghost(), new ImageVerbs.Model(), new ImageVerbs.Ruins())) {
            assertTrue(verb.once()); assertFalse(verb.skill().show()); assertFalse(verb.skill().keeps()); assertFalse(verb.skill().spends());
        }
        assertNull(act(new ImageVerbs.Ghost(), new Body(world("world")), AbilityTrigger.ON_SNEAK, Sense.Reach.HOLDER, "20"), "no server, nothing to show");
    }
}
