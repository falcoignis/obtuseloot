package obtuseloot.abilities.verbs;

import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Sense.Dial;
import obtuseloot.abilities.sense.Sense.Reach;
import obtuseloot.protection.Ask;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The verbs that join two things for a while (2026-12-25), whose doings are kept by {@link Bonds}, those of the air
 * (2026-12-27), kept by {@link Aloft}, and those that change a body's own measures, kept by {@link Measures}. Like
 * every verb they know no ability and never decide when they are used.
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

    // ------------------------------------------------------------------ in the air (2026-12-27), kept by Aloft

    /**
     * The holder glides as on wings they do not have, for a while and no longer than to the ground. It begins in the
     * air, or at a jump; on the ground there is nothing to glide from. They steer themselves, so nobody is asked: where
     * a player may not walk they may not glide either, and whoever guards the place says so as for any step.
     */
    static final class Soar extends Verb {
        Soar() { super(new Sense.Skill("soar", Set.of(Reach.HOLDER), List.of(Dial.count("lasts", 2, 20)), false, false, false), 200, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "lets you glide without wings for up to " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Wingspan"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            boolean leaving = doing.occasion() == obtuseloot.abilities.AbilityTrigger.ON_JUMP;
            if (stage == null || !stage.maySoar(player, leaving)) return null;
            return doing(doing, args, () -> stage.soar(player, count("lasts", args) * 20L, leaving));
        }
    }

    /**
     * The holder's next landings that would hurt throw them back up instead, by a share of the fall. Nothing but the
     * holder is touched. A spring that is there and no emptier has nothing to gain.
     */
    static final class Bounce extends Verb {
        Bounce() { super(new Sense.Skill("bounce", Set.of(Reach.HOLDER), List.of(Dial.count("times", 1, 5)), false, false, false), 100, 40, "times"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            int times = count("times", args);
            return "has your next " + (times == 1 ? "hard landing" : times + " hard landings") + " within a minute throw you back up unhurt";
        }
        @Override public String noun(List<String> args) { return "Rebound"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            int times = count("times", args);
            if (stage == null || player.isDead() || stage.aloft().sprung(player) >= times) return null;
            return doing(doing, args, () -> stage.aloft().spring(player, times));
        }
    }

    /**
     * One of the game's fireworks bursts above the holder or where the thing is: its shape, its color and the color it
     * fades to are the item's own, so kin burst alike and a new line differs by one of them. It is seen and heard and
     * does nothing else: it hurts nobody and breaks nothing.
     */
    static final class Flare extends Verb {
        static final List<String> SHAPES = List.of("ball", "large_ball", "star", "burst", "creeper");
        /** The game's sixteen dyes, by its own names. */
        static final List<String> COLORS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
                "purple", "blue", "brown", "green", "red", "black");
        static final List<String> FINISHES = List.of("plain", "trail", "twinkle", "both");
        Flare() {
            super(new Sense.Skill("flare", Set.of(Reach.HOLDER, Reach.TOWARD),
                    List.of(Dial.of("shape", SHAPES), Dial.of("first", COLORS), Dial.of("then", COLORS), Dial.of("finish", FINISHES)), false, true, false), 0, 0, null);
        }
        /** The burst as the game has it. A word that cannot be read is the first of its dial, as everywhere. */
        static org.bukkit.FireworkEffect effect(String shape, String first, String then, String finish) {
            var type = switch (shape) {
                case "large_ball" -> org.bukkit.FireworkEffect.Type.BALL_LARGE;
                case "star" -> org.bukkit.FireworkEffect.Type.STAR;
                case "burst" -> org.bukkit.FireworkEffect.Type.BURST;
                case "creeper" -> org.bukkit.FireworkEffect.Type.CREEPER;
                default -> org.bukkit.FireworkEffect.Type.BALL;
            };
            return org.bukkit.FireworkEffect.builder().with(type).withColor(color(first)).withFade(color(then))
                    .trail(finish.equals("trail") || finish.equals("both")).flicker(finish.equals("twinkle") || finish.equals("both")).build();
        }
        private static org.bukkit.Color color(String name) {
            return COLORS.contains(name) ? org.bukkit.DyeColor.valueOf(name.toUpperCase(java.util.Locale.ROOT)).getFireworkColor() : org.bukkit.DyeColor.WHITE.getFireworkColor();
        }
        private static String shape(String shape) {
            return switch (shape) { case "large_ball" -> "great burst"; case "star" -> "star"; case "burst" -> "spray"; case "creeper" -> "creeper face"; default -> "burst"; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String first = value("first", args), then = value("then", args);
            return "lights a harmless " + words(first) + " " + shape(value("shape", args)) + (first.equals(then) ? "" : " that fades to " + words(then))
                    + (self ? " above you" : " there");
        }
        @Override public String noun(List<String> args) { return title(value("first", args)) + " " + title(shape(value("shape", args))); }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            var here = player.getLocation();
            // Above the holder's head, where it does not blind them; just above a thing, where it marks it.
            var at = doing.self() ? here.clone().add(0, player.getHeight() + 2, 0) : new Location(here.getWorld(), doing.at().x(), doing.at().y() + 1, doing.at().z());
            var effect = effect(value("shape", args), value("first", args), value("then", args), value("finish", args));
            return doing(doing, args, () -> { if (stage != null) stage.flare(player, at, effect); });
        }
    }

    /**
     * The holder, or a creature they met, weighs less or more for a while: the game's own pull on a body, changed.
     * Whoever is lighter jumps higher, falls slowly and comes down unhurt while it lasts; whoever is heavier cannot
     * jump a block high. Nothing else about them is touched, and nobody is moved.
     */
    static final class Weight extends Verb {
        static final List<String> WEIGHTS = List.of("quarter", "third", "half", "double", "triple");
        Weight() {
            super(new Sense.Skill("weight", Set.of(Reach.HOLDER, Reach.MET), List.of(Dial.of("as", WEIGHTS), Dial.count("lasts", 3, 20)), false, false, false), 100, 20, "lasts");
        }
        /** How many times its own weight. A word that cannot be read is the first of its dial, as everywhere. */
        static double factor(String as) {
            return switch (as) { case "third" -> 1 / 3.0; case "half" -> 0.5; case "double" -> 2; case "triple" -> 3; default -> 0.25; };
        }
        private static String share(String as) {
            return switch (as) { case "third" -> "a third of"; case "half" -> "half"; case "double" -> "twice"; case "triple" -> "three times"; default -> "a quarter of"; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "makes " + (self ? "you " : "it ") + share(value("as", args)) + (self ? " your" : " its") + " weight for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return factor(value("as", args)) < 1 ? "Lightness" : "Ballast"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            if (stage == null || !(doing.subject() instanceof LivingEntity body)) return null;
            var measures = stage.measures();
            if (!measures.has(body, Measures.Kind.WEIGHT) || measures.changed(body, Measures.Kind.WEIGHT) || !may(doing, body, true)) return null;
            double factor = factor(value("as", args));
            return doing(doing, args, () -> measures.lend(body, Measures.Kind.WEIGHT, factor, count("lasts", args) * 20L));
        }
    }

    /**
     * Any ground is as slick under the holder, or under a creature they met, as ice or slime is: the game's own hold
     * of a body on what it stands on, changed. Whoever runs and jumps on it is fast; whoever is knocked back slides
     * far and is slow to come back. Nobody is moved.
     */
    static final class Slide extends Verb {
        static final List<String> GROUNDS = List.of("ice", "slime", "blue_ice");
        Slide() {
            super(new Sense.Skill("slide", Set.of(Reach.HOLDER, Reach.MET), List.of(Dial.of("as", GROUNDS), Dial.count("lasts", 3, 20)), false, false, false), 60, 20, "lasts");
        }
        /**
         * How much of its hold on the ground is left, so that plain ground is as that block is. Plain ground takes
         * four tenths of a body's speed each tick; slime two tenths, ice two hundredths, blue ice eleven thousandths.
         */
        static double grip(String as) {
            return switch (as) { case "slime" -> 0.5; case "blue_ice" -> 0.0275; default -> 0.05; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "makes any ground as slick as " + words(value("as", args)) + " under " + (self ? "you" : "it") + " for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Skid"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            if (stage == null || !(doing.subject() instanceof LivingEntity body)) return null;
            var measures = stage.measures();
            if (!measures.has(body, Measures.Kind.GRIP) || measures.changed(body, Measures.Kind.GRIP) || !may(doing, body, true)) return null;
            double grip = grip(value("as", args));
            return doing(doing, args, () -> measures.lend(body, Measures.Kind.GRIP, grip, count("lasts", args) * 20L));
        }
    }

    /**
     * The holder's hands reach a block further away than they did, for a while or for as long as the item is worn. Only
     * the reach for blocks: a blow lands no further off than before. Every click still asks whoever guards the block.
     */
    /**
     * Ledges are walked up without a jump, as a horse walks up a block. The game's own measure of how high a body
     * steps, so the player's own game knows it and moves them so itself; nothing is pushed.
     */
    static final class Stride extends Verb {
        Stride() {
            super(new Sense.Skill("stride", Set.of(Reach.HOLDER, Reach.MET), List.of(Dial.count("high", 1, 3), Dial.count("lasts", 5, 60)), false, false, false), 80, 4, "lasts");
        }
        /**
         * How many blocks more than its own the body steps, to walk up ledges that high. A player steps up a little
         * over half a block by themselves, so half a block less than the ledge is enough and leaves a little over.
         */
        static double more(int high) { return high - 0.5; }
        /**
         * Whom a stride is never done to, whoever would allow it: every player but the holder, and what hunts
         * players. A player's own game holds them at an edge by the step it was last told of, so for a moment after
         * they crouch a higher step lets them walk off one, and somebody struck with it did not ask for it. The
         * holder is always let have their own, whatever they carry or ride.
         */
        static boolean refused(LivingEntity body, Player holder) { return !body.equals(holder) && (body instanceof Player || hunts(body)); }
        /**
         * Whether the body is, carries or is ridden by one of what the game counts among the enemies of players (a
         * mount goes where its rider steers it, so a jockey's chicken is the zombie's legs), or is after a player
         * now. A wolf that is after nobody is not refused, and turns on whoever struck it only after the blow: then
         * its stride is taken back ({@code Stage.onHunted}). What kind of creature may turn on somebody cannot be
         * asked of the game beforehand: some servers give a cow the same marks of it as a wolf.
         */
        static boolean hunts(LivingEntity body) {
            if (body instanceof org.bukkit.entity.Enemy || body.getVehicle() instanceof org.bukkit.entity.Enemy) return true;
            for (var rider : body.getPassengers()) if (rider instanceof org.bukkit.entity.Enemy) return true;
            return body instanceof org.bukkit.entity.Mob mob && mob.getTarget() instanceof Player;
        }
        /**
         * Whether a creature that the game says has taken this for its mark has turned on a player. The game says
         * the same of a cow that follows the wheat in a player's hand, which is after nobody.
         */
        static boolean turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason reason, org.bukkit.entity.Entity mark) {
            return mark instanceof Player && reason != org.bukkit.event.entity.EntityTargetEvent.TargetReason.TEMPT;
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "lets " + (self ? "you" : "it") + " walk up ledges " + blocks(count("high", args)) + " high for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Stride"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            if (stage == null || !(doing.subject() instanceof LivingEntity body)) return null;
            // A wall keeps out what would hurt whoever lives behind it. Nothing that hunts players is helped over one,
            // whoever struck it and wherever: no guard of a place is asked where a creature walks afterwards.
            if (refused(body, doing.player())) return null;
            var measures = stage.measures();
            if (!measures.has(body, Measures.Kind.STRIDE) || measures.changed(body, Measures.Kind.STRIDE) || !may(doing, body, true)) return null;
            double more = more(count("high", args));
            return doing(doing, args, () -> measures.lend(body, Measures.Kind.STRIDE, more, count("lasts", args) * 20L));
        }
    }
    /**
     * Nothing hears what the holder does: no sculk stirs at their steps and no warden turns its head. The holder is
     * heard by other players as always; this is about what the game itself lets listen.
     */
    static final class Hush extends Verb {
        Hush() {
            super(new Sense.Skill("hush", Set.of(Reach.HOLDER), List.of(Dial.count("lasts", 5, 120)), false, false, true), 100, 2, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return kept ? "keeps sculk and wardens from hearing what you do" : "keeps sculk and wardens from hearing what you do for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Hush"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            // One at a time, and nothing while a worn item keeps it up: that would be paid for and change nothing.
            if (bonds == null || player.isDead() || bonds.hushing(player)) return null;
            return doing(doing, args, () -> bonds.hush(player, count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            return new Sense.Kept(name(), "hush", 1, () -> { var bonds = Bonds.live(); return bonds == null ? () -> { } : bonds.keepHush(player); });
        }
    }
    /**
     * One of the game's benches opens wherever the holder stands. Only when they ask for it by a click: a screen
     * that opened by itself, in answer to a blow or a step, would be in the way. The anvil, the enchanting table and
     * the ender chest are left out, being what a server most often keeps for its own ranks.
     */
    static final class Bench extends Verb {
        static final List<String> KINDS = List.of("workbench", "stonecutter", "loom", "cartography", "grindstone", "smithing");
        Bench() {
            super(new Sense.Skill("bench", Set.of(Reach.ASKED), List.of(Dial.of("kind", KINDS)), false, false, false), 100, 0, null);
        }
        private static String named(String kind) {
            return switch (kind) { case "stonecutter" -> "a stonecutter"; case "loom" -> "a loom"; case "cartography" -> "a cartography table";
                case "grindstone" -> "a grindstone"; case "smithing" -> "a smithing table"; default -> "a workbench"; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "opens " + named(value("kind", args)) + " wherever you stand"; }
        @Override public String noun(List<String> args) {
            return switch (value("kind", args)) { case "stonecutter" -> "Field Stonecutter"; case "loom" -> "Field Loom"; case "cartography" -> "Field Chart Table";
                case "grindstone" -> "Field Grindstone"; case "smithing" -> "Field Smithy"; default -> "Field Workbench"; };
        }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || doing.reach() != Reach.ASKED || !bonds.mayBench(player)) return null;
            return doing(doing, args, () -> bonds.bench(player, value("kind", args)));
        }
    }
    static final class Longer extends Verb {
        Longer() {
            super(new Sense.Skill("reach", Set.of(Reach.HOLDER), List.of(Dial.count("far", 1, 8), Dial.count("lasts", 5, 120)), false, false, true), 60, 2, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String far = blocks(count("far", args));
            return kept ? "lets your hands reach blocks " + far + " further off" : "lets your hands reach blocks " + far + " further off for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Long Arms"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            if (stage == null) return null;
            var measures = stage.measures();
            int far = count("far", args);
            // One at a time, and no shorter than what a worn item keeps up already: that would be paid for and change nothing.
            if (!measures.has(player, Measures.Kind.REACH) || measures.changed(player, Measures.Kind.REACH) || measures.kept(player, Measures.Kind.REACH) >= far) return null;
            return doing(doing, args, () -> measures.lend(player, Measures.Kind.REACH, far, count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            int far = count("far", args);
            // Of two items that want a longer reach, the longer has its way.
            return new Sense.Kept(name(), "reach", far, () -> { var live = Stage.live(); return live == null ? () -> { } : live.measures().keep(player, Measures.Kind.REACH, far); });
        }
    }

    /**
     * The edges of the holder's own sight redden, as the game reddens them near the border of a world. Shown only, and
     * to the holder alone: the border is where it was, and nothing in the world changes. Worn under a condition it is
     * a warning that needs no words.
     */
    static final class Tint extends Verb {
        static final List<String> DEPTHS = List.of("faint", "clear", "deep");
        Tint() {
            super(new Sense.Skill("tint", Set.of(Reach.HOLDER), List.of(Dial.of("how", DEPTHS), Dial.count("lasts", 3, 60)), false, false, true), 40, 1, "lasts");
        }
        /** How red, of 1: what the game shows that near a border. */
        static double depth(String how) {
            return switch (how) { case "clear" -> 0.55; case "deep" -> 0.8; default -> 0.3; };
        }
        private static String adverb(String how) {
            return switch (how) { case "clear" -> "clearly"; case "deep" -> "deeply"; default -> "faintly"; };
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String how = adverb(value("how", args));
            return kept ? "keeps the edges of your sight " + how + " red" : "reddens the edges of your sight " + how + " for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) {
            return switch (value("how", args)) { case "clear" -> "Dread"; case "deep" -> "Doom"; default -> "Unease"; };
        }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            // One at a time, and no fainter than what a worn item keeps up already: that would be paid for and change nothing.
            if (bonds == null || player.isDead() || bonds.tinted(player) || bonds.keptTint(player) >= depth(value("how", args))) return null;
            return doing(doing, args, () -> bonds.tint(player, depth(value("how", args)), count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            double depth = depth(value("how", args));
            // Of two items that want it, the deeper has its way.
            return new Sense.Kept(name(), "tint", depth, () -> { var bonds = Bonds.live(); return bonds == null ? () -> { } : bonds.keepTint(player, depth); });
        }
    }

    // ------------------------------------------------------------------ shown to the holder alone (2026-12-28), kept by Bonds

    /** The colors a dot can have, each a dye of the game's. Kin have the same. */
    static final List<String> HUES = List.of("white", "yellow", "orange", "red", "purple", "blue", "cyan", "green");

    /**
     * A thing the item found, or a creature its holder met, is on the holder's own locator bar for a while: the game's
     * own bar above the hotbar points the way to it, and goes with a creature wherever it goes. Nobody else's bar shows
     * it, and nothing is done to the thing or the creature, so nobody is asked. A player is on it only for as long as
     * the game itself would show them on a bar: whoever crouches, is unseen or wears a head is on none.
     */
    static final class Beacon extends Verb {
        Beacon() { super(new Sense.Skill("beacon", Set.of(Reach.TOWARD, Reach.MET), List.of(Dial.of("color", HUES), Dial.count("lasts", 10, 120)), false, false, false), 40, 1, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "puts it on your locator bar in " + value("color", args) + " for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return title(value("color", args)) + " Bearing"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !bonds.mayMark(player)) return null;
            var follows = doing.subject() instanceof Entity entity && entity != player ? entity : null;
            if (follows != null && (!follows.isValid() || follows.isDead() || !follows.getWorld().equals(player.getWorld()) || bonds.hides(player, follows))) return null;
            var at = follows != null ? follows.getLocation() : place(doing);
            // What the bar shows already is not put on it again.
            if (bonds.marked(player, at, follows)) return null;
            return doing(doing, args, () -> bonds.mark(player, at, follows, value("color", args), count("lasts", args) * 20L));
        }
    }

    /**
     * The walls before the holder, or behind a thing their item found, are not seen by them for a while: they look
     * through them, and nobody else sees any difference. Shown only: every block is what it was, for everyone and for
     * every purpose but the look of it, so nobody is asked. Only whole blocks that keep nothing inside and are open on
     * some side are seen through, and the thing found stays itself. It opens away from the holder and closes back
     * toward them, and it is over at once when the holder begins to break a block of it.
     *
     * <p>What the holder's game is shown in their place is the game's own unseen block, which stands as any wall and
     * which no game can break: so a holder's game never breaks sooner than the server lets it. (Glass was the first
     * thought. A game that believes in glass breaks it in half a second, whatever is really there.)
     *
     * <p>Behind the thing and not before it: an item finds only what its holder could see, so nothing stands between
     * the two (seen on a server, 2026-12-28: a thing inside a wall was not found at all).
     */
    static final class Window extends Verb {
        Window() {
            super(new Sense.Skill("window", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.count("deep", 3, Bonds.DEEPEST), Dial.of("size", List.of("narrow", "wide")), Dial.count("lasts", 3, 20)), false, false, false), 60, 4, "lasts");
        }
        private static boolean wide(List<String> args, Verb verb) { return verb.value("size", args).equals("wide"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return (wide(args, this) ? "lets you see through the walls " : "opens a peephole through the walls ") + (self ? "before you, " : "behind it, ") + count("deep", args) + " blocks deep, for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return wide(args, this) ? "Window" : "Peephole"; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead() || bonds.windowed(player)) return null;
            var eyes = player.getEyeLocation();
            // The middle of the thing, as the holder sees it: of the block, or of the creature's body.
            Location to = doing.self() ? null : doing.subject() instanceof Entity entity ? entity.getLocation().add(0, entity.getHeight() / 2, 0) : place(doing).add(0, 0.5, 0);
            if (to != null && !to.getWorld().equals(eyes.getWorld())) return null;
            // From their eyes the way they look, or from the thing onward the way they see it; the thing stays what it is.
            var from = to == null ? eyes : to;
            var along = to == null ? eyes.getDirection() : to.toVector().subtract(eyes.toVector());
            int deep = count("deep", args);
            boolean wide = wide(args, this);
            // Where there is no wall, there is nothing to see through.
            if (!bonds.walled(player, from, along, deep, wide, to)) return null;
            return doing(doing, args, () -> bonds.window(player, from, along, deep, wide, to, count("lasts", args) * 20L));
        }
    }

    /**
     * The holder's view from behind stands further back, for a while or for as long as the item is worn. It is the
     * game's own measure of where that view stands, and only the holder's own game shows anything of it: seen from
     * their own eyes nothing changes, and nobody else sees any difference. The game keeps the view out of walls
     * itself, as it always does.
     */
    static final class Vantage extends Verb {
        Vantage() {
            super(new Sense.Skill("vantage", Set.of(Reach.HOLDER), List.of(Dial.count("back", 2, 12), Dial.count("lasts", 10, 120)), false, false, true), 60, 1, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String back = blocks(count("back", args));
            return kept ? "sets your view from behind " + back + " further back" : "sets your view from behind " + back + " further back for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Vantage"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            Player player = doing.player();
            if (stage == null) return null;
            var measures = stage.measures();
            int back = count("back", args);
            // One at a time, and no nearer than what a worn item keeps up already: that would be paid for and change nothing.
            if (!measures.has(player, Measures.Kind.VIEW) || measures.changed(player, Measures.Kind.VIEW) || measures.kept(player, Measures.Kind.VIEW) >= back) return null;
            return doing(doing, args, () -> measures.lend(player, Measures.Kind.VIEW, back, count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            int back = count("back", args);
            // Of two items that want the view further back, the further has its way.
            return new Sense.Kept(name(), "vantage", back, () -> { var live = Stage.live(); return live == null ? () -> { } : live.measures().keep(player, Measures.Kind.VIEW, back); });
        }
    }

    /**
     * The health of a creature the holder met stands as a bar at the top of their screen for a while, under the
     * creature's name: it runs down and up as the creature is hurt and mends, empties when it dies, and goes. Only
     * the holder is shown it, and nothing is done to the creature, so nobody is asked. One at a time; another
     * creature takes the bar over. Never another player's: how they fare is theirs to tell. Nothing of a creature the
     * holder is not to know of ({@link Bonds.Server#hidden}), and none for the dragon or the wither, which the game
     * gives a bar of their own.
     */
    static final class Gauge extends Verb {
        Gauge() { super(new Sense.Skill("gauge", Set.of(Reach.MET), List.of(Dial.count("lasts", 5, 60)), false, false, false), 40, 1, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "shows you its health as a bar at the top of your screen for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Gauge"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !(doing.subject() instanceof LivingEntity body) || body.equals(player) || body instanceof Player || body instanceof org.bukkit.entity.ArmorStand || body instanceof org.bukkit.entity.Boss) return null;
            // What the bar shows already is not shown again.
            if (!bonds.mayGauge(player, body) || bonds.gauging(player, body)) return null;
            return doing(doing, args, () -> bonds.gauge(player, body, count("lasts", args) * 20L));
        }
    }

    /**
     * The fires burning in the open near the holder go out: flames on the ground and on walls, the nearest first and
     * no more than {@link Bonds#FIRES} at once. Nothing kept in a hearth, a lamp or a candle, and no lava. Each fire
     * is asked about as a block the holder would change, and one they may not touch is left burning. Where nothing
     * burns nothing is done and nothing is spent.
     */
    static final class Douse extends Verb {
        Douse() { super(new Sense.Skill("douse", Set.of(Reach.HOLDER), List.of(Dial.count("wide", 2, 6)), false, false, false), 100, 20, "wide"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "puts out the fires within " + blocks(count("wide", args)) + " of you"; }
        @Override public String noun(List<String> args) { return "Dousing"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead()) return null;
            var fires = new ArrayList<Block>();
            for (Block fire : bonds.burning(player, count("wide", args))) if (obtuseloot.protection.Ask.breaking(player, fire)) fires.add(fire);
            return fires.isEmpty() ? null : doing(doing, args, () -> bonds.douse(player, List.copyOf(fires)));
        }
    }

    /**
     * Dry farmland near the holder is watered: every plot within reach that is not as wet as it gets, the nearest
     * first and no more than {@link Bonds#PLOTS} at once. Each is asked about as a block the holder would change, and
     * one they may not touch stays dry. Where nothing is dry nothing is done and nothing is spent. The ground dries
     * again by itself, as any farmland does that has no water near.
     */
    static final class Soak extends Verb {
        Soak() { super(new Sense.Skill("soak", Set.of(Reach.HOLDER), List.of(Dial.count("wide", 1, 4)), false, false, false), 60, 20, "wide"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "waters the farmland within " + blocks(count("wide", args)) + " of you"; }
        @Override public String noun(List<String> args) { return "Watering"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead()) return null;
            var plots = new ArrayList<Block>();
            for (Block plot : bonds.dry(player, count("wide", args))) if (Ask.change(player, plot)) plots.add(plot);
            return plots.isEmpty() ? null : doing(doing, args, () -> bonds.soak(player, List.copyOf(plots)));
        }
    }

    /**
     * A creature the holder met takes a colour, where a hand with dye could give it one: a sheep's wool, and the
     * collar of a wolf or a cat that is the holder's own. Nothing else, nothing that has that colour already, and no
     * sheep that is shorn. Whoever guards the creature is asked as for a helping hand.
     */
    static final class Dye extends Verb {
        static final List<String> COLOURS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
                "purple", "blue", "brown", "green", "red", "black");
        Dye() { super(new Sense.Skill("dye", Set.of(Reach.MET), List.of(Dial.of("colour", COLOURS)), false, false, false), 40, 0, null); }
        private static String plain(String colour) { return colour.replace('_', ' '); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "dyes its wool, or the collar of a pet of yours, " + plain(value("colour", args)); }
        @Override public String noun(List<String> args) {
            var named = new StringBuilder();
            for (String word : plain(value("colour", args)).split(" ")) named.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length()).append(' ');
            return named + "Dye";
        }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            String colour = value("colour", args);
            if (bonds == null || !(doing.subject() instanceof LivingEntity body) || body instanceof Player || !bonds.dyeable(player, body, colour)) return null;
            if (!may(doing, body, false)) return null;
            return doing(doing, args, () -> bonds.dye(player, body, colour));
        }
    }

    /**
     * The holder makes camp where they stand. Should they die before its time is up, they wake there and not where
     * the game would have put them, once. Nothing of the player's own is changed: their bed and their anchor are what
     * they were, and a camp that is not used is simply over. Only when they ask for it by a click, since where
     * somebody wakes is theirs to choose, and only on ground somebody can stand on unharmed. A camp is asked about
     * as something the holder would set down there by hand, as a bed is, though it changes no block: so none is
     * pitched on ground that is somebody else's, and none in adventure mode. The waking is put to whoever listens
     * to this plugin's own question ({@code ArtifactActEvent}); no guard has a rule for where the dead wake.
     */
    static final class Camp extends Verb {
        Camp() { super(new Sense.Skill("camp", Set.of(Reach.ASKED), List.of(Dial.count("lasts", 5, 60)), false, false, false), 200, 10, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "makes camp where you stand for " + count("lasts", args) + " min, where you wake once should you die";
        }
        @Override public String noun(List<String> args) { return "Camp"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || doing.reach() != Reach.ASKED) return null;
            Location place = bonds.campsite(player);
            if (place == null || !Ask.change(player, place.getBlock())) return null;
            return doing(doing, args, () -> bonds.camp(player, place, count("lasts", args) * 1200L));
        }
    }

    /**
     * The bells near the holder ring: every bell within reach that hangs still, the nearest first and no more than
     * {@link Bonds#BELLS} at once. Each is asked about as a block the holder would use, as a hand rings a bell by a
     * click, and is rung the game's own way: villagers who hear it hide, and raiders near it are shown, as when
     * anybody rings it. Where no bell hangs still nothing is done and nothing is spent.
     */
    static final class Peal extends Verb {
        Peal() { super(new Sense.Skill("peal", Set.of(Reach.HOLDER), List.of(Dial.count("wide", 4, 16)), false, false, false), 60, 5, "wide"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "rings the bells within " + blocks(count("wide", args)) + " of you"; }
        @Override public String noun(List<String> args) { return "Pealing"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || player.isDead()) return null;
            var bells = new ArrayList<Block>();
            for (Block bell : bonds.bells(player, count("wide", args))) if (Ask.use(player, bell)) bells.add(bell);
            return bells.isEmpty() ? null : doing(doing, args, () -> bonds.peal(player, List.copyOf(bells)));
        }
    }

    /**
     * Sleeplessness is taken off the holder: the game's count of how long they have gone without sleep is put back
     * by one to three nights, never to below none. It is that count which brings phantoms after three nights, so
     * they come later or not at all. Whoever has been awake for less than a day has nothing taken off and pays
     * nothing.
     */
    static final class Rest extends Verb {
        Rest() { super(new Sense.Skill("rest", Set.of(Reach.HOLDER), List.of(Dial.count("nights", 1, 3)), false, false, false), 100, 100, "nights"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            int nights = count("nights", args);
            return "takes " + nights + (nights == 1 ? " sleepless night" : " sleepless nights") + " off you";
        }
        @Override public String noun(List<String> args) { return "Rest"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || bonds.awake(player) < Bonds.NIGHT) return null;
            return doing(doing, args, () -> bonds.rest(player, count("nights", args)));
        }
    }

    /**
     * The holder sits down where they stand, until they sneak as anybody does to get off a seat, until something
     * hurts them, or for so many seconds at most. It is only ever done when asked for by a click: nobody is sat down
     * by a blow or a step, in the middle of whatever they were doing. The seat is the plugin's own, is seen by
     * nobody and is gone when they rise; they rise where they sat.
     *
     * <p>A guard that has a rule of its own for a player who gets onto something is asked that rule first
     * ({@link Ask#sit}). WorldGuard has one: it has a player off anything they get onto where they may not build and
     * neither riding nor interacting is allowed, and says so in chat (read in its code after a review, 2026-12-29),
     * and a seat taken and refused that way would have been paid for. Asked first, such a seat is not begun and costs
     * nothing.
     */
    static final class Perch extends Verb {
        Perch() { super(new Sense.Skill("perch", Set.of(Reach.ASKED), List.of(Dial.count("lasts", 30, 300)), false, false, false), 40, 1, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "sits you down where you stand until you sneak, for " + seconds(count("lasts", args)) + " at most";
        }
        @Override public String noun(List<String> args) { return "Seat"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || doing.reach() != Reach.ASKED || !bonds.maySit(player) || stage != null && stage.viewing(player)) return null;
            if (!Ask.sit(player, player.getLocation())) return null;
            return doing(doing, args, () -> bonds.sit(player, count("lasts", args) * 20L));
        }
    }
    /**
     * A young creature stays young, or grows on again: what the game's golden dandelion does to one, without one. Only
     * what the game itself would let a hand with that flower do: a creature that is young, of a kind that can be kept
     * so, and that keeps it by the game's own means, so it is kept across a restart as the game keeps it. It is asked
     * about as a creature tended by hand, and announced as the game announces the flower's use, so a plugin that would
     * not have it is obeyed.
     */
    static final class Keep extends Verb {
        static final List<String> WAYS = List.of("either", "young", "grow");
        Keep() { super(new Sense.Skill("keep", Set.of(Reach.MET), List.of(Dial.of("way", WAYS)), false, false, false), 40, 0, null); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return switch (value("way", args)) {
                case "young" -> "keeps it young, if it is young and growing";
                case "grow" -> "lets it grow up again, if it was kept young";
                default -> "keeps it young if it is young, or lets it grow up again if it was kept so";
            };
        }
        @Override public String noun(List<String> args) {
            return switch (value("way", args)) { case "young" -> "Lasting Youth"; case "grow" -> "Growing Season"; default -> "Dandelion Touch"; };
        }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            String way = value("way", args);
            if (bonds == null || !(doing.subject() instanceof LivingEntity body) || body instanceof Player || !bonds.keepable(player, body, way)) return null;
            if (!may(doing, body, false)) return null;
            return doing(doing, args, () -> bonds.keep(player, body, way));
        }
    }

    /**
     * The holder's own ender chest opens wherever they stand. It is the game's own chest and the game's own screen:
     * what is in it is theirs, nothing is made and nothing is lost, and a plugin that would not have a screen opened
     * is obeyed. Only when they ask for it by a click, as a bench is, since a screen that opens by itself takes the
     * game out of somebody's hands. No block is touched and nobody's ground is used, so no guard is asked.
     */
    static final class Stash extends Verb {
        Stash() { super(new Sense.Skill("stash", Set.of(Reach.ASKED), List.of(), false, false, false), 200, 0, null); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "opens your ender chest wherever you stand"; }
        @Override public String noun(List<String> args) { return "Ender Pocket"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || doing.reach() != Reach.ASKED || !bonds.mayBench(player)) return null;
            return doing(doing, args, () -> bonds.stash(player));
        }
    }

    /**
     * The way the holder came is marked behind them, for their eyes alone: a line of small lights along the last
     * blocks they walked, with one brighter light that runs back along it, so the way out of a cave or a wood is
     * there to follow. Shown only. Nothing is set down in the world, nobody else sees it, and it is gone when it
     * runs out, when the item is taken off, and when its holder dies, changes worlds or leaves.
     */
    static final class Trail extends Verb {
        Trail() {
            super(new Sense.Skill("trail", Set.of(Reach.HOLDER), List.of(Dial.count("long", 16, 128), Dial.count("lasts", 30, 300)), false, false, true), 100, 1, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String far = "the last " + count("long", args) + " blocks of the way you came";
            return kept ? "marks " + far + ", for your eyes alone" : "marks " + far + " for " + seconds(count("lasts", args)) + ", for your eyes alone";
        }
        @Override public String noun(List<String> args) { return "Way Back"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            int far = count("long", args);
            if (bonds == null || player.isDead() || bonds.trailed(player, far)) return null;
            return doing(doing, args, () -> bonds.trail(player, far, count("lasts", args) * 20L));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            int far = count("long", args);
            return new Sense.Kept(name(), "trail", far, () -> { var bonds = Bonds.live(); return bonds == null ? () -> { } : bonds.keepTrail(player, far); });
        }
    }

    /**
     * A grown animal the holder met is put in the mood to breed, as if they had fed it; or it and the nearest other of
     * its kind. Only where the game itself would have a hand with the right food do so, never a monster, and nothing
     * where nothing would come of it. It is asked about as a creature tended by hand, and announced as the game
     * announces an animal that was fed, so a plugin that would not have it is obeyed.
     */
    static final class Court extends Verb {
        Court() { super(new Sense.Skill("court", Set.of(Reach.MET), List.of(Dial.count("many", 1, 2)), false, false, false), 100, 100, "many"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return count("many", args) > 1 ? "puts it and the nearest other of its kind in the mood to breed, as if fed" : "puts it in the mood to breed, as if fed";
        }
        @Override public String noun(List<String> args) { return count("many", args) > 1 ? "Matchmaking" : "Courtship"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !(doing.subject() instanceof Animals body) || !bonds.courtable(body)) return null;
            boolean sits = sits(doing, body);
            if (sits && body instanceof org.bukkit.entity.Wolf || !may(doing, body, false)) return null;
            if (count("many", args) == 1) return doing(doing, args, () -> bonds.court(player, List.of(body)));
            // The nearest that may be tended. A blow traded with the one is no leave to handle the other.
            for (Animals other : bonds.mates(body, sits)) if (Ask.tend(player, other)) return doing(doing, args, () -> bonds.court(player, List.of(body, other)));
            return null;
        }
        /**
         * Whether a dog or a cat sits where it was told to, which matters to whom it has young with. A click tells one's
         * own to sit or to get up, and which of the two does not show yet when the click is answered.
         */
        private static boolean sits(Verb.Doing doing, Animals body) {
            if (!(body instanceof org.bukkit.entity.Wolf || body instanceof org.bukkit.entity.Cat)) return false;
            boolean clicked = doing.occasion() == obtuseloot.abilities.AbilityTrigger.ON_ENTITY_INSPECT;
            return clicked && doing.player().getUniqueId().equals(((org.bukkit.entity.Tameable) body).getOwnerUniqueId())
                    ? obtuseloot.abilities.effects.Gestures.told((org.bukkit.entity.Sittable) body) : Bonds.sits(body);
        }
    }

    /**
     * A boat is under the holder where they swim, and is gone once they are out of it. It is the game's own boat and
     * steered as any boat is, so nothing about how they move is the plugin's; it is no item before and none after, and
     * nobody can break one out of it. Only for somebody who swims at the top of open water when they ask for it, so not
     * for a diver, and nobody is put in a boat on dry land. Nobody can sit in a boat and crouch, so it comes when they
     * let go of the crouch, if there is one, at the top of the water though the crouch took them down. Whoever guards the water is asked whether they may set a boat down there and get
     * into it ({@link Ask#launch}).
     */
    static final class Skiff extends Verb {
        static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo");
        Skiff() { super(new Sense.Skill("skiff", Set.of(Reach.HOLDER), List.of(Dial.of("wood", WOODS)), false, false, false), 100, 0, null); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String wood = value("wood", args).replace('_', ' ');
            return "puts " + ("oa".indexOf(wood.charAt(0)) >= 0 ? "an " : "a ") + wood + (wood.equals("bamboo") ? " raft" : " boat") + " under you where you swim, until you get out";
        }
        @Override public String noun(List<String> args) { return value("wood", args).equals("bamboo") ? "Raft" : "Skiff"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || !bonds.mayBoard(player) || stage != null && stage.viewing(player) || !Ask.launch(player, player.getLocation())) return null;
            return doing(doing, args, () -> bonds.board(player, value("wood", args)));
        }
    }

    /**
     * The armor stands near the holder strike a pose, all the same one, and turn into it before everybody's eyes. The
     * pose is the ability's own: each part of the body is a dial, so a line hands its pose down and a birth that
     * turns one dial moves one limb a little: kin stand alike, and the longer two lines have been apart the less they
     * do. Where all of them strike it already they stand as they did before. Only when asked for by a click, on stands
     * the holder may handle, and never on one that is hidden, a marker or not to be hurt: those are somebody's
     * machinery. A stand without arms is given arms to pose with; they are taken back with the pose, if its hands are
     * empty.
     */
    static final class Pose extends Verb {
        /** Head, body, left arm, right arm and legs, each in steps from one end to the other, in degrees; neighbours are near each other. */
        private static final double[][] HEAD = {{35, 0, 0}, {15, 0, 0}, {0, 0, 0}, {0, -30, 0}, {0, -60, 0}, {-25, -30, 0}, {-35, 0, 0}, {-15, 0, 15}};
        private static final double[][] BODY = {{0, -24, 0}, {0, -12, 0}, {0, 0, 0}, {0, 12, 0}, {0, 24, 0}, {8, 12, 0}, {14, 0, 0}, {-8, 0, 0}};
        /** The left arm; the right is the same seen in a mirror. */
        private static final double[][] ARM = {{0, 0, -5}, {-15, 0, -20}, {0, 0, -55}, {0, 0, -90}, {0, 0, -130}, {-10, 0, -170}, {-150, 0, -20}, {-120, 0, 0}, {-85, 0, 0}, {-60, 40, 0}};
        /** The left leg and the right. */
        private static final double[][] LEGS = {{0, 0, 0, 0, 0, 0}, {-1, 0, -1, 1, 0, 1}, {0, 0, -12, 0, 0, 12}, {-20, 0, -6, 20, 0, 6}, {-40, 0, 0, 35, 0, 0}, {-75, 0, 0, 10, 0, 0}, {-90, 0, -8, 45, 0, 4}, {-90, -25, 0, -90, 25, 0}};
        Pose() {
            super(new Sense.Skill("pose", Set.of(Reach.ASKED), List.of(Dial.count("wide", 2, 8), Dial.count("head", 0, HEAD.length - 1), Dial.count("body", 0, BODY.length - 1),
                    Dial.count("left", 0, ARM.length - 1), Dial.count("right", 0, ARM.length - 1), Dial.count("legs", 0, LEGS.length - 1)), false, false, false), 40, 5, "wide");
        }
        /** The pose as eighteen angles in degrees: head, body, left arm, right arm, left leg, right leg. */
        double[] angles(List<String> args) {
            double[] head = HEAD[count("head", args)], body = BODY[count("body", args)], left = ARM[count("left", args)], right = ARM[count("right", args)], legs = LEGS[count("legs", args)];
            return new double[]{head[0], head[1], head[2], body[0], body[1], body[2], left[0], left[1], left[2], right[0], -right[1], -right[2], legs[0], legs[1], legs[2], legs[3], legs[4], legs[5]};
        }
        private String figure(List<String> args) {
            var figure = new StringBuilder();
            for (String part : List.of("head", "body", "left", "right", "legs")) figure.append(figure.isEmpty() ? "" : " ").append(count(part, args) + 1);
            return figure.toString();
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "has the armor stands within " + blocks(count("wide", args)) + " of you strike its pose (" + figure(args) + "), or stand as they did before";
        }
        @Override public String noun(List<String> args) { return "Tableau"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var bonds = Bonds.live();
            Player player = doing.player();
            if (bonds == null || doing.reach() != Reach.ASKED || player.isDead()) return null;
            var stands = new ArrayList<org.bukkit.entity.ArmorStand>();
            for (var stand : bonds.stands(player, count("wide", args))) if (Ask.arrange(player, stand)) stands.add(stand);
            return stands.isEmpty() ? null : doing(doing, args, () -> bonds.pose(player, List.copyOf(stands), angles(args)));
        }
    }
}
