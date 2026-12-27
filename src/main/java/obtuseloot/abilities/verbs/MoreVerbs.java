package obtuseloot.abilities.verbs;

import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Sense.Dial;
import obtuseloot.abilities.sense.Sense.Reach;
import obtuseloot.protection.Ask;
import org.bukkit.Location;
import org.bukkit.entity.Animals;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

import java.util.List;
import java.util.Set;

/**
 * The verbs that join two things for a while (2026-12-25). What they set going is kept by {@link Bonds}; like every
 * verb they know no ability and never decide when they are used.
 */
final class MoreVerbs {
    private MoreVerbs() { }

    /** The plants {@link Strew} may show: small ones that stand on soil. */
    static final List<String> PLANTS = List.of("poppy", "dandelion", "cornflower", "azure_bluet", "oxeye_daisy", "allium", "short_grass", "fern");

    /** Where it is done: where the holder stands, or where the thing at hand is. */
    private static Location place(Verb.Doing doing) {
        var here = doing.player().getLocation();
        return doing.self() ? here : new Location(here.getWorld(), doing.at().x(), doing.at().y(), doing.at().z(), here.getYaw(), 0);
    }

    /** A creature the holder met rides on their shoulders, and is set down beside them afterwards. */
    static final class Carry extends Verb {
        Carry() { super(new Sense.Skill("carry", Set.of(Reach.MET), List.of(Dial.count("lasts", 5, 60)), false, false, false), 100, 10, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "lifts it onto your shoulders for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Burden"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !(doing.subject() instanceof LivingEntity creature) || !creature.isValid() || !Bonds.liftable(creature) || creature.isInsideVehicle()
                    || !creature.getPassengers().isEmpty() || !player.getPassengers().isEmpty() || player.isSneaking() || bonds.carrying(player)) return null;
            // Lifted as one who looks after it would lift it: whoever may not tend it may not carry it off.
            if (!may(doing, creature, false)) return null;
            return doing(doing, args, () -> bonds.carry(player, creature, count("lasts", args) * 20L));
        }
    }

    /** The holder rides a creature they met, and it walks where they look. */
    static final class Ride extends Verb {
        Ride() { super(new Sense.Skill("ride", Set.of(Reach.MET), List.of(Dial.count("lasts", 5, 60)), false, false, false), 200, 10, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "lets you ride it where you look for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Steed"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !(doing.subject() instanceof Mob mount) || !mount.isValid() || !Bonds.rideable(mount) || mount.isInsideVehicle()
                    || !mount.getPassengers().isEmpty() || player.isInsideVehicle() || bonds.riding(player)) return null;
            if (!may(doing, mount, false)) return null;
            return doing(doing, args, () -> bonds.ride(player, mount, count("lasts", args) * 20L));
        }
    }

    /** A line joins the holder and a creature they met; when it strays too far it is drawn back. */
    static final class Tether extends Verb {
        Tether() {
            super(new Sense.Skill("tether", Set.of(Reach.MET), List.of(Dial.count("far", 3, 10), Dial.count("lasts", 3, 30)), false, false, false), 60, 10, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "keeps it within " + blocks(count("far", args)) + " of you for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Tether"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            // Another player is never put on a line: a blow that lands is no leave to drag them about.
            if (bonds == null || !(doing.subject() instanceof LivingEntity creature) || creature instanceof Player || !creature.isValid() || creature.isInsideVehicle()
                    || bonds.tethered(doing.player(), creature)) return null;
            // A lead on an animal is a herder's work; on anything else it is done against its will.
            if (!may(doing, creature, !(creature instanceof Animals))) return null;
            return doing(doing, args, () -> bonds.tether(doing.player(), creature, count("far", args), count("lasts", args) * 20L));
        }
    }

    /** A likeness of the holder stays behind, and what was after them goes after it. */
    static final class Lure extends Verb {
        Lure() { super(new Sense.Skill("lure", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.count("lasts", 2, 20)), false, false, false), 200, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return (self ? "leaves a likeness of you where you stand for " : "leaves a likeness of you there for ") + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Decoy"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead()) return null;
            var at = place(doing);
            if (at.distanceSquared(player.getLocation()) > 48 * 48) return null;
            // A body that nobody can move stands there, and what it stands on feels it. So it is put only where the
            // holder may build, as a figure set up by hand would be, and never on a plate or a wire: seen on a server,
            // a likeness on the plate before somebody else's iron door opened it.
            // The body is six tenths of a block wide, so near an edge it stands on the next block as well.
            for (double x : new double[] {-0.3, 0.3}) for (double z : new double[] {-0.3, 0.3}) {
                var feet = at.clone().add(x, 0, z).getBlock().getType();
                if (feet.name().endsWith("_PRESSURE_PLATE") || feet == org.bukkit.Material.TRIPWIRE) return null;
            }
            if (!Ask.build(player, at.getBlock())) return null;
            return doing(doing, args, () -> bonds.lure(player, at, count("lasts", args) * 20L));
        }
    }

