package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.effects.DeedsTest.Fixture;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.abilities.verbs.Bonds;
import obtuseloot.abilities.verbs.Verb;
import obtuseloot.protection.Ask;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zombie;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static obtuseloot.abilities.effects.DeedsTest.now;
import static obtuseloot.abilities.effects.DeedsTest.when;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The verbs that join two things for a while: each acts, asks whoever guards what it is done to and costs nothing when
 * refused, and ends by itself and when its holder is gone. The server here is a stand-in that writes down what it is
 * asked to show; what the game makes of a passenger, a light block or a likeness is checked on a server.
 */
class MoreVerbsTest {
    /** What a running server would show, written down instead. */
    private static final class Shown implements Bonds.Server, AutoCloseable {
        final Fixture f;
        final Bonds bonds;
        final List<Player> viewers = new ArrayList<>();
        boolean air = true, soil = true, open = true, remembers = true, puts = true;
        LivingEntity likeness;
        Shown(Fixture f) { this.f = f; bonds = Bonds.start(this); }
        @Override public void close() { bonds.stop(); }
        void ticks(int many) { for (int tick = 0; tick < many; tick++) bonds.tick(); }
        @Override public void cue(Player source, Location at, Bonds.Cue cue, double tall) { f.did.add("cue " + cue); }
        @Override public void line(Player source, Location from, Location to, Bonds.Cue as) { f.did.add("line " + as); }
        @Override public void spark(Player source, Location at) { f.did.add("spark"); }
        @Override public Collection<Player> near(Player source, Location at) { return viewers.isEmpty() ? List.of(source) : viewers; }
        @Override public Collection<? extends Player> players() { return f.players; }
        @Override public boolean remembers(Player player) { return remembers; }
        @Override public LivingEntity likeness(Player of, Location at) { f.did.add("likeness of " + of + " " + Fixture.show(at)); return likeness; }
        @Override public boolean put(Player player, Location spot) { if (puts) f.did.add("put " + player + " " + Fixture.show(spot)); return puts; }
        @Override public boolean air(Location at) { return air; }
        @Override public boolean soil(Location at) { return soil; }
        @Override public boolean open(Location at) { return open; }
        @Override public void light(Player viewer, Location at, int level) { f.did.add("light " + viewer + " " + level + " " + Fixture.show(at)); }
        @Override public void plant(Player viewer, Location at, String what) { f.did.add("plant " + viewer + " " + what + " " + Fixture.show(at)); }
        @Override public void real(Player viewer, Location at) { f.did.add("real " + viewer + " " + Fixture.show(at)); }
        long hour = 1_000;
        @Override public long hour(Player player) { return hour; }
        @Override public void sky(Player viewer, Long hour) { f.did.add("sky " + viewer + " " + hour); }
        boolean skyTaken;
        @Override public boolean skyTaken(Player player) { return skyTaken; }
        @Override public void tint(Player viewer, Double depth) { f.did.add("tint " + viewer + " " + (depth == null ? null : Math.round(depth * 1000))); }
        boolean tintTaken;
        @Override public boolean tintTaken(Player player) { return tintTaken; }
        boolean borderMoves;
        @Override public boolean borderMoves(Player player) { return borderMoves; }
        boolean bar = true, dotThere;
        LivingEntity dot;
        java.util.function.Predicate<Location> lively = at -> true;
        java.util.function.Predicate<Entity> hidden = thing -> false;
        Location digs;
        @Override public boolean bar(Player player) { return bar; }
        @Override public LivingEntity dot(Player viewer, Location at, String color) { if (dot == null) return null; dotThere = true; f.did.add("dot " + viewer + " " + color + " " + Fixture.show(at)); return dot; }
        @Override public void shine(LivingEntity dot, double far) { f.did.add("shine " + (long) far); }
        boolean moves = true;
        @Override public boolean move(LivingEntity dot, Location to) { if (moves) f.did.add("move " + Fixture.show(to)); return moves; }
        @Override public void undot(LivingEntity dot) { dotThere = false; f.did.add("undot"); }
        @Override public boolean slain(Entity thing) { return thing.isDead(); }
        Entity again;
        @Override public Entity again(Entity thing) { return again; }
        @Override public boolean lively(Location at) { return lively.test(at); }
        @Override public boolean hidden(Player viewer, Entity thing) { return hidden.test(thing); }
        java.util.function.Predicate<Location> walls = at -> true;
        @Override public boolean wall(Location at) { return walls.test(at); }
        @Override public void unseen(Player viewer, Collection<Location> at) { f.did.add("unseen " + viewer + " x" + at.size()); }
        @Override public void real(Player viewer, Collection<Location> at) { f.did.add("real " + viewer + " x" + at.size()); }
        @Override public Location digs(Player player) { return digs; }
        boolean free = true, opens = true;
        @Override public boolean free(Player player) { return free; }
        /** The bench that is open before the bearer. */
        String bench;
        @Override public boolean bench(Player player, String kind) { if (opens) { f.did.add("bench " + player + " " + kind); bench = kind; } return opens; }
        @Override public boolean benched(Player player, String kind) { return kind.equals(bench); }
        @Override public void shut(Player player) { f.did.add("shut " + bench); bench = null; }
        /** How hale each creature is, 1 when nothing else is said; and whose bar stands at the top of the screen. */
        final Map<LivingEntity, Double> hale = new HashMap<>();
        LivingEntity gauged;
        @Override public double hale(LivingEntity body) { return hale.getOrDefault(body, 1.0); }
        @Override public void gauge(Player viewer, LivingEntity of, double share) { gauged = of; f.did.add("gauge " + of + " " + Math.round(share * 100)); }
        @Override public void ungauge(Player viewer) { if (gauged != null) f.did.add("ungauge"); gauged = null; }
        /** The fires about the bearer, nearest first, and those that went out by themselves meanwhile. */
        final List<org.bukkit.block.Block> fires = new ArrayList<>();
        final java.util.Set<org.bukkit.block.Block> cold = new java.util.HashSet<>();
        int looked;
        @Override public List<org.bukkit.block.Block> burning(Player player, int wide) { looked = wide; return List.copyOf(fires); }
        @Override public boolean douse(org.bukkit.block.Block fire) { if (!cold.contains(fire)) f.did.add("douse " + fire); return !cold.contains(fire); }
        /** The dry plots about the bearer, nearest first, and those that got wet by themselves meanwhile. */
        final List<org.bukkit.block.Block> plots = new ArrayList<>();
        final java.util.Set<org.bukkit.block.Block> wet = new java.util.HashSet<>();
        @Override public List<org.bukkit.block.Block> dry(Player player, int wide) { looked = wide; return List.copyOf(plots); }
        @Override public boolean soak(org.bukkit.block.Block plot) { if (!wet.contains(plot)) f.did.add("soak " + plot); return !wet.contains(plot); }
        /** The colour each creature that can be dyed has now, and whether another plugin lets a dyeing pass. */
        final Map<LivingEntity, String> coloured = new HashMap<>();
        boolean dyes = true;
        /** Which young creatures there are and whether each is kept young now; whether another plugin lets a keeping pass; whether the ender chest opens. */
        final Map<LivingEntity, Boolean> young = new HashMap<>();
        boolean keeps = true, stashes = true, borne;
        @Override public boolean keepable(Player by, LivingEntity body, String way) {
            Boolean kept = young.get(body);
            return kept != null && switch (way) { case "young" -> !kept; case "grow" -> kept; default -> true; };
        }
        @Override public Boolean keep(Player by, LivingEntity body) {
            if (!keeps) return null;
            boolean keep = !young.get(body);
            young.put(body, keep); f.did.add("keep " + body + " " + (keep ? "young" : "growing"));
            return keep;
        }
        /** Which animals could be put in the mood now, and which of their kind are about; whether another plugin lets it pass. */
        final java.util.Set<Entity> willing = new java.util.HashSet<>();
        List<org.bukkit.entity.Animals> mates = List.of();
        boolean courts = true;
        @Override public boolean courtable(org.bukkit.entity.Animals body) { return willing.contains(body); }
        @Override public List<org.bukkit.entity.Animals> mates(org.bukkit.entity.Animals body) { return mates.stream().filter(willing::contains).toList(); }
        @Override public boolean court(Player by, org.bukkit.entity.Animals body) { if (courts) { willing.remove(body); f.did.add("court " + body); } return courts; }
        /** Where a boat would lie, if anywhere, and whether another plugin lets one be boarded; the boat there is, and whether the bearer is in it. */
        Location water;
        boolean boards = true, inBoat;
        Entity boat;
        int under;
        @Override public Location afloat(Player player, int under) { this.under = under; return water; }
        @Override public Entity boat(Player player, Location at, String wood) {
            if (!boards) return null;
            f.did.add("boat " + wood + " " + Fixture.show(at)); inBoat = true;
            return boat;
        }
        @Override public void sink(Entity boat) { f.did.add("sink"); inBoat = false; }
        int within;
        /** The armor stands about, how each stands, and how each stood before. */
        final Map<org.bukkit.entity.ArmorStand, double[]> before = new java.util.HashMap<>();
        final Map<org.bukkit.entity.ArmorStand, double[]> stands = new java.util.LinkedHashMap<>();
        @Override public List<org.bukkit.entity.ArmorStand> stands(Player player, int wide) { within = wide; return List.copyOf(stands.keySet()); }
        @Override public double[] posture(org.bukkit.entity.ArmorStand stand) { return stands.get(stand).clone(); }
        @Override public void posture(org.bukkit.entity.ArmorStand stand, double[] angles) { stands.put(stand, angles.clone()); }
        @Override public void strike(org.bukkit.entity.ArmorStand stand, double[] pose, boolean turning) { before.putIfAbsent(stand, stands.get(stand)); f.did.add("strike " + stand + (turning ? " turning" : "")); }
        @Override public double[] before(org.bukkit.entity.ArmorStand stand) { return before.getOrDefault(stand, Bonds.atEase()); }
        @Override public void eased(org.bukkit.entity.ArmorStand stand) { before.remove(stand); f.did.add("eased " + stand); }
        @Override public boolean stash(Player player) { if (stashes) f.did.add("stash " + player); return stashes; }
        @Override public boolean borne(Player player) { return borne; }
        @Override public void crumb(Player viewer, Location at, boolean bright) { f.did.add((bright ? "bright " : "crumb ") + Fixture.show(at)); }
        @Override public boolean dyeable(Player by, LivingEntity body, String colour) { return coloured.containsKey(body) && !coloured.get(body).equals(colour); }
        @Override public boolean dye(Player by, LivingEntity body, String colour) { if (dyes) { coloured.put(body, colour); f.did.add("dye " + body + " " + colour); } return dyes; }
        /** Whether the ground is fit to wake on and the bearer stands on it. */
        boolean restful = true, afoot = true;
        @Override public boolean restful(Location place) { return restful; }
        @Override public boolean afoot(Player player) { return afoot; }
        @Override public void wisp(Player viewer, Location at) { f.did.add("wisp " + Fixture.show(at)); }
        @Override public double apart(Player player, Location place) { return place.distance(player.getLocation()); }
        /** The bells about the bearer that hang still, nearest first, and those another plugin will not have rung. */
        final List<org.bukkit.block.Block> bells = new ArrayList<>();
        final java.util.Set<org.bukkit.block.Block> mute = new java.util.HashSet<>();
        @Override public List<org.bukkit.block.Block> bells(Player player, int wide) { looked = wide; return List.copyOf(bells); }
        @Override public boolean ring(Player player, org.bukkit.block.Block bell) { if (!mute.contains(bell)) f.did.add("ring " + bell); return !mute.contains(bell); }
        /** How long the bearer has gone without sleep. */
        int awake;
        @Override public int awake(Player player) { return awake; }
        @Override public void rested(Player player, int awake) { this.awake = awake; f.did.add("awake " + awake); }
        /** The seat the bearer is given, or none where the game will not have it; and whether they sit on it still. */
        Entity seat;
        boolean seated;
        @Override public Entity seat(Player player) { if (seat != null) { seated = true; f.did.add("seated"); } return seat; }
        @Override public boolean seated(Player player, Entity seat) { return seat == boat ? inBoat : seated; }
        boolean upright = true;
        @Override public boolean upright(Player player) { return upright; }
        @Override public void unseat(Entity seat) { seated = false; f.did.add("unseat"); }
    }

