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
import java.util.List;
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
    }

    /** A player who can move about, sneak, carry and ride. */
    private static final class Body {
        double x, z;
        float yaw;
        boolean sneaking, online = true, dead;
        Entity vehicle;
        final List<Entity> riders = new ArrayList<>();
        Player player;
    }
    private static Body bearer(Fixture f) {
        var body = new Body();
        body.player = f.player("Bearer", 0, 0, "getLocation", now(() -> new Location(f.world, body.x, 64, body.z, body.yaw, 0)),
                "getEyeLocation", now(() -> new Location(f.world, body.x, 65.6, body.z, body.yaw, 0)), "getHeight", 1.8,
                "isSneaking", now(() -> body.sneaking), "isOnline", now(() -> body.online), "isDead", now(() -> body.dead),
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
            shown.bonds.ended(body.player);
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
                    "Open Arms", "Springheel", "Signal Arrow", "Moonstep", "Black Ice", "Longarm", "Wary Eye"), names);
            assertEquals("Burden Reflex", f.registry.name(Sense.parse("on_entity_inspect tell target.do-carry-21")), "changed, it is named after what it does");
            assertEquals("Mantle of Light", f.registry.name(Sense.parse("on_worn tell holder.do-lantern-13-60")));
        }
    }
}