    /** The holder is taken back to where they stood a few seconds ago. */
    static final class Recall extends Verb {
        Recall() { super(new Sense.Skill("recall", Set.of(Reach.HOLDER), List.of(Dial.count("ago", 3, 15)), false, false, false), 300, 40, "ago"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "takes you back to where you stood " + seconds(count("ago", args)) + " ago"; }
        @Override public String noun(List<String> args) { return "Return"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead() || player.isInsideVehicle()) return null;
            var then = bonds.stood(player, count("ago", args));
            if (then == null || then.distanceSquared(player.getLocation()) < 1) return null;
            // Where they stood may be closed to them by now, by a wall or by whoever guards it.
            var spot = Stage.standing(player, then);
            return spot == null || !Ask.enter(player, spot) ? null : doing(doing, args, () -> bonds.recall(player, spot));
        }
    }

    /** A shot of the holder's own bends toward where they look. */
    static final class Guide extends Verb {
        Guide() {
            super(new Sense.Skill("guide", Set.of(Reach.OWN), List.of(Dial.count("turn", 2, 10), Dial.count("lasts", 1, 5)), false, false, false), 40, 20, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "bends it toward where you look for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Homing"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            if (bonds == null || !(doing.subject() instanceof Projectile shot) || !shot.isValid()) return null;
            return doing(doing, args, () -> bonds.guide(doing.player(), shot, count("turn", args), count("lasts", args) * 20L));
        }
    }

    /** Loose items and experience drift to a place. */
    static final class Gather extends Verb {
        Gather() {
            super(new Sense.Skill("gather", Set.of(Reach.TOWARD), List.of(Dial.count("wide", 2, 8), Dial.count("lasts", 2, 10)), false, false, false), 60, 10, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "draws loose things within " + blocks(count("wide", args)) + " to it for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Gathering"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null) return null;
            var at = place(doing);
            // What lies on guarded ground is its keeper's: asked here for the place, and for each thing where it lies.
            if (!Ask.use(player, at.getBlock())) return null;
            return doing(doing, args, () -> bonds.gather(player, at, count("wide", args), count("lasts", args) * 20L));
        }
    }

    /** A light goes with the holder. It is shown, not set: the world stays as dark as it was. */
    static final class Lantern extends Verb {
        Lantern() {
            super(new Sense.Skill("lantern", Set.of(Reach.HOLDER), List.of(Dial.count("bright", 7, 15), Dial.count("lasts", 10, 120)), false, false, true), 100, 2, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return kept ? "keeps a light about you" : "lights your way for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Light"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead() || bonds.lit(player)) return null;
            return doing(doing, args, () -> bonds.light(player, count("bright", args), count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            int bright = count("bright", args);
            return new Sense.Kept(name(), "lantern", bright, () -> { var bonds = Bonds.live(); return bonds == null ? () -> { } : bonds.keepLight(player, bright); });
        }
    }

    /** The holder alone sees the sky as at another time of day. Shown only: the world's time is what it was. */
    static final class Sky extends Verb {
        static final List<String> HOURS = List.of("noon", "dusk", "midnight", "dawn");
        Sky() {
            super(new Sense.Skill("sky", Set.of(Reach.HOLDER), List.of(Dial.of("as", HOURS), Dial.count("lasts", 10, 120)), false, false, true), 100, 2, "lasts");
        }
        /** The time of day each is, as the game counts it. */
        static long hour(String as) {
            return switch (as) { case "dusk" -> 12_800; case "midnight" -> 18_000; case "dawn" -> 23_200; default -> 6_000; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String as = value("as", args);
            return kept ? "keeps the sky at " + as + " for your eyes" : "shows you the sky as at " + as + " for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return title(value("as", args)); }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead() || bonds.skied(player)) return null;
            return doing(doing, args, () -> bonds.sky(player, hour(value("as", args)), count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            long hour = hour(value("as", args));
            return new Sense.Kept(name(), "sky", (int) hour, () -> { var bonds = Bonds.live(); return bonds == null ? () -> { } : bonds.keepSky(player, hour); });
        }
    }

    /** Flowers on the soil about a place, for a few seconds. They are shown and change nothing. */
    static final class Strew extends Verb {
        Strew() { super(new Sense.Skill("strew", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.of("what", PLANTS)), false, true, false), 0, 0, null); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "strews " + words(value("what", args)) + (self ? " about you" : " about it");
        }
        @Override public String noun(List<String> args) { return title(value("what", args)) + " Bloom"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            var at = place(doing);
            return doing(doing, args, () -> { var bonds = Bonds.live(); if (bonds != null) bonds.strew(player, at, value("what", args)); });
        }
    }
}