    /** A player who can move about, sneak, carry and ride. */
    private static final class Body {
        double x, z;
        float yaw;
        boolean sneaking, online = true, dead;
        Entity vehicle;
        final List<Entity> riders = new ArrayList<>();
        Player player;
        boolean stands;
    }
    private static Body bearer(Fixture f) {
        var body = new Body();
        body.player = f.player("Bearer", 0, 0, "getLocation", now(() -> new Location(f.world, body.x, 64, body.z, body.yaw, 0)),
                "getEyeLocation", now(() -> new Location(f.world, body.x, 65.6, body.z, body.yaw, 0)), "getHeight", 1.8,
                "isSneaking", now(() -> body.sneaking), "isOnGround", now(() -> body.stands), "isOnline", now(() -> body.online), "isDead", now(() -> body.dead),
                "isInsideVehicle", now(() -> body.vehicle != null), "getVehicle", now(() -> body.vehicle), "collidesAt", false,
                "getPassengers", now(() -> List.copyOf(body.riders)),
                "addPassenger", when(args -> { f.note("Bearer.addPassenger", args); return body.riders.add((Entity) args[0]); }),
                "removePassenger", when(args -> { f.note("Bearer.removePassenger", args); return body.riders.remove(args[0]); }));
        f.players.add(body.player);
        return body;
    }
    /** A creature that sits where it is put: on the bearer while they carry it. */
    private static <T extends LivingEntity> T small(Fixture f, String name, Class<T> type, EntityType kind, Body body, double wide, double tall) {
        Object[] self = new Object[1];
        T made = f.creature(name, type, kind, 2, 0, "isInsideVehicle", now(() -> body.riders.contains(self[0])), "getVehicle", now(() -> body.riders.contains(self[0]) ? body.player : null),
                "getPassengers", List.of(), "getBoundingBox", new BoundingBox(0, 0, 0, wide, tall, wide), "getHeight", tall, "teleport", f.noted(name + ".teleport", true));
        self[0] = made;
        return made;
    }
    private static Thing thing(double x, double z) { return new Thing("the thing at hand", "thing", new TreeMap<>(), x, 64, z); }
    private static final Thing SELF = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), 0, 64, 0);
    private static Sense.Act act(Fixture f, String verb, Player player, AbilityTrigger occasion, Thing at, Object subject, Sense.Reach reach, String... dials) {
        var does = f.registry.verbs().get(verb);
        return does.act(null, new Verb.Doing(player, occasion, at, subject, reach), does.skill().settled(List.of(dials)));
    }
    private static final AbilityTrigger CLICK = AbilityTrigger.ON_ENTITY_INSPECT;

    // ------------------------------------------------------------------ carry

    @Test void aCreatureIsCarriedOnTheShouldersAndSetDownWhenTheTimeIsUpOrTheBearerSneaksOrIsHurt() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var sheep = small(f, "sheep", Sheep.class, EntityType.SHEEP, body, 0.9, 1.3);
            var act = act(f, "carry", body.player, CLICK, thing(2, 0), sheep, Sense.Reach.MET, "20");
            assertNotNull(act);
            assertEquals(100 + 10 * 20, act.ticks(), "a base and a second for every second it lasts");
            assertEquals(List.of("tend"), f.asked, "lifting a creature is asked as looking after it is");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            act.commit().run();
            f.sees("Bearer.addPassenger(sheep)", "cue LIFTED");
            assertTrue(shown.bonds.carrying(body.player));
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), small(f, "pig", Sheep.class, EntityType.PIG, body, 0.9, 0.9), Sense.Reach.MET, "20"), "one at a time");
            shown.ticks(20 * 20 - 1);
            assertEquals(0, f.count("Bearer.removePassenger"));
            shown.ticks(1);
            f.sees("Bearer.removePassenger(sheep)", "sheep.teleport(@-1,64,0", "cue SET_DOWN");
            assertFalse(shown.bonds.carrying(body.player));

            for (Runnable early : List.<Runnable>of(() -> body.sneaking = true, () -> shown.bonds.hurt(body.player), () -> shown.bonds.ended(body.player), () -> shown.bonds.gone(body.player))) {
                body.sneaking = false; f.did.clear();
                shown.bonds.carry(body.player, sheep, 400);
                assertTrue(shown.bonds.carrying(body.player));
                early.run();
                shown.ticks(1);
                f.sees("Bearer.removePassenger(sheep)");
                assertFalse(shown.bonds.carrying(body.player));
            }
        }
    }

    @Test void carryingIsRefusedAtNoCostAndACreatureCarriedToWhereItMayNotBeTendedIsSetDown() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var sheep = small(f, "sheep", Sheep.class, EntityType.SHEEP, body, 0.9, 1.3);
            f.allow = false;
            Ask.begin();
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), sheep, Sense.Reach.MET, "20"));
            assertTrue(Ask.refused(), "which is why it costs nothing");
            assertEquals(List.of(), f.did);
            assertEquals(List.of("tend"), f.asked);
            // Too big for a pair of shoulders, a boss or another player: there is nothing to ask about.
            f.asked.clear();
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), small(f, "horse", Cow.class, EntityType.HORSE, body, 1.4, 1.6), Sense.Reach.MET, "20"));
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), small(f, "wither", Wither.class, EntityType.WITHER, body, 0.9, 1.5), Sense.Reach.MET, "20"));
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), f.holder, Sense.Reach.MET, "20"));
            assertEquals(List.of(), f.asked);

            f.allow = true;
            act(f, "carry", body.player, CLICK, thing(2, 0), sheep, Sense.Reach.MET, "60").commit().run();
            shown.ticks(40);
            assertEquals(List.of("tend"), f.asked, "standing still asks nobody again");
            body.x = 7; f.allow = false;
            shown.ticks(20);
            assertEquals(List.of("tend", "tend"), f.asked);
            f.sees("Bearer.removePassenger(sheep)", "cue SET_DOWN");
            assertFalse(shown.bonds.carrying(body.player));
        }
    }

    // ------------------------------------------------------------------ ride

    @Test void theHolderRidesACreatureWhereTheyLookUntilTheTimeIsUpOrTheyGetOff() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            Cow[] self = new Cow[1];
            var cow = self[0] = f.walker("cow", Cow.class, EntityType.COW, "isInsideVehicle", false, "getHeight", 1.4,
                    "getPassengers", now(() -> body.vehicle == null ? List.of() : List.of(body.player)),
                    "addPassenger", when(args -> { f.note("cow.addPassenger", args); body.vehicle = self[0]; return true; }),
                    "removePassenger", when(args -> { f.note("cow.removePassenger", args); body.vehicle = null; return true; }));
            var act = act(f, "ride", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "5");
            assertNotNull(act);
            assertEquals(List.of("tend"), f.asked);
            assertEquals(List.of(), f.did);
            act.commit().run();
            f.sees("cow.addPassenger(Bearer)", "cue MOUNTED");
            assertTrue(shown.bonds.riding(body.player));
            shown.ticks(5);
            f.sees("cow comes(@2,64,6");
            shown.ticks(94);
            assertEquals(0, f.count("cow.removePassenger"));
            shown.ticks(1);
            f.sees("cow.removePassenger(Bearer)", "cue DISMOUNTED");
            assertFalse(shown.bonds.riding(body.player));

            // Getting off is the game's own, by sneaking; all that is left to do is to notice.
            f.did.clear();
            shown.bonds.ride(body.player, cow, 400);
            body.vehicle = null;
            shown.ticks(1);
            assertFalse(shown.bonds.riding(body.player));
            f.sees("cue DISMOUNTED");
            assertEquals(0, f.count("cow.removePassenger"));
            // Whoever leaves gets off first, so that the mount stays in the world.
            shown.bonds.ride(body.player, cow, 400);
            shown.bonds.gone(body.player);
            f.sees("cow.removePassenger(Bearer)");

            f.asked.clear();
            assertNull(act(f, "ride", body.player, CLICK, thing(2, 0), f.holder, Sense.Reach.MET, "5"), "no other player");
            assertNull(act(f, "ride", body.player, CLICK, thing(2, 0), f.creature("wither", Wither.class, EntityType.WITHER, 2, 0), Sense.Reach.MET, "5"), "no boss");
            assertEquals(List.of(), f.asked);
            f.allow = false;
            Ask.begin();
            assertNull(act(f, "ride", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "5"));
            assertTrue(Ask.refused());
            assertEquals(List.of("tend"), f.asked);
        }
    }

    // ------------------------------------------------------------------ tether

    @Test void aTetheredCreatureIsDrawnBackWhenItStraysAndLetGoWhenTheTimeIsUp() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            double[] at = {3};
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false, "getHeight", 1.4, "getLocation", now(() -> new Location(f.world, at[0], 64, 0)));
            var act = act(f, "tether", body.player, CLICK, thing(3, 0), cow, Sense.Reach.MET, "4", "10");
            assertEquals(List.of("tend"), f.asked, "a lead on an animal is a herder's work");
            act.commit().run();
            f.sees("cue TIED");
            assertNull(act(f, "tether", body.player, CLICK, thing(3, 0), cow, Sense.Reach.MET, "4", "10"), "it is on the line already");
            shown.ticks(20);
            f.sees("line TIED");
            assertEquals(0, f.count("cow.setVelocity"), "within reach it goes where it likes");
            at[0] = 9;
            shown.ticks(5);
            assertTrue(f.vector("cow.setVelocity").getX() < 0, "drawn toward the holder");
            assertTrue(f.vector("cow.setVelocity").length() <= 0.7, "and gently");
            shown.ticks(175);
            f.sees("cue LOOSED");
            long pulls = f.count("cow.setVelocity");
            shown.ticks(40);
            assertEquals(pulls, f.count("cow.setVelocity"), "the line is gone");

            f.asked.clear();
            var zombie = f.creature("zombie", Zombie.class, EntityType.ZOMBIE, 3, 0, "isInsideVehicle", false, "getHeight", 1.95);
            assertNotNull(act(f, "tether", body.player, CLICK, thing(3, 0), zombie, Sense.Reach.MET, "4", "10"));
            assertEquals(List.of("harm"), f.asked, "anything else is held against its will");
            assertNotNull(act(f, "tether", body.player, AbilityTrigger.ON_STRIKE, thing(3, 0), zombie, Sense.Reach.MET, "4", "10"));
            assertEquals(List.of("harm"), f.asked, "a blow that was let pass asks nobody again");
            assertNull(act(f, "tether", body.player, AbilityTrigger.ON_STRIKE, thing(3, 0), f.holder, Sense.Reach.MET, "4", "10"), "never another player");
            // The holder dies: the line is gone with them.
            shown.bonds.tether(body.player, cow, 4, 400);
            shown.bonds.ended(body.player);
            assertFalse(shown.bonds.tethered(body.player, cow));
        }
    }

    /** A line pulls a creature along with its holder, so it could take it out of ground where it may be tended. */
    @Test void aTetheredCreatureDrawnToWhereItMayNotBeTendedIsLetGo() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            double[] at = {3};
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false, "getHeight", 1.4, "getLocation", now(() -> new Location(f.world, at[0], 64, 0)));
            act(f, "tether", body.player, CLICK, thing(3, 0), cow, Sense.Reach.MET, "8", "20").commit().run();
            shown.ticks(40);
            assertEquals(List.of("tend"), f.asked, "where it stays, nobody is asked again");
            assertTrue(shown.bonds.tethered(body.player, cow));
            at[0] = 6;
            shown.ticks(20);
            assertEquals(List.of("tend", "tend"), f.asked, "somewhere else, its guard is asked again");
            assertTrue(shown.bonds.tethered(body.player, cow));
            at[0] = 2;
            f.guards = (kind, about) -> false;
            shown.ticks(20);
            f.sees("cue LOOSED");
            assertFalse(shown.bonds.tethered(body.player, cow), "where it may not be tended the line lets go");
        }
    }

    @Test void aTetherByClickDoesNothingAndCostsNothingWhenTheCreatureMayNotBeTended() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            f.allow = false;
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false);
            var tether = GuardedActsTest.evolved(f, "on_entity_inspect holds 2 by clock tell target.do-tether-6-15");
            var item = f.item(.5);
            GuardedActsTest.refused(f, item, GuardedActsTest.sense(f, cow, Sense.Reach.MET, 3, 0).execute(tether, GuardedActsTest.context(f, CLICK, item, 100, f.click(cow)), 1));
            assertEquals(List.of("tend"), f.asked);
            assertEquals(2, item.abilityCharge(tether.id()).left(tether.sense().pace()), "no charge was spent");
            assertFalse(shown.bonds.tethered(f.holder, cow));
        }
    }

    // ------------------------------------------------------------------ lure

    @Test void whatHuntsTheHolderHuntsTheLikenessInsteadUntilItGoes() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            LivingEntity[] hunted = {body.player, body.player};
            var zombie = f.creature("zombie", Zombie.class, EntityType.ZOMBIE, 4, 0, "getTarget", now(() -> hunted[0]),
                    "setTarget", when(args -> { f.note("zombie.setTarget", args); return hunted[0] = (LivingEntity) args[0]; }));
            var kept = f.creature("kept zombie", Zombie.class, EntityType.ZOMBIE, 5, 0, "getTarget", now(() -> hunted[1]),
                    "setTarget", when(args -> { f.note("kept zombie.setTarget", args); return hunted[1] = (LivingEntity) args[0]; }));
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0);
            shown.likeness = f.creature("likeness", Mannequin.class, EntityType.PLAYER, 0, 0, "getHeight", 1.8, "getNearbyEntities", List.of(zombie, kept, cow),
                    "isValid", now(() -> f.count("likeness.remove") == 0));
            f.guards = (kind, about) -> about != kept;
            var act = act(f, "lure", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "8");
            assertNotNull(act);
            assertEquals(List.of("build"), f.asked, "a body is put only where the holder may build");
            assertEquals(List.of(), f.did);
            f.asked.clear();
            // Seen on a server: a likeness on the plate before somebody else's door opened it.
            f.standsOn = org.bukkit.Material.STONE_PRESSURE_PLATE;
            assertNull(act(f, "lure", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "8"), "never on a plate");
            f.standsOn = org.bukkit.Material.TRIPWIRE;
            assertNull(act(f, "lure", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "8"), "nor on a wire");
            assertEquals(List.of(), f.asked);
            f.standsOn = org.bukkit.Material.AIR;
            act.commit().run();
            f.sees("likeness of Bearer @0,64,0", "cue LURE", "zombie.setTarget(likeness)");
            assertEquals(0, f.count("kept zombie.setTarget"), "one the holder may not turn stays after them");
            assertEquals(0, f.count("cow."), "and what hunts nobody is left alone");
            assertEquals(List.of("harm", "harm"), f.asked);
            assertTrue(shown.bonds.lure(shown.likeness), "whatever strikes it strikes nothing");
            assertSame(shown.likeness, shown.bonds.drawnTo(zombie, body.player), "one that was drawn finds the likeness again, not the holder");
            assertNull(shown.bonds.drawnTo(kept, body.player), "not one the holder may not turn");
            assertNull(shown.bonds.drawnTo(cow, body.player), "nor one that was never after them");
            // One that turns back to the holder is turned again, and each is asked about only once.
            hunted[0] = body.player;
            shown.ticks(10);
            assertEquals(2, f.count("zombie.setTarget(likeness)"));
            assertEquals(List.of("harm", "harm"), f.asked);
            shown.ticks(149);
            assertEquals(0, f.count("likeness.remove"));
            shown.ticks(1);
            f.sees("cue LURE_GONE", "likeness.remove()");
            assertFalse(shown.bonds.lure(shown.likeness));
            assertNull(shown.bonds.drawnTo(zombie, body.player), "and none once the likeness is gone");
        }
    }

    // ------------------------------------------------------------------ recall

    @Test void theHolderGoesBackToWhereTheyStoodIfTheyMayArriveThere() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            shown.ticks(60);
            assertNull(act(f, "recall", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "5"), "nothing remembers that far back yet");
            for (int second = 3; second < 9; second++) { body.x = second; shown.ticks(20); }
            body.x = 9;
            f.allow = false;
            Ask.begin();
            assertNull(act(f, "recall", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "5"));
            assertTrue(Ask.refused());
            assertEquals(List.of("enter"), f.asked, "arriving there is asked for as for a pearl");
            assertEquals(List.of(), f.did);
            f.allow = true;
            var act = act(f, "recall", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "5");
            assertEquals(300 + 40 * 5, act.ticks());
            act.commit().run();
            f.sees("put Bearer @3,64,0", "line RECALLED");
            assertNull(act(f, "recall", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "5"), "what lay before is forgotten");

            // Remembered only for those who have such an ability on, and not past a death or another world.
            for (int second = 0; second < 8; second++) { body.x = 20 + second; shown.ticks(20); }
            assertNotNull(shown.bonds.stood(body.player, 5));
            shown.bonds.ended(body.player);
            assertNull(shown.bonds.stood(body.player, 5));
            for (int second = 0; second < 8; second++) { body.x = 40 + second; shown.ticks(20); }
            shown.remembers = false;
            shown.ticks(20);
            assertNull(shown.bonds.stood(body.player, 5));
        }
    }

    // ------------------------------------------------------------------ guide

    @Test void flowersAreStrewnOnOrdinaryGround() {
        for (var ground : List.of(org.bukkit.Material.GRASS_BLOCK, org.bukkit.Material.DIRT, org.bukkit.Material.PODZOL, org.bukkit.Material.MOSS_BLOCK))
            assertTrue(obtuseloot.abilities.verbs.StageSoil.is(ground), ground + " is ground a flower stands on");
        assertFalse(obtuseloot.abilities.verbs.StageSoil.is(org.bukkit.Material.STONE));
    }

    @Test void aGuidedShotBendsTowardWhereTheHolderLooksByNoMoreThanItsTurnAndThenFliesOn() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            Vector[] going = {new Vector(2, 0, 0)};
            boolean[] stuck = {false};
            var arrow = f.creature("arrow", Arrow.class, EntityType.ARROW, 0, 0, "getLocation", now(() -> new Location(f.world, 0, 65.6, 5)), "isOnGround", false,
                    "isInBlock", now(() -> stuck[0]), "getVelocity", now(() -> going[0].clone()),
                    "setVelocity", when(args -> { f.note("arrow.setVelocity", args); return going[0] = (Vector) args[0]; }));
            var act = act(f, "guide", body.player, AbilityTrigger.ON_SHOOT, thing(0, 5), arrow, Sense.Reach.OWN, "6", "3");
            assertNotNull(act);
            assertEquals(List.of(), f.asked, "a shot of their own is theirs to steer");
            act.commit().run();
            f.sees("cue GUIDED");
            shown.ticks(1);
            assertEquals(Math.toRadians(6), going[0].angle(new Vector(2, 0, 0)), 1e-3, "six degrees a tick");
            assertEquals(2, going[0].length(), 1e-6, "no faster and no slower");
            shown.ticks(20);
            assertEquals(0, going[0].angle(new Vector(0, 0, 1)), 1e-3, "the holder looks along z, and so it flies");
            f.sees("spark");
            shown.ticks(38);
            assertEquals(0, f.count("cue GUIDE_OVER"));
            shown.ticks(1);
            f.sees("cue GUIDE_OVER");
            long steered = f.count("arrow.setVelocity");
            shown.ticks(20);
            assertEquals(steered, f.count("arrow.setVelocity"), "it flies on by itself");

            // One that has landed is not steered any more.
            shown.bonds.guide(body.player, arrow, 6, 400);
            stuck[0] = true;
            shown.ticks(3);
            assertEquals(steered, f.count("arrow.setVelocity"));
            assertNull(act(f, "guide", body.player, AbilityTrigger.ON_SHOOT, thing(0, 5), f.creature("cow", Cow.class, EntityType.COW, 3, 0), Sense.Reach.OWN, "6", "3"));
        }
    }

    // ------------------------------------------------------------------ gather

    @Test void looseThingsDriftToThePlaceAndNothingElseDoes() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var gem = f.dropped("gem", Material.DIAMOND, 1);
            var orb = f.creature("orb", ExperienceOrb.class, EntityType.EXPERIENCE_ORB, 3.5, 0);
            var cow = f.creature("cow", Cow.class, EntityType.COW, 4, 0);
            f.lying.addAll(List.of(gem, orb, cow));
            var act = act(f, "gather", body.player, AbilityTrigger.ON_PROJECTILE_LAND, thing(2, 0), null, Sense.Reach.TOWARD, "6", "5");
            assertNotNull(act);
            assertEquals(List.of("use"), f.asked, "the place is asked for as for using what is there");
            assertEquals(List.of(), f.did);
            act.commit().run();
            f.sees("cue GATHER");
            shown.ticks(4);
            assertTrue(f.vector("gem.setVelocity").getX() < 0, "toward the place");
            f.sees("orb.setVelocity");
            assertEquals(0, f.count("cow."), "nothing that lives");
            assertEquals(List.of("use", "build", "build"), f.asked, "and each thing is asked for where it lies, once, as for building there");
            shown.ticks(95);
            assertEquals(0, f.count("cue GATHER_OVER"));
            shown.ticks(1);
            f.sees("cue GATHER_OVER");
            long drifted = f.count("gem.setVelocity");
            shown.ticks(20);
            assertEquals(drifted, f.count("gem.setVelocity"));

            // What lies on ground the holder may not build on stays where it is.
            f.did.clear(); f.asked.clear();
            shown.bonds.gather(body.player, new Location(f.world, 2, 64, 0), 6, 100);
            f.allow = false;
            shown.ticks(8);
            assertEquals(0, f.count("gem.setVelocity"));
            assertEquals(List.of("build", "build"), f.asked);
        }
    }

    @Test void gatheringDoesNothingAndCostsNothingWhereThePlaceMayNotBeUsed() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            f.allow = false;
            var stone = f.block("stone", Material.STONE, 5, 0);
            var gather = GuardedActsTest.evolved(f, "on_block_inspect holds 2 by clock tell target.do-gather-6-5");
            var item = f.item(.5);
            GuardedActsTest.refused(f, item, GuardedActsTest.sense(f, stone, Sense.Reach.TOWARD, 5.5, 0.5)
                    .execute(gather, GuardedActsTest.context(f, AbilityTrigger.ON_BLOCK_INSPECT, item, 100, f.rightClick(stone)), 1));
            assertEquals(List.of("use"), f.asked);
            assertEquals(2, item.abilityCharge(gather.id()).left(gather.sense().pace()), "no charge was spent");
        }
    }

    // ------------------------------------------------------------------ sky

    @Test void theSkyIsShownToItsHolderAloneSlidesThereAndBackAndTheWorldsTimeStaysWhatItWas() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            shown.hour = 1_000;
            var act = act(f, "sky", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "noon", "10");
            assertEquals(100 + 2 * 10, act.ticks());
            assertEquals(List.of(), f.did);
            act.commit().run();
            assertEquals(List.of(), f.did);
            assertNull(act(f, "sky", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "dusk", "10"), "a sky is over them already");
            // The sun slides: half a day in a second, never a jump.
            shown.ticks(9);
            assertEquals(List.of("cue SKY", "sky Bearer 1600", "sky Bearer 2200", "sky Bearer 2800", "sky Bearer 3400", "sky Bearer 4000", "sky Bearer 4600", "sky Bearer 5200",
                    "sky Bearer 5800", "sky Bearer 6000"), f.did);
            f.did.clear();
            shown.ticks(190);
            assertEquals(List.of(), f.did, "it stays");
            // It runs out: the sun slides back to where the world has it, and only then is the sky the world's again.
            shown.ticks(8);
            assertEquals(List.of("sky Bearer 5400", "sky Bearer 4800", "sky Bearer 4200", "sky Bearer 3600", "sky Bearer 3000", "sky Bearer 2400", "sky Bearer 1800",
                    "sky Bearer 1200"), f.did);
            assertTrue(shown.bonds.skied(body.player) == false);
            f.did.clear();
            shown.ticks(1);
            assertEquals(List.of("sky Bearer null", "cue SKY_OVER"), f.did);
            f.did.clear();
            shown.ticks(40);
            assertEquals(List.of(), f.did);
            assertEquals(List.of(), f.asked, "nothing in the world changes, so nobody is asked");

            // The short way round: from early morning to dawn the sun goes back, not on through the whole day.
            var dawn = act(f, "sky", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "dawn", "10");
            dawn.commit().run();
            f.did.clear();
            shown.ticks(3);
            assertEquals(List.of("cue SKY", "sky Bearer 400", "sky Bearer 23800", "sky Bearer 23200"), f.did);
            // A death another plugin calls off leaves the sky they had (a review of round 21).
            shown.bonds.ended(body.player);
            assertEquals("sky Bearer 23200", f.did.getLast());
            shown.bonds.elsewhere(body.player);
            assertEquals("sky Bearer null", f.did.getLast(), "another world has another sky");
            assertFalse(shown.bonds.skied(body.player));

            // Kept for as long as the item is worn; the one put on last has its way, and each takes back only its own.
            f.did.clear();
            var sky = f.registry.verbs().get("sky");
            var worn = sky.keep(null, body.player, sky.skill().settled(List.of("midnight", "60")));
            assertEquals("sky", worn.key());
            Runnable off = worn.begin().get();
            shown.ticks(400);
            assertEquals("sky Bearer 18000", f.did.getLast());
            assertEquals(0, f.count("cue SKY_OVER"), "it does not run out");
            Runnable noon = sky.keep(null, body.player, sky.skill().settled(List.of("noon", "60"))).begin().get();
            shown.ticks(40);
            assertEquals("sky Bearer 6000", f.did.getLast());
            noon.run(); noon.run();
            shown.ticks(40);
            assertEquals("sky Bearer 18000", f.did.getLast(), "the first is still worn");
            off.run();
            shown.ticks(60);
            assertEquals(List.of("sky Bearer null", "cue SKY_OVER"), f.did.subList(f.did.size() - 2, f.did.size()));
            // A sky some other plugin shows them is theirs to keep: nothing is asked for, and what is worn waits.
            shown.skyTaken = true;
            assertNull(act(f, "sky", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "dusk", "10"));
            Runnable waits = worn.begin().get();
            f.did.clear();
            shown.ticks(40);
            assertEquals(List.of(), f.did);
            shown.skyTaken = false;
            shown.ticks(1);
            assertEquals(List.of("cue SKY", "sky Bearer 400"), f.did);
            // A stop gives everybody their own sky back.
            shown.ticks(5);
            f.did.clear();
            shown.bonds.stop();
            assertEquals(List.of("sky Bearer null"), f.did);
            waits.run();
        }
    }

    // ------------------------------------------------------------------ tint

    /** Every depth the player's sight was set to since the last look, in thousandths; what else was done stays. */
    private static List<Long> tints(Fixture f) {
        var values = f.did.stream().filter(line -> line.startsWith("tint Bearer ") && !line.endsWith("null")).map(line -> Long.parseLong(line.substring(12))).toList();
        f.did.removeIf(line -> line.startsWith("tint Bearer ") && !line.endsWith("null"));
        return values;
    }
    @Test void theEdgesOfSightReddenForTheirHolderAloneComeAndGoGentlyAndAreSetAgainEveryTick() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var act = act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "clear", "5");
            assertEquals(40 + 5, act.ticks());
            assertEquals(List.of(), f.did);
            act.commit().run();
            assertEquals(List.of(), f.did);
            assertNull(act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "deep", "5"), "one is on their sight already");
            // It comes over a little more than half a second, never at once.
            shown.ticks(Bonds.TINT_EASE);
            var rising = tints(f);
            assertEquals(Bonds.TINT_EASE, rising.size());
            assertTrue(rising.getFirst() > 0 && rising.getFirst() < 30, "it begins faintly: " + rising);
            for (int at = 1; at < rising.size(); at++) assertTrue(rising.get(at) > rising.get(at - 1), rising.toString());
            assertEquals(550L, rising.getLast());
            assertEquals(List.of("cue TINT"), f.did);
            f.did.clear();
            // It stays, and is set again every tick: how red a border shows depends on where its player stands.
            shown.ticks(100 - Bonds.TINT_EASE - 1);
            assertEquals(java.util.Collections.nCopies(100 - Bonds.TINT_EASE - 1, 550L), tints(f));
            assertEquals(List.of(), f.did);
            // It runs out: it goes as it came, and only then is the border the world's own again.
            shown.ticks(Bonds.TINT_EASE - 1);
            var falling = tints(f);
            assertEquals(Bonds.TINT_EASE - 1, falling.size());
            for (int at = 1; at < falling.size(); at++) assertTrue(falling.get(at) < falling.get(at - 1), falling.toString());
            assertEquals(List.of(), f.did);
            assertFalse(shown.bonds.tinted(body.player), "another may begin while this one goes");
            shown.ticks(1);
            assertEquals(List.of("tint Bearer null", "cue TINT_OVER"), f.did);
            f.did.clear();
            shown.ticks(40);
            assertEquals(List.of(), f.did);
            assertEquals(List.of(), f.asked, "nothing in the world changes, so nobody is asked");

            // Whoever dies or goes to another world has the world's own border back at once.
            act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "deep", "30").commit().run();
            shown.ticks(20);
            f.did.clear();
            // A death is told here before anybody knows whether it takes place: one that another plugin calls off leaves the red as it is.
            shown.bonds.ended(body.player);
            assertEquals(List.of(), f.did);
            assertTrue(shown.bonds.tinted(body.player));
            shown.bonds.sightEnded(body.player);
            assertEquals(List.of("tint Bearer null"), f.did);
            assertFalse(shown.bonds.tinted(body.player));
            f.did.clear();
            shown.ticks(40);
            assertEquals(List.of(), f.did);
        }
    }

    @Test void aTintThatIsWornLastsWhileItIsWornTheLastPutOnHasItsWayAndABorderThatIsNotOursIsLeftAlone() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var tint = f.registry.verbs().get("tint");
            var worn = tint.keep(null, body.player, tint.skill().settled(List.of("faint", "10")));
            assertEquals("tint", worn.key());
            assertEquals(0.3, worn.strength());
            Runnable off = worn.begin().get();
            shown.ticks(400);
            assertEquals(300L, tints(f).getLast());
            assertEquals(List.of("cue TINT"), f.did, "it does not run out");
            f.did.clear();
            assertFalse(shown.bonds.tinted(body.player), "what is worn is no tint that runs out");
            assertEquals(0.3, shown.bonds.keptTint(body.player));
            assertNull(act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "faint", "3"), "no fainter than what is worn: that would be paid for and change nothing");
            // One that runs out, and deeper, has its way meanwhile; afterwards what is worn is still there.
            act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "deep", "3").commit().run();
            shown.ticks(30);
            assertEquals(800L, tints(f).getLast());
            shown.ticks(60);
            assertEquals(300L, tints(f).getLast());
            assertEquals(List.of(), f.did, "it never left their sight, so nothing begins or ends");
            // A second item: the one put on last has its way, and each takes back only its own.
            Runnable deep = tint.keep(null, body.player, tint.skill().settled(List.of("deep", "10"))).begin().get();
            shown.ticks(30);
            assertEquals(800L, tints(f).getLast());
            deep.run(); deep.run();
            shown.ticks(30);
            assertEquals(300L, tints(f).getLast());
            // Somebody else gives them a border while ours is shown: it is theirs, and ours is not taken back over it.
            shown.tintTaken = true;
            shown.ticks(40);
            assertEquals(List.of(), tints(f));
            assertEquals(List.of(), f.did, "nothing is set and nothing is taken back");
            assertNull(act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "deep", "3"), "nor is one begun over theirs");
            // Theirs is the world's again: what is worn comes back.
            shown.tintTaken = false;
            shown.ticks(1 + Bonds.TINT_EASE);
            assertEquals(300L, tints(f).getLast());
            assertEquals(List.of("cue TINT"), f.did);
            f.did.clear();
            // The world's border begins to move: that is the game's to show. Ours gives way at once, none is begun or paid for meanwhile, and what is worn comes again once the world's stands.
            shown.borderMoves = true;
            shown.ticks(30);
            assertEquals(List.of(), tints(f));
            assertEquals(List.of("tint Bearer null"), f.did, "given back once, and nothing set while it moves");
            assertNull(act(f, "tint", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "deep", "3"), "nor is one begun that could not be shown");
            f.did.clear();
            shown.borderMoves = false;
            shown.ticks(1 + Bonds.TINT_EASE);
            assertEquals(300L, tints(f).getLast());
            assertEquals(List.of("cue TINT"), f.did);
            f.did.clear();
            // The dead see nothing; alive again and still wearing it, it comes back.
            body.dead = true;
            shown.bonds.sightEnded(body.player);
            shown.ticks(20);
            assertEquals(List.of("tint Bearer null"), f.did);
            f.did.clear();
            body.dead = false;
            shown.ticks(1 + Bonds.TINT_EASE);
            assertEquals(300L, tints(f).getLast());
            f.did.clear();
            // Taken off: it goes as it came.
            off.run();
            shown.ticks(Bonds.TINT_EASE);
            tints(f);
            assertEquals(List.of("tint Bearer null", "cue TINT_OVER"), f.did);
            f.did.clear();
            // A stop gives everybody the world's own border back.
            Runnable again = worn.begin().get();
            shown.ticks(5);
            f.did.clear();
            shown.bonds.stop();
            assertEquals(List.of("tint Bearer null"), f.did.stream().filter(line -> line.startsWith("tint")).toList());
            again.run();
        }
    }

    // ------------------------------------------------------------------ lantern

    @Test void aLightGoesWithTheHolderIsOnlyShownAndIsTakenBackBehindThem() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var neighbour = f.player("Neighbour", 4, 0);
            shown.viewers.addAll(List.of(body.player, neighbour));
            var act = act(f, "lantern", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "12", "10");
            assertEquals(100 + 2 * 10, act.ticks());
            assertEquals(List.of(), f.did);
            act.commit().run();
            f.sees("cue LIT");
            assertNull(act(f, "lantern", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "12", "10"), "it is lit already");
            shown.ticks(1);
            f.sees("light Bearer 12 @0,65,0", "light Neighbour 12 @0,65,0");
            body.x = 3;
            shown.ticks(1);
            f.sees("real Bearer @0,65,0", "real Neighbour @0,65,0", "light Bearer 12 @3,65,0");
            // Where something else is, no light is shown, and the last one is taken back all the same.
            shown.air = false; body.x = 6;
            shown.ticks(1);
            f.sees("real Bearer @3,65,0");
            assertEquals(0, f.count("light Bearer 12 @6"));
            shown.air = true;
            shown.ticks(1);
            f.sees("light Bearer 12 @6,65,0");
            shown.ticks(195);
            assertEquals(0, f.count("cue DARK"));
            shown.ticks(1);
            f.sees("real Bearer @6,65,0", "cue DARK");
            assertFalse(shown.bonds.lit(body.player));
            assertEquals(List.of(), f.asked, "nothing in the world changes, so nobody is asked");
            assertEquals(0, f.count("Bearer.sendBlockChange"));

            // A review of round 21: a death another plugin calls off leaves the light they had; one that takes place,
            // or another world, ends it and takes its block back.
            act(f, "lantern", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "12", "10").commit().run();
            shown.ticks(1);
            assertTrue(shown.bonds.lit(body.player));
            shown.bonds.ended(body.player);
            assertTrue(shown.bonds.lit(body.player), "whoever lives on keeps their light");
            f.did.clear();
            shown.bonds.died(body.player);
            assertFalse(shown.bonds.lit(body.player));
            f.sees("real Bearer @6,65,0");
            act(f, "lantern", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "12", "10").commit().run();
            shown.ticks(1);
            shown.bonds.elsewhere(body.player);
            assertFalse(shown.bonds.lit(body.player));
            f.did.clear();

            // Kept for as long as the item is worn, and gone when it comes off or its wearer leaves.
            f.did.clear();
            var lantern = f.registry.verbs().get("lantern");
            var worn = lantern.keep(null, body.player, lantern.skill().settled(List.of("9", "60")));
            assertEquals("lantern", worn.key());
            Runnable off = worn.begin().get();
            shown.ticks(400);
            f.sees("cue LIT", "light Bearer 9 @6,65,0");
            assertEquals(0, f.count("cue DARK"), "it does not run out");
            off.run();
            shown.ticks(1);
            f.sees("real Bearer @6,65,0", "cue DARK");
            // Two worn items that keep a light: the brighter has its way, and each takes back only its own.
            f.did.clear();
            Runnable bright = lantern.keep(null, body.player, lantern.skill().settled(List.of("13", "60"))).begin().get();
            Runnable dim = worn.begin().get();
            shown.ticks(1);
            f.sees("light Bearer 13 @6,65,0");
            assertEquals(0, f.count("light Bearer 9 "), "the later one is dimmer and does not win");
            dim.run();
            shown.ticks(1);
            assertEquals(0, f.count("cue DARK"), "the brighter one is still worn");
            bright.run(); bright.run();
            shown.ticks(1);
            f.sees("cue DARK");
            worn.begin().get();
            shown.ticks(1);
            f.did.clear();
            shown.bonds.gone(body.player);
            f.sees("real Neighbour @6,65,0");
        }
    }

    // ------------------------------------------------------------------ strew

    @Test void aFoundThingIsOnTheHoldersOwnLocatorBarForAWhileAndGoesWithACreature() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            shown.dot = f.creature("dot", org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, 0, 0, "isValid", now(() -> shown.dotThere));
            var act = act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(20, 0), null, Sense.Reach.TOWARD, "red", "30");
            assertNotNull(act);
            assertEquals(40 + 30, act.ticks(), "a tick of recovery for each second it lasts");
            assertFalse(act.show(), "it is of use, so it costs");
            assertEquals(List.of(), f.asked, "nothing is done to the thing, so nobody is asked");
            assertEquals(List.of(), f.did, "nothing before it is done");
            act.commit().run();
            f.sees("dot Bearer red @20,64,0", "cue MARKED");
            shown.ticks(1);
            assertEquals(0, f.count("shine"), "a thing only just made shows nowhere yet");
            shown.ticks(1);
            f.sees("shine 512");
            assertNull(act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(21, 0), null, Sense.Reach.TOWARD, "red", "30"), "what the bar shows already is not put on it again");

            // Another thing takes its place, and the going of the first is not shown.
            f.did.clear();
            act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(40, 0), null, Sense.Reach.TOWARD, "blue", "30").commit().run();
            assertEquals(List.of("undot", "dot Bearer blue @40,64,0", "cue MARKED"), f.did);
            shown.ticks(599);
            assertEquals(0, f.count("cue MARK_OVER"));
            assertEquals(1, f.count("shine"));
            shown.ticks(1);
            f.sees("undot", "cue MARK_OVER");
            assertEquals(0, f.count("move"), "a place stays where it is");

            // A creature the holder met is followed wherever it goes, and the mark ends with it.
            double[] cowAt = {5};
            boolean[] alive = {true}, there = {true};
            var cow = f.creature("cow", Cow.class, EntityType.COW, 5, 0, "getLocation", now(() -> new Location(f.world, cowAt[0], 64, 0)), "isValid", now(() -> alive[0] && there[0]), "isDead", now(() -> !alive[0]));
            f.did.clear();
            act(f, "beacon", body.player, CLICK, thing(5, 0), cow, Sense.Reach.MET, "green", "60").commit().run();
            f.sees("dot Bearer green @5,64,0");
            assertNull(act(f, "beacon", body.player, CLICK, thing(5, 0), cow, Sense.Reach.MET, "green", "60"), "the same creature is on the bar already");
            cowAt[0] = 9;
            shown.ticks(5);
            f.sees("move @9,64,0");
            assertEquals(List.of(), f.asked);
            // Where the world sleeps about it, it stays where it was last known, and is followed again when the world wakes.
            there[0] = false; cowAt[0] = 30; f.did.clear();
            shown.ticks(10);
            assertEquals(List.of(), f.did, "neither moved nor over");
            there[0] = true;
            shown.ticks(5);
            f.sees("move @30,64,0");
            // Put away and taken out again, the world has another body for the same creature: that one is followed.
            there[0] = false;
            shown.again = f.creature("cow again", Cow.class, EntityType.COW, 50, 0);
            shown.ticks(5);
            f.sees("move @50,64,0");
            assertNull(act(f, "beacon", body.player, CLICK, thing(50, 0), shown.again, Sense.Reach.MET, "green", "60"), "and is the one on the bar");
            shown.again = null; there[0] = true;
            act(f, "beacon", body.player, CLICK, thing(5, 0), cow, Sense.Reach.MET, "green", "60").commit().run();
            alive[0] = false;
            f.did.clear();
            shown.ticks(1);
            assertEquals(List.of("undot", "cue MARK_OVER"), f.did);

            // Where no locator bar shows anything there is nothing to put on it, and whoever leaves takes their mark along.
            shown.bar = false;
            assertNull(act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(20, 0), null, Sense.Reach.TOWARD, "red", "30"));
            shown.bar = true;
            act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(20, 0), null, Sense.Reach.TOWARD, "red", "30").commit().run();
            f.did.clear();
            shown.bonds.gone(body.player);
            f.sees("undot");
            // And whoever dies: a death that stands ends it.
            act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(20, 0), null, Sense.Reach.TOWARD, "red", "30").commit().run();
            f.did.clear();
            shown.bonds.ended(body.player);
            f.sees("undot");
            var beacon = f.registry.verbs().get("beacon");
            assertEquals("puts it on your locator bar in red for 30 s", beacon.says(List.of("red", "30"), false, false));
            assertEquals("Red Bearing", beacon.noun(List.of("red", "30")));
            assertFalse(beacon.skill().reaches().contains(Sense.Reach.HOLDER), "nobody is put on their own bar");
        }
    }

    /** Found by a review, 2026-12-28: a thing only lives where the world is awake, and one that does not live is on nobody's bar. */
    @Test void aMarkOutlastsTheSleepOfTheWorldAboutItAndLeavesNothingStanding() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            shown.dot = f.creature("dot", org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, 0, 0, "isValid", now(() -> shown.dotThere));
            // The world is awake within twenty blocks of the holder and asleep beyond.
            shown.lively = at -> Math.abs(at.getX() - body.x) <= 20;
            act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(10, 0), null, Sense.Reach.TOWARD, "red", "120").commit().run();
            f.sees("dot Bearer red @10,64,0");
            shown.ticks(5);
            assertEquals(0, f.count("move"), "in the thing itself while the world is awake there");
            // The holder walks off. The thing is where the world sleeps now: the dot stands on the way to it, sixteen blocks from them.
            body.x = -40; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("move @-24,64,0"), f.did, "and the mark is not over");
            body.x = -60; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("move @-44,64,0"), f.did, "it goes along with them");
            // They are gone in one step and the world sleeps where the dot stood: it is put out of the world there and made anew near them.
            body.x = -400; shown.dotThere = false; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("undot", "dot Bearer red @-384,64,0"), f.did, "what stood there is not left to wake later");
            shown.ticks(2);
            f.sees("shine 512");
            // Back at the thing, the dot stands in it again.
            body.x = 0; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("move @10,64,0"), f.did);
            // What stands is put out of the world whether or not the world is awake about it.
            shown.dotThere = false; f.did.clear();
            shown.bonds.ended(body.player);
            f.sees("undot");

            // A mark asked for where the world sleeps stands near its holder from the first.
            f.did.clear();
            act(f, "beacon", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(100, 0), null, Sense.Reach.TOWARD, "red", "60").commit().run();
            f.sees("dot Bearer red @16,64,0");

            // Found by a second review, 2026-12-28. Where the world is awake about the thing but its holder is too far for a dot
            // there to show (somebody else is near it), the dot stands near the holder as well.
            shown.lively = at -> true; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("shine 512", "move @100,64,0"), f.did, "it shows two ticks after it was made; awake and near enough, it stands in the thing");
            body.x = -400; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("move @-384,64,0"), f.did, "five hundred blocks off: sixteen from the holder");
            // Where the world is awake nowhere about the holder for a moment, the dot stays where it stood and never goes to
            // the holder's own place, where it would point nowhere.
            shown.lively = at -> false; body.x = -500; f.did.clear();
            shown.ticks(10);
            assertEquals(List.of(), f.did);
            // A dot that could not be brought somewhere is not taken to stand there: it is tried again.
            shown.lively = at -> true; shown.moves = false;
            shown.ticks(5);
            shown.moves = true; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("move @-484,64,0"), f.did);
            // Where none can be made anew at this moment, the mark is kept and it is tried again until there is one.
            shown.dotThere = false; var dot = shown.dot; shown.dot = null; f.did.clear();
            shown.ticks(10);
            assertEquals(List.of("undot"), f.did, "the one the world put to sleep is out of it, and the mark is not over");
            shown.dot = dot; f.did.clear();
            shown.ticks(5);
            assertEquals(List.of("dot Bearer red @-484,64,0"), f.did);
            shown.ticks(2);
            f.sees("shine 512");
            shown.bonds.stop();
        }
    }

    /** Found by a review, 2026-12-28: nobody learns from an item where somebody is who hid, and the game takes a hidden player off its own bars. */
    @Test void whoeverHidesIsOnNoBar() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            shown.dot = f.creature("dot", org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, 0, 0, "isValid", now(() -> shown.dotThere));
            var other = f.player("Other", 4, 0);
            boolean[] hid = {false};
            shown.hidden = thing -> thing == other && hid[0];
            act(f, "beacon", body.player, AbilityTrigger.ON_STRIKE, thing(4, 0), other, Sense.Reach.MET, "red", "60").commit().run();
            f.sees("dot Bearer red @4,64,0");
            shown.ticks(3);
            hid[0] = true; f.did.clear();
            shown.ticks(1);
            assertEquals(List.of("undot", "cue MARK_OVER"), f.did, "over in the tick after they hid");
            assertNull(act(f, "beacon", body.player, AbilityTrigger.ON_STRIKE, thing(4, 0), other, Sense.Reach.MET, "red", "60"), "and not begun while they hide");
        }
    }

    @Test void whoeverIsHushedIsUnheardWhileItLastsOrForAsLongAsAnItemKeepsItUp() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var id = body.player.getUniqueId();
            var act = act(f, "hush", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "10");
            assertNotNull(act);
            assertEquals(100 + 2 * 10, act.ticks());
            assertEquals(List.of(), f.asked, "nothing is done to anybody, so nobody is asked");
            assertFalse(shown.bonds.hushed(id), "nothing changes before the act is committed");
            act.commit().run();
            assertTrue(shown.bonds.hushed(id), "from the moment it begins");
            assertNull(act(f, "hush", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "10"), "one at a time");
            shown.ticks(1);
            assertEquals(List.of("cue HUSHED"), f.did);
            f.did.clear();
            shown.ticks(198);
            assertTrue(shown.bonds.hushed(id));
            assertEquals(List.of(), f.did);
            shown.ticks(1);
            assertFalse(shown.bonds.hushed(id), "ten seconds from when it began");
            assertEquals(List.of("cue HUSH_OVER"), f.did);
            f.did.clear();

            // Worn: for as long as it is worn, and a second item adds nothing but its own taking back.
            var hush = f.registry.verbs().get("hush");
            var worn = hush.keep(null, body.player, hush.skill().settled(List.of("10")));
            assertEquals("hush", worn.key());
            Runnable first = worn.begin().get(), second = worn.begin().get();
            shown.ticks(400);
            assertTrue(shown.bonds.hushed(id));
            assertEquals(List.of("cue HUSHED"), f.did, "said once");
            assertNull(act(f, "hush", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "10"), "nothing to add to what is worn");
            first.run(); first.run();
            shown.ticks(1);
            assertTrue(shown.bonds.hushed(id), "the other still keeps it, and taking one back twice takes back one");
            f.did.clear();
            second.run();
            assertFalse(shown.bonds.hushed(id));
            shown.ticks(1);
            assertEquals(List.of("cue HUSH_OVER"), f.did);

            // Another world changes nothing about it, and neither does a death another plugin called off (a review found
            // that both ended it without a word, with its holder alive and thinking themselves unheard).
            act(f, "hush", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "60").commit().run();
            shown.ticks(1);
            f.did.clear();
            shown.bonds.ended(body.player);
            shown.ticks(1);
            assertTrue(shown.bonds.hushed(id), "what ends at another world's edge or at a death that may be called off does not end a hush");
            assertEquals(List.of(), f.did);
            // Whoever dies is heard no less than anybody: what runs out is over, and nothing is shown for it.
            body.dead = true;
            assertFalse(shown.bonds.hushed(id), "not while they are dead");
            shown.bonds.died(body.player);
            body.dead = false;
            shown.ticks(1);
            assertFalse(shown.bonds.hushed(id), "and not after");
            assertEquals(List.of(), f.did, "nothing is said to the dead");
            assertNotNull(act(f, "hush", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "10"), "and it can be begun again");
            // What an item keeps is there again when they are back.
            Runnable kept = worn.begin().get();
            shown.ticks(1);
            f.did.clear();
            body.dead = true;
            shown.bonds.died(body.player);
            shown.ticks(1);
            body.dead = false;
            shown.ticks(1);
            assertTrue(shown.bonds.hushed(id));
            assertEquals(List.of("cue HUSHED"), f.did, "said again when they are back, and not said to be over while they were dead");
            kept.run();
        }
    }

    /**
     * Round 18. The health of a creature met stands at the top of the holder's screen: it follows the creature's
     * health, empties when it dies, and goes when its time is up or the creature is out of sight. Nobody is asked.
     */
    @Test void aCreaturesHealthStandsAtTheTopOfTheScreenAndGoesWithItsTimeOrTheCreature() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var gauge = f.registry.verbs().get("gauge");
            assertEquals(java.util.Set.of(Sense.Reach.MET), gauge.skill().reaches());
            assertEquals("shows you its health as a bar at the top of your screen for 20 s", gauge.says(List.of("20"), false, false));
            assertEquals("Gauge", gauge.noun(List.of("20")));
            assertEquals(List.of("5"), gauge.skill().settled(List.of("600")), "a length it cannot have is its shortest");
            assertFalse(gauge.skill().keeps() || gauge.skill().show());
            assertTrue(gauge.once(), "one bar for one holder: a second in the same ability is not done and not paid for");

            boolean[] dead = {false}, there = {true};
            double[] at = {2};
            var sheep = f.creature("sheep", Sheep.class, EntityType.SHEEP, 2, 0, "isDead", now(() -> dead[0]), "isValid", now(() -> there[0]),
                    "getLocation", now(() -> new Location(f.world, at[0], 64, 0)), "getHeight", 1.3);
            shown.hale.put(sheep, 0.75);
            var act = act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "20");
            assertEquals(40 + 20, act.ticks(), "a base and a tick for every second it lasts");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            act.commit().run();
            assertEquals(List.of("gauge sheep 75", "cue GAUGED"), f.did);
            assertEquals(List.of(), f.asked, "nothing is done to the creature, so nobody is asked: not after a blow");
            assertNull(act(f, "gauge", body.player, CLICK, thing(2, 0), sheep, Sense.Reach.MET, "20"), "what the bar shows already is not shown again");
            assertEquals(List.of(), f.asked, "nor after a click");
            f.did.clear();

            // It follows the creature's health, and says nothing while that does not change.
            shown.ticks(10);
            assertEquals(List.of(), f.did);
            shown.hale.put(sheep, 0.3);
            shown.ticks(2);
            assertEquals(List.of("gauge sheep 30"), f.did);
            f.did.clear();

            // Another creature takes the bar over, and the first may be read again afterwards.
            var pig = small(f, "pig", Sheep.class, EntityType.PIG, body, 0.9, 0.9);
            act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), pig, Sense.Reach.MET, "5").commit().run();
            assertEquals(List.of("gauge pig 100", "cue GAUGED"), f.did);
            f.did.clear();
            shown.ticks(5 * 20 - 1);
            assertEquals(List.of(), f.did);
            shown.ticks(1);
            assertEquals(List.of("ungauge"), f.did, "its time is up");
            f.did.clear();

            // A creature that dies: the bar empties, stands a moment, and goes.
            act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "60").commit().run();
            f.did.clear();
            dead[0] = true; there[0] = false;
            shown.ticks(1);
            assertEquals(List.of("gauge sheep 0"), f.did);
            assertNull(act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "60"), "the dead are not read");
            f.did.clear();
            shown.ticks(Bonds.GAUGE_LINGERS - 1);
            assertEquals(List.of(), f.did);
            shown.ticks(1);
            assertEquals(List.of("ungauge"), f.did);
            f.did.clear(); dead[0] = false; there[0] = true;

            // Out of sight is out of the bar: too far off, hidden, put away by the world, or the holder gone elsewhere.
            for (Runnable away : List.<Runnable>of(() -> at[0] = Bonds.GAUGED_WITHIN + 3, () -> shown.hidden = thing -> thing == sheep, () -> there[0] = false, () -> shown.bonds.ended(body.player))) {
                act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "60").commit().run();
                f.did.clear();
                away.run();
                shown.ticks(1);
                assertEquals(List.of("ungauge"), f.did);
                assertNull(shown.gauged);
                at[0] = 2; shown.hidden = thing -> false; there[0] = true; f.did.clear();
            }
            at[0] = Bonds.GAUGED_WITHIN + 3;
            assertNull(act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "60"), "not from farther off than anybody makes a creature out");
            at[0] = 2; shown.hidden = thing -> thing == sheep;
            assertNull(act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "60"), "nothing of a creature the holder is to learn nothing of");
            shown.hidden = thing -> false;

            // Never another player's, never the holder's own, and nothing that is no creature.
            var other = f.player("Other", 2, 0);
            assertNull(act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), other, Sense.Reach.MET, "20"), "how another player fares is theirs to tell");
            assertNull(act(f, "gauge", body.player, AbilityTrigger.ON_STRIKE, SELF, body.player, Sense.Reach.MET, "20"));
            assertNull(act(f, "gauge", body.player, CLICK, thing(5, 0), f.block("stone", Material.STONE, 5, 0), Sense.Reach.MET, "20"));
            assertEquals(List.of(), f.did);
        }
    }

    /**
     * Round 18. Fires near the holder go out, each asked about as a block the holder would break; where nothing
     * burns, or nothing they may touch, nothing is done or spent.
     */
    @Test void firesNearTheHolderGoOutOnlyWhereTheirKeeperAllows() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var douse = f.registry.verbs().get("douse");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), douse.skill().reaches());
            assertEquals("puts out the fires within 3 blocks of you", douse.says(List.of("3"), true, false));
            assertEquals("Dousing", douse.noun(List.of("3")));
            assertEquals(List.of("2"), douse.skill().settled(List.of("40")), "a reach it cannot have is its nearest");
            assertEquals(List.of("6"), douse.skill().settled(List.of("6")), "and six blocks is its widest");
            assertFalse(douse.skill().keeps() || douse.skill().show());
            assertTrue(douse.once(), "a second in the same ability would find the fires out already");

            assertNull(act(f, "douse", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "3"), "nothing burns: nothing is done or spent");
            assertEquals(3, shown.looked);
            assertEquals(List.of(), f.asked);

            for (int at = 1; at <= 3; at++) shown.fires.add(f.block("fire " + at, Material.FIRE, at, 0));
            var act = act(f, "douse", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "3");
            assertEquals(100 + 20 * 3, act.ticks(), "a base and a second for every block of reach");
            assertEquals(List.of("break", "break", "break"), f.asked, "each fire is asked about as a block the holder would break, not as a fire they would light");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            // One of them went out by itself meanwhile: the others are put out, and it shows once.
            shown.cold.add(shown.fires.get(1));
            act.commit().run();
            assertEquals(List.of("douse fire 1", "douse fire 3", "cue DOUSED"), f.did);
            f.did.clear(); f.asked.clear();

            // Where the ground is somebody else's the fire is theirs, and nothing is spent on it.
            f.allow = false;
            assertNull(act(f, "douse", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "3"));
            assertEquals(3, f.asked.size());
            f.allow = true; f.asked.clear();

            // Every one of them went out meanwhile: nothing is shown.
            shown.cold.addAll(shown.fires);
            act(f, "douse", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "3").commit().run();
            assertEquals(List.of(), f.did);
            body.dead = true;
            assertNull(act(f, "douse", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "3"));
            body.dead = false;
        }
    }

    /**
     * Round 19. Dry farmland near the holder is watered, each plot asked about as a block the holder would change;
     * where nothing is dry, or nothing they may touch, nothing is done or spent.
     */
    @Test void dryFarmlandNearTheHolderIsWateredOnlyWhereItsKeeperAllows() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var soak = f.registry.verbs().get("soak");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), soak.skill().reaches());
            assertEquals("waters the farmland within 2 blocks of you", soak.says(List.of("2"), true, false));
            assertEquals("waters the farmland within 1 block of you", soak.says(List.of("1"), true, false));
            assertEquals("Watering", soak.noun(List.of("2")));
            assertEquals(List.of("1"), soak.skill().settled(List.of("40")), "a reach it cannot have is its nearest");
            assertEquals(List.of("4"), soak.skill().settled(List.of("4")), "and four blocks is its widest");
            assertFalse(soak.skill().keeps() || soak.skill().show());
            assertTrue(soak.once(), "a second in the same ability would find the plots wet already");

            assertNull(act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2"), "nothing is dry: nothing is done or spent");
            assertEquals(2, shown.looked);
            assertEquals(List.of(), f.asked);

            for (int at = 1; at <= 3; at++) shown.plots.add(f.block("plot " + at, Material.FARMLAND, at, 0));
            var act = act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2");
            assertEquals(60 + 20 * 2, act.ticks(), "a base and a second for every block of reach");
            assertEquals(List.of("change", "change", "change"), f.asked, "each plot is asked about as a block the holder would change");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            // One of them got wet by itself meanwhile: the others are watered, and it shows once.
            shown.wet.add(shown.plots.get(1));
            act.commit().run();
            assertEquals(List.of("soak plot 1", "soak plot 3", "cue SOAKED"), f.did);
            f.did.clear(); f.asked.clear();

            // Only some of the field is the holder's to touch: those plots are watered and the others are left.
            f.guards = (kind, about) -> !String.valueOf(about).equals("plot 3");
            shown.wet.clear();
            act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2").commit().run();
            assertEquals(List.of("soak plot 1", "soak plot 2", "cue SOAKED"), f.did);
            f.did.clear(); f.asked.clear();

            // Where the ground is somebody else's the field is theirs, and nothing is spent on it.
            f.guards = (kind, about) -> false;
            assertNull(act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2"));
            assertEquals(3, f.asked.size());
            f.guards = (kind, about) -> true; f.asked.clear();

            // Every one of them got wet meanwhile: nothing is shown.
            shown.wet.addAll(shown.plots);
            act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2").commit().run();
            assertEquals(List.of(), f.did);
            body.dead = true;
            assertNull(act(f, "soak", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "2"));
            body.dead = false;
        }
    }

    /**
     * Round 19. A creature that a hand with dye could colour takes a colour: asked about as a helping hand, never
     * done to a player or to what cannot be dyed, and never to what has that colour already.
     */
    @Test void aCreatureTakesAColourOnlyWhereAHandWithDyeCouldGiveItOne() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var dye = f.registry.verbs().get("dye");
            assertEquals(java.util.Set.of(Sense.Reach.MET), dye.skill().reaches());
            assertEquals("dyes its wool, or the collar of a pet of yours, light blue", dye.says(List.of("light_blue"), false, false));
            assertEquals("Light Blue Dye", dye.noun(List.of("light_blue")));
            assertEquals("Red Dye", dye.noun(List.of("red")));
            assertEquals(List.of("white"), dye.skill().settled(List.of("mauve")), "a colour the game has not is its first");
            assertEquals(16, dye.skill().dials().get(0).words().size(), "every colour of the game's dyes");
            assertFalse(dye.skill().keeps() || dye.skill().show());
            assertTrue(dye.once(), "a second in the same ability would dye over the first, which would have been paid for");

            var sheep = f.creature("sheep", Sheep.class, EntityType.SHEEP, 2, 0, "isValid", true, "getLocation", new Location(f.world, 2, 64, 0), "getHeight", 1.3);
            var cow = f.creature("cow", Cow.class, EntityType.COW, 2, 0, "isValid", true);
            var other = f.player("Other", 2, 0, "isValid", true);
            shown.coloured.put(sheep, "white");

            assertNull(act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), cow, Sense.Reach.MET, "red"), "nothing a dye would take on");
            assertNull(act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), other, Sense.Reach.MET, "red"), "never a player");
            assertNull(act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "white"), "the colour it has already");
            assertEquals(List.of(), f.asked, "and nobody is asked about what would not be done anyway");

            var act = act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "red");
            assertEquals(40, act.ticks());
            assertEquals(List.of("tend"), f.asked, "asked about as a helping hand");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            act.commit().run();
            assertEquals(List.of("dye sheep red", "cue DYED"), f.did);
            f.did.clear(); f.asked.clear();
            assertNull(act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "red"), "red already: nothing is spent");

            // A blow the game let pass needs no second leave.
            assertNotNull(act(f, "dye", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), sheep, Sense.Reach.MET, "blue"));
            assertEquals(List.of(), f.asked);

            // Somebody else's flock stays the colour it is.
            f.allow = false;
            assertNull(act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "blue"));
            assertEquals(List.of("tend"), f.asked);
            f.allow = true; f.asked.clear();

            // It took that colour by another hand between the weighing and the doing: nothing is done or shown.
            act = act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "blue");
            shown.coloured.put(sheep, "blue");
            act.commit().run();
            assertEquals(List.of(), f.did);

            // Another plugin would not have it dyed: nothing is shown.
            act = act(f, "dye", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), sheep, Sense.Reach.MET, "green");
            shown.dyes = false;
            act.commit().run();
            assertEquals(List.of(), f.did);
            assertEquals("blue", shown.coloured.get(sheep));
        }
    }

    /**
     * Round 19. A camp is made only when asked for by a click, only on ground to wake on unharmed, and only where the
     * holder may be. Whoever dies before its time is up wakes there once; asking where they would wake uses nothing up.
     */
    @Test void aCampIsWokenAtOnceAndOnlyWhileItsTimeIsNotUp() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var camp = f.registry.verbs().get("camp");
            assertEquals(java.util.Set.of(Sense.Reach.ASKED), camp.skill().reaches());
            assertEquals("makes camp where you stand for 20 min, where you wake once should you die", camp.says(List.of("20"), true, false));
            assertFalse(camp.says(List.of("20"), true, false).contains(":"), "an item's line is 'occasion: what it does', and takes no second colon");
            assertEquals("Camp", camp.noun(List.of("20")));
            assertEquals(List.of("5"), camp.skill().settled(List.of("600")), "a length it cannot have is its shortest");
            assertFalse(camp.skill().keeps() || camp.skill().show());
            assertTrue(camp.once(), "one camp for one holder");
            var holder = new Sense.Place(Sense.Origin.HOLDER, List.of());
            assertTrue(camp.skill().can(holder, AbilityTrigger.ON_BLOCK_INSPECT));
            for (var unasked : List.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_WORLD_SCAN, Sense.WORN))
                assertFalse(camp.skill().can(holder, unasked), "never by itself: " + unasked);

            assertNull(act(f, "camp", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "5"), "not for a reach it does not have");
            shown.afoot = false;
            assertNull(act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5"), "not in the air, in the water or in a saddle");
            shown.afoot = true; shown.restful = false;
            assertNull(act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5"), "not where waking would hurt");
            shown.restful = true;
            assertEquals(List.of(), f.asked, "and nobody is asked about what would not be done anyway");
            f.allow = false;
            assertNull(act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5"), "not on ground that is somebody else's");
            assertEquals(List.of("change"), f.asked, "asked about as something set down by hand, which is refused in adventure mode too");
            f.allow = true; f.asked.clear();
            assertNull(shown.bonds.waking(body.player), "no camp: the game's own place");

            body.x = 3;
            var act = act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5");
            assertEquals(200 + 10 * 5, act.ticks(), "a base and half a second for every minute it lasts");
            assertEquals(List.of("change"), f.asked);
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            assertNull(shown.bonds.camped(body.player));
            act.commit().run();
            assertEquals(List.of("cue CAMPED"), f.did);
            assertEquals(3, shown.bonds.camped(body.player).getX());
            f.did.clear(); f.asked.clear();

            // Its holder sees where it is while they are near, and nothing is shown from far off.
            body.x = 10;
            shown.ticks(80);
            assertEquals(2, f.did.stream().filter(did -> did.startsWith("wisp")).count(), "a wisp every two seconds: " + f.did);
            f.did.clear();
            body.x = 3 + Bonds.CAMP_SEEN + 1;
            shown.ticks(80);
            assertEquals(List.of(), f.did);

            // Asking where they would wake uses nothing up, and it is asked about as an arrival.
            assertEquals(3, shown.bonds.waking(body.player).getX());
            assertEquals(3, shown.bonds.waking(body.player).getX());
            assertEquals(List.of("enter", "enter"), f.asked);
            f.allow = false;
            assertNull(shown.bonds.waking(body.player), "the ground became somebody else's meanwhile");
            f.allow = true; shown.restful = false;
            assertNull(shown.bonds.waking(body.player), "the ground became lava meanwhile");
            shown.restful = true;
            assertNotNull(shown.bonds.camped(body.player), "and a camp that was not woken at is still there");

            // They wake there: it is used up, and it shows once they are on their feet.
            body.dead = true;
            shown.bonds.ended(body.player);
            assertNotNull(shown.bonds.waking(body.player), "dying does not end it");
            shown.bonds.woke(body.player);
            assertNull(shown.bonds.camped(body.player));
            shown.ticks(3);
            assertEquals(List.of(), f.did, "not before they are up");
            body.dead = false;
            shown.ticks(1);
            assertEquals(List.of("cue WOKE"), f.did);
            shown.ticks(100);
            assertEquals(List.of("cue WOKE"), f.did, "once");
            assertNull(shown.bonds.waking(body.player));
            shown.bonds.woke(body.player);
            shown.ticks(2);
            assertEquals(List.of("cue WOKE"), f.did, "and nothing is shown for a camp that was not there");
            f.did.clear();

            // One that is not used is over when its time is up, and its holder is told.
            body.x = 0;
            act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5").commit().run();
            shown.ticks(5 * 1200 - 100);
            assertNotNull(shown.bonds.camped(body.player), "a hundred ticks before its time is up");
            // A camp made where one is already begins its time anew: the old one's end passes and it stands.
            act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5").commit().run();
            f.did.clear();
            shown.ticks(5 * 1200 - 100);
            assertEquals(List.of(), f.did.stream().filter(did -> !did.startsWith("wisp")).toList(), "the first camp's time has passed and nothing is over");
            assertNotNull(shown.bonds.waking(body.player));
            f.did.clear();
            shown.ticks(120);
            assertEquals(List.of("cue CAMP_OVER"), f.did.stream().filter(did -> !did.startsWith("wisp")).toList());
            assertNull(shown.bonds.camped(body.player));
            assertNull(shown.bonds.waking(body.player));
            f.did.clear();

            // Whoever leaves has no camp when they are back.
            act(f, "camp", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "5").commit().run();
            shown.bonds.gone(body.player);
            assertNull(shown.bonds.camped(body.player));
        }
    }

    /**
     * Round 20. The bells about the holder ring: each asked about as a block the holder would use, none rung before
     * the act is carried out, and nothing spent where none hangs still or none is theirs to ring.
     */
    @Test void theBellsNearTheHolderRingOnlyWhereAHandMayRingThem() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var peal = f.registry.verbs().get("peal");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), peal.skill().reaches());
            assertEquals("rings the bells within 12 blocks of you", peal.says(List.of("12"), true, false));
            assertEquals("Pealing", peal.noun(List.of("12")));
            assertEquals(List.of("4"), peal.skill().settled(List.of("1")), "a reach it cannot have is its nearest");
            assertEquals(List.of("16"), peal.skill().settled(List.of("16")), "and sixteen blocks is its widest");
            assertFalse(peal.skill().keeps() || peal.skill().show());
            assertTrue(peal.once(), "a second in the same ability would find the bells swinging already");

            assertNull(act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12"), "no bell hangs still: nothing is done or spent");
            assertEquals(12, shown.looked);
            assertEquals(List.of(), f.asked);

            for (int at = 1; at <= 3; at++) shown.bells.add(f.block("bell " + at, Material.BELL, at, 0));
            var act = act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12");
            assertEquals(60 + 5 * 12, act.ticks(), "a base and a quarter of a second for every block of reach");
            assertEquals(List.of("use", "use", "use"), f.asked, "each bell is asked about as a block the holder would use");
            assertEquals(List.of(), f.did, "nothing rings before the act is carried out");
            // Another plugin will not have one of them rung: the others ring, and it shows once.
            shown.mute.add(shown.bells.get(1));
            act.commit().run();
            assertEquals(List.of("ring bell 1", "ring bell 3", "cue PEALED"), f.did);
            f.did.clear(); f.asked.clear();

            // Only some of the bells are the holder's to ring.
            f.guards = (kind, about) -> !String.valueOf(about).equals("bell 3");
            shown.mute.clear();
            act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12").commit().run();
            assertEquals(List.of("ring bell 1", "ring bell 2", "cue PEALED"), f.did);
            f.did.clear(); f.asked.clear();

            // Where every bell is somebody else's nothing is spent.
            f.guards = (kind, about) -> false;
            assertNull(act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12"));
            assertEquals(3, f.asked.size());
            f.guards = (kind, about) -> true; f.asked.clear();

            // None of them may be rung after all: nothing is shown.
            shown.mute.addAll(shown.bells);
            act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12").commit().run();
            assertEquals(List.of(), f.did);
            body.dead = true;
            assertNull(act(f, "peal", body.player, AbilityTrigger.ON_NOTICED, SELF, body.player, Sense.Reach.HOLDER, "12"));
            body.dead = false;
        }
    }

    /** Round 20. Sleeplessness is taken off whoever has gone a day or more without sleep, never to below none. */
    @Test void sleeplessNightsAreTakenOffOnlyWhoeverHasSome() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var rest = f.registry.verbs().get("rest");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), rest.skill().reaches());
            assertEquals("takes 1 sleepless night off you", rest.says(List.of("1"), true, false));
            assertEquals("takes 3 sleepless nights off you", rest.says(List.of("3"), true, false));
            assertEquals("Rest", rest.noun(List.of("1")));
            assertEquals(List.of("1"), rest.skill().settled(List.of("9")), "a number of nights it cannot have is its least");
            assertFalse(rest.skill().keeps() || rest.skill().show());
            assertTrue(rest.once(), "a second in the same ability would be a longer one under another name");

            shown.awake = Bonds.NIGHT - 1;
            assertNull(act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "1"), "under a day awake: nothing is done or spent");
            shown.awake = 3 * Bonds.NIGHT + 500;
            var act = act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "1");
            assertEquals(100 + 100, act.ticks(), "a base and five seconds for every night");
            assertEquals(300, act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "2").ticks());
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            assertEquals(List.of(), f.asked, "and nobody's ground is concerned");
            act.commit().run();
            assertEquals(List.of("awake " + (2 * Bonds.NIGHT + 500), "cue RESTED"), f.did);
            f.did.clear();
            // More nights than they have been awake: to none, never to below.
            act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "3").commit().run();
            assertEquals(List.of("awake 0", "cue RESTED"), f.did);
            f.did.clear();
            // They slept between the asking and the doing: nothing is done and nothing shown.
            shown.awake = 2 * Bonds.NIGHT;
            act = act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "1");
            shown.awake = 40;
            act.commit().run();
            assertEquals(List.of(), f.did);
            assertEquals(40, shown.awake);
            shown.awake = 2 * Bonds.NIGHT; body.dead = true;
            assertNull(act(f, "rest", body.player, AbilityTrigger.ON_EAT, SELF, body.player, Sense.Reach.HOLDER, "1"), "the dead are not rested");
            body.dead = false;
        }
    }

    /**
     * Round 20. The holder sits where they stand, only when asked by a click and only from their own feet; and the
     * seat is gone when they get up, when they are hurt, when the time is up, when they die or leave, and when the
     * plugin stops.
     */
    @Test void aSeatIsTakenOnlyWhenAskedAndIsGoneWhenItsSitterRises() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var perch = f.registry.verbs().get("perch");
            assertEquals(java.util.Set.of(Sense.Reach.ASKED), perch.skill().reaches());
            assertEquals("sits you down where you stand until you sneak, for 120 s at most", perch.says(List.of("120"), true, false));
            assertFalse(perch.says(List.of("120"), true, false).contains(":"), "an item's line takes no second colon");
            assertEquals("Seat", perch.noun(List.of("120")));
            assertEquals(List.of("30"), perch.skill().settled(List.of("2")), "a length it cannot have is its shortest");
            assertFalse(perch.skill().keeps() || perch.skill().show());
            assertTrue(perch.once(), "one seat for one holder");
            var holder = new Sense.Place(Sense.Origin.HOLDER, List.of());
            assertTrue(perch.skill().can(holder, AbilityTrigger.ON_BLOCK_INSPECT));
            for (var unasked : List.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_WORLD_SCAN, Sense.WORN))
                assertFalse(perch.skill().can(holder, unasked), "nobody is sat down by itself: " + unasked);

            shown.seat = f.creature("seat", org.bukkit.entity.BlockDisplay.class, EntityType.BLOCK_DISPLAY, 0, 0);
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_HURT, SELF, body.player, Sense.Reach.HOLDER, "30"), "not for a reach it does not have");
            shown.afoot = false;
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"), "not in the air, in the water or in a saddle");
            shown.afoot = true; body.sneaking = true;
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"), "not while sneaking, which would have them up at once");
            body.sneaking = false; body.dead = true;
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"));
            body.dead = false; shown.upright = false;
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"), "not whoever crawls or stands in water: seated, their eyes are lower");
            shown.upright = true;
            assertEquals(List.of(), f.asked, "and nobody is asked about what would not be done anyway");
            // A guard that would have them off any seat here: none is begun or paid for.
            var places = new ArrayList<Object>();
            f.guards = (kind, place) -> { places.add(place); return false; };
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"));
            assertEquals(List.of("sit"), f.asked, "asked as a seat taken, and as nothing done to a block");
            assertEquals(List.of(body.player.getLocation()), places, "about where they stand, which is where the seat will be: not the ground under them and not what they clicked");
            f.guards = (kind, about) -> true; f.asked.clear();

            var act = act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30");
            assertEquals(40 + 30, act.ticks(), "a base and a tick for every second it may last");
            assertEquals(List.of("sit"), f.asked);
            f.asked.clear();
            assertEquals(List.of(), f.did, "nothing happens before the act is carried out");
            act.commit().run();
            assertEquals(List.of("seated", "cue SEATED"), f.did);
            assertTrue(shown.bonds.sitting(body.player));
            assertNull(act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30"), "whoever sits is not sat down again");
            f.did.clear();

            // They got up as off any seat, by sneaking: the seat is gone at the next tick.
            shown.ticks(5);
            assertEquals(List.of(), f.did);
            shown.seated = false;
            shown.ticks(1);
            assertEquals(List.of("unseat", "cue ROSE"), f.did);
            assertFalse(shown.bonds.sitting(body.player));
            f.did.clear();

            // The time is up: thirty seconds and no longer.
            act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "30").commit().run();
            shown.ticks(599);
            assertTrue(shown.bonds.sitting(body.player));
            shown.ticks(1);
            assertEquals(List.of("seated", "cue SEATED", "unseat", "cue ROSE"), f.did);
            f.did.clear();

            // Something hurt them: they are up at the next tick.
            act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300").commit().run();
            shown.ticks(3);
            shown.bonds.hurt(body.player);
            assertTrue(shown.bonds.sitting(body.player), "not within the blow itself");
            shown.ticks(1);
            assertEquals(List.of("seated", "cue SEATED", "unseat", "cue ROSE"), f.did);
            f.did.clear();

            // They died or were taken to another world: the seat is gone at once and nothing is shown to the dead.
            act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300").commit().run();
            shown.bonds.ended(body.player);
            assertEquals(List.of("seated", "cue SEATED", "unseat"), f.did);
            assertFalse(shown.bonds.sitting(body.player));
            f.did.clear();

            // They left: the seat does not stay behind.
            act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300").commit().run();
            shown.bonds.gone(body.player);
            assertEquals(List.of("seated", "cue SEATED", "unseat"), f.did);
            f.did.clear();

            // The game or another plugin will not have them seated: nothing is kept, shown or left behind.
            var refused = act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300");
            shown.seat = null;
            refused.commit().run();
            assertEquals(List.of(), f.did);
            assertFalse(shown.bonds.sitting(body.player));
            shown.seat = f.creature("another seat", org.bukkit.entity.BlockDisplay.class, EntityType.BLOCK_DISPLAY, 0, 0);

            // They began to sneak between the asking and the doing: they are not sat down.
            var late = act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300");
            body.sneaking = true;
            late.commit().run();
            assertEquals(List.of(), f.did);
            body.sneaking = false;

            // The plugin stops: nobody is left on a seat of ours.
            act(f, "perch", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "300").commit().run();
            f.did.clear();
            shown.bonds.stop();
            assertEquals(List.of("unseat"), f.did);
        }
    }

    @Test void aBenchOpensOnlyWhenAskedByAClickAndOnlyBeforeFreeEyes() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var bench = f.registry.verbs().get("bench");
            assertEquals(java.util.Set.of(Sense.Reach.ASKED), bench.skill().reaches());
            // The grammar: at the holder, and only in a sense that answers a click.
            var holder = new Sense.Place(Sense.Origin.HOLDER, List.of());
            assertTrue(bench.skill().can(holder, AbilityTrigger.ON_BLOCK_INSPECT));
            assertTrue(bench.skill().can(holder, AbilityTrigger.ON_ENTITY_INSPECT));
            for (var unasked : List.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_JUMP, AbilityTrigger.ON_WORLD_SCAN, Sense.WORN))
                assertFalse(bench.skill().can(holder, unasked), "never by itself: " + unasked);
            assertFalse(bench.skill().can(new Sense.Place(Sense.Origin.TARGET, List.of()), AbilityTrigger.ON_BLOCK_INSPECT), "and it is done to nothing but the holder");

            var act = act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "loom");
            assertNotNull(act);
            assertEquals(100, act.ticks());
            assertEquals(List.of(), f.did, "nothing opens before the act is committed");
            act.commit().run();
            assertEquals(List.of("bench Bearer loom", "cue BENCH"), f.did);
            assertEquals(List.of(), f.asked, "the holder's own screen: nobody is asked");
            f.did.clear();
            assertNull(act(f, "bench", body.player, AbilityTrigger.ON_STRIKE, SELF, body.player, Sense.Reach.HOLDER, "loom"), "not for a reach it does not have");
            shown.free = false;
            assertNull(act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "loom"), "not over a screen that is open, and it costs nothing then");
            shown.free = true;
            // Free when asked, not when it came to it: nothing opens and nothing is shown.
            var late = act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "workbench");
            shown.free = false;
            late.commit().run();
            assertEquals(List.of(), f.did);
            shown.free = true; shown.opens = false;
            act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "workbench").commit().run();
            assertEquals(List.of(), f.did, "a bench the server did not open is not shown to have opened");
            body.dead = true; shown.opens = true;
            assertNull(act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "workbench"));
            body.dead = false;
            assertTrue(bench.once() && f.registry.verbs().get("hush").once() && f.registry.verbs().get("stride").once(), "one at a time for one body");
            assertFalse(f.registry.verbs().get("show").once());

            // A grindstone gives experience where it is, and ours is where it was opened: it stays there. (A review
            // found that a holder carried on by a boat left the experience behind.) Every other bench goes along.
            act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "grindstone").commit().run();
            assertEquals(List.of("bench Bearer grindstone", "cue BENCH"), f.did);
            f.did.clear();
            body.x = Bonds.GRINDS;
            shown.ticks(3);
            assertEquals(List.of(), f.did, "as far as experience still comes to them");
            body.x = Bonds.GRINDS + 0.5;
            shown.ticks(1);
            assertEquals(List.of("shut grindstone"), f.did, "closed as if they had closed it");
            f.did.clear();
            shown.ticks(3);
            assertEquals(List.of(), f.did, "once");
            body.x = 0;
            act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "grindstone").commit().run();
            shown.bench = null; // they closed it themselves
            shown.ticks(1);
            f.did.clear();
            body.x = 40;
            shown.ticks(3);
            assertEquals(List.of(), f.did, "what they closed themselves is nothing to close");
            act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "workbench").commit().run();
            f.did.clear();
            body.x = 90;
            shown.ticks(3);
            assertEquals(List.of(), f.did, "a workbench goes along");
            body.x = 0; shown.bench = null;
            // A second review: when the plugin stops, a grindstone it opened is closed, since nobody is left to close
            // it when its holder walks on. What the holder closed already, and a bench of another kind, are left alone.
            act(f, "bench", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "grindstone").commit().run();
            f.did.clear();
            shown.bonds.stop();
            assertEquals(List.of("shut grindstone"), f.did.stream().filter(line -> line.startsWith("shut")).toList());
            shown.bench = null;

            assertEquals("opens a loom wherever you stand", bench.says(bench.skill().settled(List.of("loom")), true, false));
            assertEquals("opens a workbench wherever you stand", bench.says(bench.skill().settled(List.of("nonsense")), true, false), "a word that cannot be read is the first of its dial");
            assertEquals("Field Smithy", bench.noun(bench.skill().settled(List.of("smithing"))));
        }
    }

    @Test void wallsAreNotSeenByTheirHolderAloneBlockByBlockAndAreSeenAgain() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            // The holder's eyes are at (0, 65.6, 0) and look along z: the line runs through (0, 65, 1), (0, 65, 2) and on.
            var act = act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "4", "wide", "8");
            assertNotNull(act);
            assertEquals(60 + 4 * 8, act.ticks());
            assertEquals(List.of(), f.asked, "shown only, so nobody is asked");
            assertEquals(List.of(), f.did);
            act.commit().run();
            assertEquals(List.of("cue WINDOW", "unseen Bearer x27"), f.did, "the nearest first: one block to every side of the line");
            shown.ticks(1);
            f.sees("unseen Bearer x9");
            assertEquals(2, f.count("unseen"));
            shown.ticks(2);
            assertEquals(4, f.count("unseen"), "one block deeper each tick");
            shown.ticks(10);
            assertEquals(4, f.count("unseen"), "and no deeper than it is");
            assertNull(act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "4", "wide", "8"), "one at a time");
            shown.ticks(146);
            assertEquals(0, f.count("real"), "eight seconds from when it began");
            shown.ticks(1);
            assertEquals(List.of("real Bearer x9"), f.did.stream().filter(line -> line.startsWith("real")).toList(), "the farthest first");
            shown.ticks(2);
            assertEquals(3, f.count("real"));
            assertEquals(0, f.count("cue WINDOW_OVER"));
            shown.ticks(1);
            f.sees("real Bearer x27", "cue WINDOW_OVER");
            assertEquals(4, f.count("real"));

            // A peephole is the line's own blocks and no more.
            f.did.clear();
            act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "3", "narrow", "3").commit().run();
            shown.ticks(5);
            assertEquals(List.of("unseen Bearer x1", "unseen Bearer x1", "unseen Bearer x1"), f.did.stream().filter(line -> line.startsWith("unseen")).toList());
            shown.ticks(60);
            assertFalse(shown.bonds.windowed(body.player));

            // The moment the holder begins to break a block of it, every block is seen again; a block outside it changes nothing.
            act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "3", "wide", "8").commit().run();
            shown.ticks(1);
            f.did.clear();
            shown.bonds.touched(body.player, new Location(f.world, 0, 65, 9));
            shown.bonds.touched(body.player, new Location(f.world, 2, 65, 1));
            assertEquals(List.of(), f.did);
            // One that is not yet unseen is of it all the same: the next tick would take it.
            shown.bonds.touched(body.player, new Location(f.world, 1.5, 66.5, 4.5));
            assertEquals(List.of("real Bearer x27", "real Bearer x9", "cue WINDOW_OVER"), f.did);
            assertFalse(shown.bonds.windowed(body.player));

            // A block the holder is breaking already stays what it is: their game would stop breaking what it no longer sees.
            shown.digs = new Location(f.world, 0, 65, 1); f.did.clear();
            act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "3", "wide", "3").commit().run();
            assertEquals(List.of("cue WINDOW", "unseen Bearer x26"), f.did);
            shown.digs = null;
            shown.ticks(70);

            // Toward a thing the item found: the walls behind it, from its middle onward the way the holder sees it.
            f.did.clear();
            var found = act(f, "window", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(0, 2), null, Sense.Reach.TOWARD, "9", "wide", "5");
            found.commit().run();
            assertEquals(List.of("cue WINDOW", "unseen Bearer x26"), f.did, "about the first block behind it, and the thing itself stays what it is");
            shown.ticks(20);
            assertEquals(List.of(), f.asked);
            long layers = f.count("unseen");
            assertTrue(layers >= 6 && layers <= 9, "nine blocks deep, and a layer that brings no new block is not sent: " + layers);
            f.did.clear();
            shown.bonds.stop();
            assertEquals(layers, f.count("real"));
            assertEquals(0, f.count("cue WINDOW_OVER"));
        }
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            // Only the blocks at z = 3 are wall: a window five deep finds the nine of them at its second, third and fourth block.
            shown.walls = at -> at.getBlockZ() == 3;
            act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "5", "wide", "3").commit().run();
            shown.ticks(6);
            assertEquals(List.of("unseen Bearer x9"), f.did.stream().filter(line -> line.startsWith("unseen")).toList(), "each block once");
            // Whoever dies sees every block at once.
            f.did.clear();
            shown.bonds.ended(body.player);
            assertEquals(List.of("real Bearer x9"), f.did);
            // What is no wall any more when its turn comes is left alone (found by a review, 2026-12-28): something opened it meanwhile.
            shown.walls = at -> at.getBlockZ() == 4; f.did.clear();
            act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "5", "wide", "3").commit().run();
            shown.walls = at -> false;
            shown.ticks(6);
            assertEquals(0, f.count("unseen"));
            shown.ticks(70);
            assertEquals(0, f.count("real"), "and what was never unseen is not shown again");
            assertNull(act(f, "window", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "6", "wide", "8"), "where there is no wall there is nothing to see through");
            // The thing itself is spared: with nothing else there, there is nothing to see through. Its middle is half a block above where a thing is said to be.
            shown.walls = at -> at.getBlockX() == 0 && at.getBlockY() == 64 && at.getBlockZ() == 2;
            assertNull(act(f, "window", body.player, AbilityTrigger.ON_WORLD_SCAN, thing(0, 2), null, Sense.Reach.TOWARD, "9", "wide", "5"));
            var window = f.registry.verbs().get("window");
            assertEquals("lets you see through the walls before you, 6 blocks deep, for 8 s", window.says(List.of("6", "wide", "8"), true, false));
            assertEquals("opens a peephole through the walls behind it, 3 blocks deep, for 5 s", window.says(List.of("3", "narrow", "5"), false, false));
            assertEquals("Window", window.noun(List.of("6", "wide", "8")));
            assertEquals("Peephole", window.noun(List.of("3", "narrow", "5")));
        }
    }

    @Test void flowersAreShownOnSoilCostNothingAndAreTakenBack() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var act = act(f, "strew", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "poppy");
            assertTrue(act.show(), "only for show");
            assertEquals(0, act.ticks());
            act.commit().run();
            long plants = f.count("plant Bearer poppy");
            assertTrue(plants >= 4 && plants <= 21, "about the holder: " + plants);
            f.sees("cue BLOOM");
            assertEquals(0, f.count("real"));
            shown.ticks(59);
            assertEquals(0, f.count("real"));
            shown.ticks(1);
            assertEquals(plants, f.count("real Bearer"), "each is taken back");
            f.sees("cue WILT");
            assertEquals(List.of(), f.asked);

            f.did.clear();
            shown.soil = false;
            act(f, "strew", body.player, AbilityTrigger.ON_WORLD_SCAN, SELF, body.player, Sense.Reach.HOLDER, "fern").commit().run();
            assertEquals(List.of(), f.did, "nothing grows on stone");
        }
    }

    // ------------------------------------------------------------------ all of them

    @Test void everythingEndsWhenThePluginStops() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var sheep = small(f, "sheep", Sheep.class, EntityType.SHEEP, body, 0.9, 1.3);
            shown.likeness = f.creature("likeness", Mannequin.class, EntityType.PLAYER, 0, 0, "getHeight", 1.8, "getNearbyEntities", List.of(),
                    "isValid", now(() -> f.count("likeness.remove") == 0));
            shown.bonds.carry(body.player, sheep, 400);
            shown.bonds.lure(body.player, body.player.getLocation(), 400);
            shown.bonds.light(body.player, 12, 400);
            shown.bonds.strew(body.player, body.player.getLocation(), "poppy");
            shown.bonds.gather(body.player, body.player.getLocation(), 4, 400);
            shown.ticks(1);
            f.did.clear();
            shown.bonds.stop();
            f.sees("Bearer.removePassenger(sheep)", "likeness.remove()", "real Bearer @0,65,0", "real Bearer @", "cue GATHER_OVER");
            assertNull(Bonds.live());
            assertNull(act(f, "carry", body.player, CLICK, thing(2, 0), sheep, Sense.Reach.MET, "20"), "with nothing running no such verb can do anything");
        }
    }

    @Test void aStartingAbilityThatWasGivenANameKeepsItUntilItsLineChangesIt() throws Exception {
        try (var f = new Fixture()) {
            var names = new java.util.TreeSet<String>();
            for (var starter : f.registry.starters()) {
                if (starter.name() == null) continue;
                names.add(starter.name());
                assertEquals(starter.name(), f.registry.name(starter.sense()));
                assertEquals(starter.name(), GuardedActsTest.evolved(f, starter.sense().encode()).name(), "as an item shows it");
            }
            assertEquals(java.util.Set.of("Shepherd's Shoulders", "Borrowed Legs", "Drover's Line", "Shed Skin", "Second Thoughts", "Falconer's Arrow", "Gravity Well",
                    "Lantern Bearer", "Bloomwalk", "Hawk's Eye", "Noonday Helm", "Parting Shot", "Borrowed Nature", "Family Air",
                    "Open Arms", "Springheel", "Signal Arrow", "Moonstep", "Black Ice", "Longarm", "Wary Eye", "Hunter's Bearing", "Thin Walls",
                    "Goat Path", "Held Breath", "Journeyman's Bench", "Crow's Nest", "Farrier's Eye", "Cold Hearth",
                    "Tocsin", "Nightcap", "Wayside Seat", "Springkeeper", "Deep Pockets", "Ariadne's Thread", "Matchmaker", "Nutshell", "Living Statues",
                    "Dew Step", "Shepherd's Mark", "Wayfarer's Rest", "Pacemaker", "World in Miniature", "Mason's Memory"), names);
            assertEquals("Burden Reflex", f.registry.name(Sense.parse("on_entity_inspect tell target.do-carry-21")), "changed, it is named after what it does");
            assertEquals("Mantle of Light", f.registry.name(Sense.parse("on_worn tell holder.do-lantern-13-60")));
        }
    }
    /**
     * Round 21. A young creature is kept young, or grows on again, only where the game's golden dandelion would do that
     * in a hand, only for a creature the holder may tend, and by the way the ability names.
     */
    @Test void aYoungCreatureIsKeptYoungOrGrowsOnOnlyWhereTheGamesFlowerWould() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var keep = f.registry.verbs().get("keep");
            assertEquals(java.util.Set.of(Sense.Reach.MET), keep.skill().reaches());
            assertEquals("keeps it young if it is young, or lets it grow up again if it was kept so", keep.says(List.of("either"), false, false));
            assertEquals("keeps it young, if it is young and growing", keep.says(List.of("young"), false, false));
            assertEquals("lets it grow up again, if it was kept young", keep.says(List.of("grow"), false, false));
            assertEquals("Dandelion Touch", keep.noun(List.of("either")));
            assertEquals("Lasting Youth", keep.noun(List.of("young")));
            assertEquals("Growing Season", keep.noun(List.of("grow")));
            assertEquals(List.of("either"), keep.skill().settled(List.of("sideways")), "a way there is not is the first");
            assertFalse(keep.skill().keeps() || keep.skill().show());
            assertTrue(keep.once(), "a second in the same ability would undo the first, which would have been paid for");

            var calf = f.creature("calf", Cow.class, EntityType.COW, 2, 0, "isValid", true, "getLocation", new Location(f.world, 2, 64, 0), "getHeight", 0.7);
            var cow = f.creature("cow", Cow.class, EntityType.COW, 2, 0, "isValid", true);
            var other = f.player("Other", 2, 0, "isValid", true);
            shown.young.put(calf, false);

            assertNull(act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), cow, Sense.Reach.MET, "either"), "grown: nothing the flower would do");
            assertNull(act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), other, Sense.Reach.MET, "either"), "never a player");
            assertNull(act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "grow"), "it grows already: nothing to let go");
            assertEquals(List.of(), f.asked, "and nobody is asked about what would not be done anyway");

            var act = act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "young");
            assertEquals(40, act.ticks());
            assertEquals(List.of("tend"), f.asked, "asked about as a helping hand");
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            act.commit().run();
            assertEquals(List.of("keep calf young", "cue KEPT_YOUNG"), f.did);
            f.did.clear(); f.asked.clear();
            assertNull(act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "young"), "kept young already: nothing is spent");
            act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "grow").commit().run();
            assertEquals(List.of("keep calf growing", "cue GROWS_ON"), f.did);
            f.did.clear();

            // Either way: what it is not now.
            act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "either").commit().run();
            act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "either").commit().run();
            assertEquals(List.of("keep calf young", "cue KEPT_YOUNG", "keep calf growing", "cue GROWS_ON"), f.did);
            f.did.clear(); f.asked.clear();

            // Somebody else's herd is left as it is.
            f.allow = false;
            assertNull(act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "either"));
            assertEquals(List.of("tend"), f.asked);
            f.allow = true; f.asked.clear();

            // It grew up between the weighing and the doing: nothing is done or shown.
            act = act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "young");
            shown.young.remove(calf);
            act.commit().run();
            assertEquals(List.of(), f.did);
            shown.young.put(calf, false);

            // Another plugin would not have it kept: nothing is shown and it grows as before.
            act = act(f, "keep", body.player, AbilityTrigger.ON_ENTITY_INSPECT, thing(2, 0), calf, Sense.Reach.MET, "young");
            shown.keeps = false;
            act.commit().run();
            assertEquals(List.of(), f.did);
            assertFalse(shown.young.get(calf));
        }
    }

    /** Round 21. The holder's own ender chest opens only when asked for by a click, before free eyes, and nobody is asked about it. */
    @Test void theEnderChestOpensOnlyWhenAskedByAClickAndOnlyBeforeFreeEyes() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var stash = f.registry.verbs().get("stash");
            assertEquals(java.util.Set.of(Sense.Reach.ASKED), stash.skill().reaches());
            var holder = new Sense.Place(Sense.Origin.HOLDER, List.of());
            assertTrue(stash.skill().can(holder, AbilityTrigger.ON_BLOCK_INSPECT));
            assertTrue(stash.skill().can(holder, AbilityTrigger.ON_ENTITY_INSPECT));
            for (var unasked : List.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_JUMP, AbilityTrigger.ON_WORLD_SCAN, Sense.WORN))
                assertFalse(stash.skill().can(holder, unasked), "never by itself: " + unasked);
            assertEquals("opens your ender chest wherever you stand", stash.says(List.of(), false, false));
            assertEquals("Ender Pocket", stash.noun(List.of()));
            assertEquals(List.of(), stash.skill().dials());
            assertFalse(stash.skill().keeps() || stash.skill().show());
            assertTrue(stash.once());

            var act = act(f, "stash", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED);
            assertEquals(200, act.ticks());
            assertEquals(List.of(), f.did, "nothing opens before the act is carried out");
            act.commit().run();
            assertEquals(List.of("stash Bearer", "cue STASHED"), f.did);
            assertEquals(List.of(), f.asked, "their own chest and nobody's ground: nobody is asked");
            f.did.clear();

            assertNull(act(f, "stash", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER), "not by itself");
            shown.free = false;
            assertNull(act(f, "stash", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED), "something is open before them already");
            shown.free = true;

            // Free when it was weighed and not when it is done: nothing opens over what they have open.
            act = act(f, "stash", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED);
            shown.free = false;
            act.commit().run();
            assertEquals(List.of(), f.did);
            shown.free = true;

            // Another plugin would not have the chest opened: nothing is shown to have opened.
            act = act(f, "stash", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED);
            shown.stashes = false;
            act.commit().run();
            assertEquals(List.of(), f.did);
        }
    }

    /**
     * Round 21. The way the holder came is marked behind them for their eyes alone: a crumb every two blocks, no more
     * than its length allows, the two underfoot not shown, none from further off than can be seen, and one brighter
     * light that runs back along it. It runs out, and ends with a death, another world and a leaving.
     */
    @Test void theWayOneCameIsMarkedBehindThemAndRunsOut() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var trail = f.registry.verbs().get("trail");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), trail.skill().reaches());
            assertTrue(trail.skill().keeps(), "boots may keep it up for as long as they are worn");
            assertTrue(trail.once());
            assertEquals("marks the last 64 blocks of the way you came for 120 s, for your eyes alone", trail.says(List.of("64", "120"), false, false));
            assertEquals("marks the last 64 blocks of the way you came, for your eyes alone", trail.says(List.of("64", "120"), false, true));
            assertEquals("Way Back", trail.noun(List.of("64", "120")));
            assertEquals(List.of("16", "30"), trail.skill().settled(List.of("3", "1")), "no shorter and no briefer than its least");

            var act = act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "16", "60");
            assertEquals(100 + 60, act.ticks());
            assertEquals(List.of(), f.did);
            act.commit().run();
            assertEquals(List.of("cue TRAIL"), f.did);
            assertTrue(shown.bonds.trailed(body.player));
            assertNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "16", "60"), "it is marked already");

            // Twenty blocks east, a block every half second: a crumb every two blocks, and no more than eight for sixteen blocks.
            for (int step = 1; step <= 20; step++) { body.x = step; shown.ticks(10); }
            assertEquals(8, shown.bonds.crumbs(body.player));
            f.did.clear();
            shown.ticks(10);
            var lit = f.did.stream().filter(line -> line.startsWith("crumb ") || line.startsWith("bright ")).toList();
            assertEquals(6, lit.size(), () -> "the two newest are underfoot and are not shown: " + f.did);
            assertEquals(1, f.count("bright "), "one of them is the brighter");
            for (int x : List.of(5, 7, 9, 11, 13, 15)) assertEquals(1, f.count("crumb @" + x + ",64,0") + f.count("bright @" + x + ",64,0"), "a light at " + x);
            assertEquals(0, f.count("crumb @17") + f.count("bright @17") + f.count("crumb @19") + f.count("bright @19") + f.count("crumb @3,") + f.count("bright @3,"));
            // The brighter one runs back, away from the holder, and begins again by them when it has reached the end.
            var runs = new ArrayList<Integer>();
            for (int look = 0; look < 6; look++) {
                f.did.clear();
                shown.ticks(10);
                var bright = f.did.stream().filter(line -> line.startsWith("bright @")).toList();
                assertEquals(1, bright.size(), () -> "one brighter light each time: " + f.did);
                runs.add(Integer.parseInt(bright.get(0).substring("bright @".length()).split(",")[0]));
            }
            boolean back = false, again = false;
            for (int look = 1; look < runs.size(); look++) { back |= runs.get(look) < runs.get(look - 1); again |= runs.get(look) > runs.get(look - 1); }
            assertTrue(back && again, () -> "it runs back and begins again: " + runs);
            assertEquals(List.of(), f.asked, "shown only, to the holder alone: nobody is asked");

            // A jump leaves no crumb in mid-air; a long fall or flight does not break the line; a ride leaves them as walking does.
            int had = shown.bonds.crumbs(body.player);
            shown.afoot = false; body.x = 23;
            shown.ticks(10);
            assertEquals(0, f.count("crumb @23") + f.count("bright @23"));
            body.x = 30;
            shown.ticks(30);
            f.did.clear();
            shown.ticks(10);
            assertEquals(had, shown.bonds.crumbs(body.player), "still eight, the oldest gone for the newest");
            body.x = 36; shown.ticks(10); body.x = 40; shown.ticks(10); body.x = 49; shown.ticks(10);
            f.did.clear();
            shown.ticks(10);
            assertEquals(1, f.count("crumb @30,64,0") + f.count("bright @30,64,0"), () -> "the crumb dropped in the air once the last lay far behind: " + f.did);
            assertEquals(0, f.count("crumb @36") + f.count("bright @36"), "six blocks on in the air: none");
            shown.borne = true; body.x = 51; shown.ticks(10); body.x = 53; shown.ticks(10); body.x = 55; shown.ticks(10);
            f.did.clear();
            shown.ticks(10);
            assertEquals(1, f.count("crumb @51,64,0") + f.count("bright @51,64,0"), () -> "riding leaves crumbs as walking does: " + f.did);
            shown.afoot = true; shown.borne = false;

            // It runs out: sixty seconds after it began, and not before.
            f.did.clear();
            shown.ticks(1200 - 400 - 5);
            assertTrue(shown.bonds.trailed(body.player), "five ticks short of its minute it is still there");
            assertEquals(0, f.count("cue TRAIL_OVER"));
            shown.ticks(10);
            f.sees("cue TRAIL_OVER");
            assertFalse(shown.bonds.trailed(body.player));
            assertEquals(0, shown.bonds.crumbs(body.player));
            f.did.clear();
            body.x = 60;
            shown.ticks(40);
            assertEquals(List.of(), f.did, "nothing is shown once it is over");

            // Kept for as long as the item is worn; a long one is not shown from further off than can be seen.
            var worn = trail.keep(null, body.player, trail.skill().settled(List.of("128", "30")));
            assertEquals("trail", worn.key());
            Runnable off = worn.begin().get();
            assertEquals(List.of("cue TRAIL"), f.did);
            assertFalse(shown.bonds.trailed(body.player), "one that is kept does not stand in the way of one that runs out");
            for (int step = 1; step <= 100; step++) { body.x = 60 + step; shown.ticks(10); }
            assertEquals(50, shown.bonds.crumbs(body.player));
            f.did.clear();
            shown.ticks(10);
            assertEquals(0, f.count("crumb @61,") + f.count("bright @61,"), "a hundred blocks behind: not shown");
            assertEquals(1, f.count("crumb @129,64,0") + f.count("bright @129,64,0"), "thirty-one blocks behind: shown");
            assertEquals(0, f.count("crumb @127,") + f.count("bright @127,"), "thirty-three blocks behind: not shown");
            // A review found the brighter light running on along lights too far off to be shown, and so missing most of
            // the time on a long way: it runs among those that are shown.
            for (int look = 0; look < 20; look++) {
                f.did.clear();
                shown.ticks(10);
                assertEquals(1, f.count("bright @"), "one brighter light at every look, however long the way");
            }
            // The same review: while an item keeps so much marked, marking as much or less for a time would be paid for and change nothing.
            assertNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "64", "60"), "the boots keep more marked already");
            assertNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "128", "60"), "and as much");
            // Taken far off within half a second (a teleport): nobody went that way, and the way begins again.
            body.x = 400;
            shown.ticks(10);
            assertEquals(1, shown.bonds.crumbs(body.player));

            // A death another plugin calls off changes nothing (a review): whoever lives on has their way still.
            shown.bonds.ended(body.player);
            assertEquals(1, shown.bonds.crumbs(body.player));
            // Whoever dies begins again from where they are next; the item still marks the way.
            shown.bonds.died(body.player);
            assertEquals(0, shown.bonds.crumbs(body.player));
            f.did.clear();
            shown.ticks(10);
            assertEquals(1, shown.bonds.crumbs(body.player));
            assertEquals(0, f.count("cue TRAIL"), "it was never over");

            // Taken off: over at the next tick.
            off.run();
            f.did.clear();
            shown.ticks(1);
            assertEquals(List.of("cue TRAIL_OVER"), f.did);
            off.run();

            // Over what a shorter item keeps, a longer way for a time is one: it is done, with no new beginning, and when
            // it has run out the item's goes on with no end sounded.
            Runnable shorter = trail.keep(null, body.player, trail.skill().settled(List.of("16", "30"))).begin().get();
            f.did.clear();
            assertNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "16", "60"), "no more than the item keeps");
            assertNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "17", "60"), "a block more is no light more (a second review)");
            assertNotNull(act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "18", "60"), "two blocks more is one");
            var longer = act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "64", "60");
            assertEquals(160, longer.ticks());
            longer.commit().run();
            assertEquals(List.of(), f.did, "the way is marked already: only longer");
            assertTrue(shown.bonds.trailed(body.player));
            shown.ticks(1210);
            assertFalse(shown.bonds.trailed(body.player));
            assertEquals(0, f.count("cue TRAIL_OVER"), "the item's goes on");
            shorter.run();
            f.did.clear();
            shown.ticks(1);
            assertEquals(List.of("cue TRAIL_OVER"), f.did);

            // One that runs out is not ended by a death that is called off, ends with one that takes place, and leaves
            // nothing behind when its holder leaves.
            act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "16", "60").commit().run();
            shown.bonds.ended(body.player);
            assertTrue(shown.bonds.trailed(body.player));
            shown.bonds.died(body.player);
            assertFalse(shown.bonds.trailed(body.player));
            act(f, "trail", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "16", "60").commit().run();
            shown.bonds.gone(body.player);
            assertFalse(shown.bonds.trailed(body.player));
            f.did.clear();
            shown.ticks(20);
            assertEquals(List.of(), f.did);
        }
    }

    /**
     * Round 23. A grown animal is put in the mood only where a hand with food would do it, only one the holder may tend,
     * and with "2" only together with another of its kind: where there is none, nothing is done and nothing paid.
     */
    @Test void anAnimalIsPutInTheMoodOnlyWhereFoodWouldAndAPairOnlyTogether() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var court = f.registry.verbs().get("court");
            assertEquals(java.util.Set.of(Sense.Reach.MET), court.skill().reaches());
            assertEquals("puts it in the mood to breed, as if fed", court.says(List.of("1"), false, false));
            assertEquals("puts it and the nearest other of its kind in the mood to breed, as if fed", court.says(List.of("2"), false, false));
            assertEquals("Courtship", court.noun(List.of("1")));
            assertEquals("Matchmaking", court.noun(List.of("2")));
            assertFalse(court.skill().keeps() || court.skill().show());
            assertTrue(court.once());

            var cow = f.creature("cow", Cow.class, EntityType.COW, 2, 0, "isValid", true, "getLocation", new Location(f.world, 2, 64, 0), "getHeight", 1.4);
            var near = f.creature("near", Cow.class, EntityType.COW, 3, 0, "isValid", true, "getLocation", new Location(f.world, 3, 64, 0), "getHeight", 1.4);
            var far = f.creature("far", Cow.class, EntityType.COW, 6, 0, "isValid", true, "getLocation", new Location(f.world, 6, 64, 0), "getHeight", 1.4);
            var zombie = f.creature("zombie", org.bukkit.entity.Zombie.class, EntityType.ZOMBIE, 2, 0, "isValid", true);
            var other = f.player("Other", 2, 0, "isValid", true);

            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "1"), "not one that food would do nothing for");
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), zombie, Sense.Reach.MET, "1"), "not a monster");
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), other, Sense.Reach.MET, "1"), "never a player");
            assertEquals(List.of(), f.asked, "and nobody is asked about what would not be done anyway");

            shown.willing.add(cow);
            var act = act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "1");
            assertEquals(200, act.ticks());
            assertEquals(List.of("tend"), f.asked);
            assertEquals(List.of(), f.did, "nothing changes before the act is carried out");
            act.commit().run();
            assertEquals(List.of("court cow", "cue COURTED"), f.did);
            f.did.clear(); f.asked.clear();
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "1"), "in the mood already: nothing is spent");

            // A pair, or nothing.
            shown.willing.add(cow);
            shown.mates = List.of(far, near);
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "2"), "no other that could: nothing is done to the one alone");
            shown.willing.addAll(List.of(near, far));
            f.asked.clear();
            act = act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "2");
            assertEquals(300, act.ticks());
            assertEquals(List.of("tend", "tend"), f.asked, "asked about each of the two, the nearer of the others, and about no third");
            act.commit().run();
            assertEquals(List.of("court cow", "cue COURTED", "court near", "cue COURTED"), f.did);
            f.did.clear(); f.asked.clear();

            // After a blow the one that was struck is not asked about; the other always is.
            shown.willing.addAll(List.of(cow, near));
            assertNotNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), cow, Sense.Reach.MET, "2"));
            assertEquals(List.of("tend"), f.asked);
            f.asked.clear();

            // Somebody else's herd is left as it is.
            f.allow = false;
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "1"));
            assertNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), cow, Sense.Reach.MET, "2"), "nor by way of a blow to one of them");
            f.allow = true;

            // Another plugin would not have it, or it is past it by then: nothing is shown.
            act = act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "1");
            shown.courts = false;
            act.commit().run();
            shown.courts = true;
            shown.willing.clear();
            act.commit().run();
            assertEquals(List.of(), f.did);

            // No more than so many others are asked about, the nearest of them, however large the herd.
            var herd = new ArrayList<org.bukkit.entity.Animals>();
            for (int i = 0; i < 12; i++) herd.add(f.creature("cow " + i, Cow.class, EntityType.COW, 7 - i % 4, i, "isValid", true, "getLocation", new Location(f.world, 7 - i % 4, 64, i), "getHeight", 1.4));
            shown.mates = List.copyOf(herd); shown.willing.addAll(herd); shown.willing.add(cow);
            f.asked.clear();
            var refused = new ArrayList<Object>();
            f.guards = (kind, about) -> { if (about == cow) return true; refused.add(about); return false; };
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), cow, Sense.Reach.MET, "2"));
            assertEquals(1 + Bonds.MATES, f.asked.size());
            assertEquals(List.of("cow 2", "cow 3", "cow 1", "cow 0"), refused.stream().map(Object::toString).toList());
        }
    }

    /**
     * Round 23, found by a review. A click tells one's own dog to sit or to get up, and a dog that sits where it was told
     * to finds no partner: one that sits down at the click is left and nothing is spent. What it does at the click is
     * known from what it did before: the pose does not show it yet.
     */
    @Test void aDogThatIsToldToSitByTheClickIsNotPutInTheMood() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var other = f.player("Other", 5, 0, "isValid", true);
            boolean[] sits = {false};
            var mine = f.pet("mine", org.bukkit.entity.Wolf.class, EntityType.WOLF, body.player, false, "isSitting", now(() -> sits[0]));
            var theirs = f.pet("theirs", org.bukkit.entity.Wolf.class, EntityType.WOLF, other, false, "isSitting", now(() -> sits[0]));
            shown.willing.addAll(List.of(mine, theirs));
            Gestures.clicked(mine);
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), mine, Sense.Reach.MET, "1"), "it stood and is to sit, though it does not show yet");
            assertNotNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), mine, Sense.Reach.MET, "1"), "a blow tells it nothing");
            Gestures.clicked(theirs);
            assertNotNull(act(f, "court", body.player, CLICK, thing(2, 0), theirs, Sense.Reach.MET, "1"), "nobody else's click tells it anything");
            sits[0] = true;
            Gestures.clicked(mine);
            assertNotNull(act(f, "court", body.player, CLICK, thing(2, 0), mine, Sense.Reach.MET, "1"), "it sat and is to get up");
            assertNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), mine, Sense.Reach.MET, "1"), "it sits");
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), theirs, Sense.Reach.MET, "1"), "it sits");

            // Of two cats one may sit, for the other goes to it; of two wolves neither.
            boolean[] cats = {true, true};
            var one = f.pet("one", org.bukkit.entity.Cat.class, EntityType.CAT, other, false, "isSitting", now(() -> cats[0]));
            var two = f.pet("two", org.bukkit.entity.Cat.class, EntityType.CAT, other, false, "isSitting", now(() -> cats[1]));
            shown.willing.addAll(List.of(one, two)); shown.mates = List.of(two);
            assertNotNull(act(f, "court", body.player, CLICK, thing(2, 0), one, Sense.Reach.MET, "1"), "food would do it");
            assertNull(act(f, "court", body.player, CLICK, thing(2, 0), one, Sense.Reach.MET, "2"), "neither would go to the other");
            cats[1] = false; assertNotNull(act(f, "court", body.player, CLICK, thing(2, 0), one, Sense.Reach.MET, "2"));
            cats[0] = false; cats[1] = true; assertNotNull(act(f, "court", body.player, CLICK, thing(2, 0), one, Sense.Reach.MET, "2"));
            shown.mates = List.of(theirs);
            var stands = f.pet("stands", org.bukkit.entity.Wolf.class, EntityType.WOLF, other, false, "isSitting", false);
            shown.willing.add(stands);
            assertNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), stands, Sense.Reach.MET, "2"), "the other wolf sits");
            sits[0] = false;
            assertNotNull(act(f, "court", body.player, AbilityTrigger.ON_STRIKE, thing(2, 0), stands, Sense.Reach.MET, "2"));
        }
    }

    /**
     * Round 23. Whoever swims is put in a boat that is gone once they are out of it. The game has whoever crouches out of
     * anything at every tick, and marks a crouch only after it has told of it: a boat that came at the crouch was gone a
     * tick later (found by two reviews before anything ran). So it comes when they let go.
     */
    @Test void aBoatIsUnderWhoeverSwimsAndIsGoneOnceTheyAreOutOfIt() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var skiff = f.registry.verbs().get("skiff");
            assertEquals(java.util.Set.of(Sense.Reach.HOLDER), skiff.skill().reaches());
            assertEquals("puts a cherry boat under you where you swim, until you get out", skiff.says(List.of("cherry"), true, false));
            assertEquals("puts an oak boat under you where you swim, until you get out", skiff.says(List.of("oak"), true, false));
            assertEquals("puts an acacia boat under you where you swim, until you get out", skiff.says(List.of("acacia"), true, false));
            assertEquals("puts a dark oak boat under you where you swim, until you get out", skiff.says(List.of("dark_oak"), true, false));
            assertEquals("puts a bamboo raft under you where you swim, until you get out", skiff.says(List.of("bamboo"), true, false));
            assertEquals("Skiff", skiff.noun(List.of("cherry")));
            assertEquals("Raft", skiff.noun(List.of("bamboo")));
            assertFalse(skiff.skill().keeps() || skiff.skill().show());
            assertTrue(skiff.once());
            var left = new boolean[1];
            var behind = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {org.bukkit.World.class},
                    (self, method, args) -> method.getName().equals("equals") ? self == args[0] : null);
            shown.boat = f.creature("boat", Cow.class, EntityType.COW, 0, 0, "isValid", now(() -> shown.inBoat), "getWorld", now(() -> left[0] ? behind : f.world));

            assertNull(act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry"), "on dry land: nothing is spent");
            shown.water = new Location(f.world, 0, 63, 0);
            f.allow = false;
            assertNull(act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry"), "where a guard has nobody set a boat down or get into one");
            f.allow = true;
            f.asked.clear();
            // As the server has it: the crouch is told of while the player is not marked as crouching yet.
            assertFalse(body.sneaking);
            body.stands = true;
            assertNull(act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry"), "whoever stands on the bottom wades");
            body.stands = false;
            assertEquals(List.of(), f.asked);
            var act = act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry");
            assertEquals(100, act.ticks());
            assertEquals(List.of("launch"), f.asked);
            assertEquals(2, shown.under, "whoever is further down dives");
            act.commit().run();
            body.sneaking = true;
            shown.ticks(30);
            assertEquals(List.of(), f.did, "nobody can crouch in a boat, so it waits until they let go");
            assertNull(act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry"), "on its way already");
            f.asked.clear();
            body.stands = true; // the crouch took them down to the bottom
            body.sneaking = false;
            shown.ticks(1);
            body.stands = false;
            assertEquals(List.of("boat cherry " + Fixture.show(shown.water), "cue LAUNCHED"), f.did);
            assertEquals(List.of("launch"), f.asked, "asked again where they are by then");
            assertEquals(Bonds.SUNK, shown.under, "the crouch they held took them down");
            f.did.clear();
            shown.ticks(3);
            assertNull(act(f, "skiff", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "cherry"), "in it already");
            assertEquals(List.of(), f.did);
            shown.inBoat = false;
            shown.ticks(1);
            assertEquals(List.of("sink", "cue SUNK"), f.did);
            assertFalse(shown.bonds.aboard(body.player));
            f.did.clear();

            // Another plugin will not have a boat there or them in it, a guard says no by then, or they swim no more: nothing is shown and nothing is left. (Paid for by then.)
            shown.boards = false;
            act.commit().run(); shown.ticks(1);
            shown.boards = true;
            f.allow = false;
            act.commit().run(); shown.ticks(1);
            f.allow = true;
            var water = shown.water;
            act.commit().run(); shown.water = null; shown.ticks(1); shown.water = water; shown.ticks(1);
            assertEquals(List.of(), f.did);
            assertFalse(shown.bonds.aboard(body.player));

            // Dead or elsewhere before it came: it does not come. After: it is not left behind, and nothing is said of it. The same when the server stops.
            act.commit().run();
            shown.bonds.ended(body.player);
            shown.ticks(1);
            assertEquals(List.of(), f.did);
            act.commit().run(); shown.ticks(1);
            f.did.clear();
            shown.bonds.ended(body.player);
            assertEquals(List.of("sink"), f.did);
            act.commit().run(); shown.ticks(1);
            f.did.clear();
            shown.bonds.stop();
            assertEquals(List.of("sink"), f.did);

            // Sailed into a portal: the game takes its rider over first and the boat itself after them, and what is taken
            // away in between is announced as a fault (seen on a server, 2026-12-29). So it goes with the next look, or as the server stops.
            for (Runnable then : List.<Runnable>of(() -> shown.ticks(1), shown.bonds::stop)) {
                act.commit().run(); shown.ticks(1);
                f.did.clear();
                left[0] = true;
                shown.bonds.ended(body.player);
                assertEquals(List.of(), f.did, "not while the game is moving it");
                assertFalse(shown.bonds.aboard(body.player));
                left[0] = false;
                then.run();
                assertEquals(List.of("sink"), f.did);
                f.did.clear();
                shown.ticks(2);
                assertEquals(List.of(), f.did, "once");
            }
        }
    }

    /**
     * Round 23. Armor stands turn into the ability's own pose over half a second, all of them the same; where all have it
     * already they stand as each did before, and only once they do is that forgotten.
     */
    @Test void armorStandsStrikeTheAbilitysPoseAndStandAsTheyDidBefore() throws Exception {
        try (var f = new Fixture(); var shown = new Shown(f)) {
            var body = bearer(f);
            var pose = f.registry.verbs().get("pose");
            assertEquals(java.util.Set.of(Sense.Reach.ASKED), pose.skill().reaches());
            assertEquals("has the armor stands within 4 blocks of you strike its pose (4 4 2 6 4), or stand as they did before", pose.says(List.of("4", "3", "3", "1", "5", "3"), true, false));
            assertEquals("Tableau", pose.noun(List.of("4", "3", "3", "1", "5", "3")));
            assertFalse(pose.skill().keeps() || pose.skill().show());
            assertTrue(pose.once());
            assertNull(act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3"), "no stand: nothing is spent");
            // In a hall full of them the nearest eight are asked about and no others.
            for (int i = 11; i >= 0; i--) shown.stands.put(f.creature("stand " + i, org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, i, 3, "isValid", true, "getUniqueId", new java.util.UUID(24, i),
                    "getLocation", new Location(f.world, i, 64, 3), "getHeight", 1.975), Bonds.atEase());
            f.asked.clear();
            var hall = new ArrayList<String>();
            f.guards = (kind, about) -> { hall.add(String.valueOf(about)); return false; };
            assertNull(act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "8", "3", "3", "1", "5", "3"));
            assertEquals(java.util.stream.IntStream.range(0, Bonds.FIGURES).mapToObj(i -> "stand " + i).toList(), hall);
            f.guards = (kind, about) -> f.allow; shown.stands.clear(); f.asked.clear();
            var first = f.creature("first", org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, 2, 0, "isValid", true, "getUniqueId", new java.util.UUID(23, 1), "getLocation", new Location(f.world, 2, 64, 0), "getHeight", 1.975);
            var second = f.creature("second", org.bukkit.entity.ArmorStand.class, EntityType.ARMOR_STAND, 3, 0, "isValid", true, "getUniqueId", new java.util.UUID(23, 2), "getLocation", new Location(f.world, 3, 64, 0), "getHeight", 1.975);
            // Somebody had the first bow its head.
            double[] bowed = Bonds.atEase(); bowed[0] = 30;
            shown.stands.put(first, bowed); shown.stands.put(second, Bonds.atEase());
            // Head turned aside, body a little too, the left arm a little out, the right one up, and a stride.
            double[] struck = {0, -30, 0, 0, 12, 0, -15, 0, -20, -10, 0, 170, -20, 0, -6, 20, 0, 6};

            assertNull(act(f, "pose", body.player, AbilityTrigger.ON_SNEAK, SELF, body.player, Sense.Reach.HOLDER, "4", "3", "3", "1", "5", "3"), "not by itself");
            var act = act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3");
            assertEquals(60, act.ticks());
            assertEquals(4, shown.within);
            assertEquals(List.of("arrange", "arrange"), f.asked, "asked about each stand as a hand at it");
            assertEquals(List.of(), f.did);
            act.commit().run();
            assertEquals(List.of("strike first", "cue POSED", "strike second", "cue POSED"), f.did);
            f.did.clear();
            shown.ticks(5);
            double[] half = shown.stands.get(first);
            assertEquals(15, half[0], 1e-6, "half way at half time");
            assertEquals(-15, half[1], 1e-6);
            shown.ticks(5);
            assertArrayEquals(struck, shown.stands.get(first), 1e-9);
            assertArrayEquals(struck, shown.stands.get(second), 1e-9);

            // One of them stands otherwise: both strike the pose. Then both have it, and stand at ease.
            shown.stands.put(second, Bonds.atEase());
            act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3").commit().run();
            assertEquals(List.of("strike first", "cue POSED", "strike second", "cue POSED"), f.did);
            f.did.clear();
            // Asked again while they still turn: what they turn into is what counts.
            shown.ticks(3);
            act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3").commit().run();
            assertEquals(List.of("cue AT_EASE", "cue AT_EASE"), f.did, "nothing is forgotten before they stand so");
            f.did.clear();
            shown.ticks(10);
            assertArrayEquals(bowed, shown.stands.get(first), 1e-9);
            assertArrayEquals(Bonds.atEase(), shown.stands.get(second), 1e-9);
            assertEquals(java.util.Set.of("eased first", "eased second"), java.util.Set.copyOf(f.did));
            f.did.clear();

            // Somebody else's stands are left as they are.
            f.allow = false;
            assertNull(act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3"));
            f.allow = true;

            // The server stops while they turn: they are left in the pose and not between two.
            act(f, "pose", body.player, AbilityTrigger.ON_BLOCK_INSPECT, SELF, body.player, Sense.Reach.ASKED, "4", "3", "3", "1", "5", "3").commit().run();
            shown.ticks(2);
            shown.bonds.stop();
            assertArrayEquals(struck, shown.stands.get(first), 1e-9);
        }
    }
}
