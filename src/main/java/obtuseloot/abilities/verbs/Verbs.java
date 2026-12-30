package obtuseloot.abilities.verbs;

import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Sense.Dial;
import obtuseloot.abilities.sense.Sense.Reach;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every plain thing an evolved ability can do, by name. The words a dial may take are the game's own names for its
 * particles, sounds and effects, read from the server, so a new version of the game brings new ones without a change here.
 */
public final class Verbs {
    /** The game's own names. Tests have no server and supply their own. */
    public interface Words {
        List<String> particles();
        List<String> sounds();
        List<String> effects();
    }

    private final Map<String, Verb> byName = new LinkedHashMap<>();
    public Verbs(Words words) {
        for (Verb verb : List.of(new Push(), new Toss(), new Hold(), new View(), new Size(), new Put(), new Swap(),
                new Show(words.particles()), new Sound(words.sounds()), new Give(words.effects()),
                new MoreVerbs.Carry(), new MoreVerbs.Ride(), new MoreVerbs.Tether(), new MoreVerbs.Lure(), new MoreVerbs.Recall(),
                new MoreVerbs.Guide(), new MoreVerbs.Gather(), new MoreVerbs.Lantern(), new MoreVerbs.Strew(),
                new Follow(), new MoreVerbs.Sky(), new Hitch(), new Mimic(), new Tune(),
                new MoreVerbs.Soar(), new MoreVerbs.Bounce(), new MoreVerbs.Flare(),
                new MoreVerbs.Weight(), new MoreVerbs.Slide(), new MoreVerbs.Longer(), new MoreVerbs.Tint(),
                new MoreVerbs.Beacon(), new MoreVerbs.Window(),
                new MoreVerbs.Stride(), new MoreVerbs.Hush(), new MoreVerbs.Bench(),
                new MoreVerbs.Vantage(), new MoreVerbs.Gauge(), new MoreVerbs.Douse(),
                new MoreVerbs.Soak(), new MoreVerbs.Dye(), new MoreVerbs.Camp(),
                new MoreVerbs.Peal(), new MoreVerbs.Rest(), new MoreVerbs.Perch(),
                new MoreVerbs.Keep(), new MoreVerbs.Stash(), new MoreVerbs.Trail(),
                new MoreVerbs.Court(), new MoreVerbs.Skiff(), new MoreVerbs.Pose(),
                new ImageVerbs.Ghost(), new ImageVerbs.Model(), new ImageVerbs.Ruins())) byName.put(verb.name(), verb);
    }
    public Verb get(String name) { return byName.get(name); }
    public Collection<Verb> all() { return byName.values(); }

    // ------------------------------------------------------------------ moving

    /** The holder is thrown: up, toward a thing, away from it or over it. With no thing, the way they look. */
    static final class Push extends Verb {
        Push() {
            super(new Sense.Skill("push", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.of("way", List.of("up", "to", "from", "over")), Dial.count("far", 1, 6)),
                    false, false, false), 40, 20, "far");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return switch (value("way", args)) {
                case "up" -> "throws you about " + blocks(count("far", args)) + " up";
                case "to" -> self ? "throws you forward" : "throws you toward it";
                case "from" -> self ? "throws you back" : "throws you back from it";
                default -> self ? "sends you on a long leap" : "vaults you over it";
            };
        }
        @Override public String noun(List<String> args) {
            return switch (value("way", args)) { case "up" -> "Leap"; case "to" -> "Lunge"; case "from" -> "Recoil"; default -> "Vault"; };
        }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            if (player.isInsideVehicle() || player.isGliding() || player.isSwimming()) return null;
            int far = count("far", args);
            var from = player.getLocation();
            Vector toward, velocity;
            double height = 1;
            if (doing.self()) toward = from.getDirection().setY(0);
            else {
                toward = new Vector(doing.at().x() - from.getX(), 0, doing.at().z() - from.getZ());
                if (doing.subject() instanceof Entity entity) height = entity.getHeight();
                height += Math.max(0, doing.at().y() - from.getY());
            }
            double distance = doing.self() ? 0 : toward.length();
            if (toward.lengthSquared() < 1e-6) toward = from.getDirection().setY(0);
            if (toward.lengthSquared() < 1e-6) toward = new Vector(1, 0, 0);
            toward.normalize();
            switch (value("way", args)) {
                case "up" -> velocity = new Vector(0, Motion.rise(far), 0);
                case "to" -> velocity = toward.multiply(Motion.dash(far)).setY(0.25);
                case "from" -> velocity = toward.multiply(-Motion.dash(far)).setY(0.25);
                default -> velocity = Motion.arc(toward, distance + 1.5 + far * 0.5, height + 1);
            }
            Vector thrown = velocity;
            double fall = Math.max(far, height + 1) + 3;
            return doing(doing, args, () -> stage.push(player, thrown, fall));
        }
    }

    /** A creature the holder met, or a shot of their own, is thrown: up, toward the holder or away. */
    static final class Toss extends Verb {
        Toss() {
            super(new Sense.Skill("toss", Set.of(Reach.MET, Reach.OWN), List.of(Dial.of("way", List.of("up", "to", "from")), Dial.count("far", 1, 6)),
                    false, false, false), 40, 20, "far");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return switch (value("way", args)) {
                case "up" -> "throws it about " + blocks(count("far", args)) + " up";
                case "to" -> "pulls it toward you";
                default -> "throws it away from you";
            };
        }
        @Override public String noun(List<String> args) { return switch (value("way", args)) { case "up" -> "Heave"; case "to" -> "Pull"; default -> "Shove"; }; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            if (!(doing.subject() instanceof Entity thrown) || !thrown.isValid() || thrown.isInsideVehicle() || !may(doing, thrown, true)) return null;
            int far = count("far", args);
            var from = doing.player().getLocation();
            var away = thrown.getLocation().toVector().subtract(from.toVector()).setY(0);
            if (away.lengthSquared() < 1e-6) away = from.getDirection().setY(0);
            if (away.lengthSquared() < 1e-6) away = new Vector(1, 0, 0);
            away.normalize();
            Vector velocity = switch (value("way", args)) {
                case "up" -> new Vector(0, Motion.rise(far), 0);
                case "to" -> away.multiply(-Motion.dash(far)).setY(0.25);
                default -> away.multiply(Motion.dash(far)).setY(0.25);
            };
            return doing(doing, args, () -> stage.toss(thrown, velocity));
        }
    }

    /** The holder is taken to a thing that is near enough, as an ender pearl would take them. */
    static final class Put extends Verb {
        Put() { super(new Sense.Skill("put", Set.of(Reach.TOWARD), List.of(Dial.count("within", 4, 48)), false, false, false), 60, 5, "within"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "takes you there if it is within " + blocks(count("within", args)); }
        @Override public String noun(List<String> args) { return "Blink"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            var here = player.getLocation();
            var there = new Location(player.getWorld(), doing.at().x(), doing.at().y(), doing.at().z(), here.getYaw(), here.getPitch());
            if (player.isInsideVehicle() || there.distanceSquared(here) > Math.pow(count("within", args), 2) || there.distanceSquared(here) < 1) return null;
            var spot = Stage.standing(player, there);
            // Whoever guards the place is asked before the holder is on their way; the teleport itself asks once more, as a pearl does.
            return spot == null || !obtuseloot.protection.Ask.enter(player, spot) ? null : doing(doing, args, () -> stage.put(player, spot));
        }
    }

    /** The holder and a creature they met change places. */
    static final class Swap extends Verb {
        Swap() { super(new Sense.Skill("swap", Set.of(Reach.MET), List.of(), false, false, false), 200, 0, null); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "swaps your place with it"; }
        @Override public String noun(List<String> args) { return "Exchange"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            if (!(doing.subject() instanceof LivingEntity other) || !other.isValid() || other.isInsideVehicle() || doing.player().isInsideVehicle()) return null;
            // The other is carried off against its will, and the holder arrives where it stood.
            if (!may(doing, other, true) || !obtuseloot.protection.Ask.enter(doing.player(), other.getLocation())) return null;
            return doing(doing, args, () -> stage.swap(doing.player(), other));
        }
    }

    // ------------------------------------------------------------------ lasting

    /** Something hangs where it is: the holder, a creature they met, a shot of their own. A shot goes on afterwards as it was going. */
    static final class Hold extends Verb {
        Hold() { super(new Sense.Skill("hold", Set.of(Reach.HOLDER, Reach.MET, Reach.OWN), List.of(Dial.count("lasts", 1, 30)), false, false, false), 40, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return (self ? "holds you in the air for " : "holds it where it is for ") + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Halt"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            // Another player is never frozen: a blow that lands is no leave to take them out of the fight.
            if (!(doing.subject() instanceof Entity held) || !held.isValid() || held.isInsideVehicle() || held instanceof Player && !doing.self() || stage.holding(held)) return null;
            // Whoever glides by an item is not hung in the air out of the glide they have just paid for.
            if (held instanceof Player glides && stage.aloft().gliding(glides)) return null;
            // Nor is whoever stands on the ground: the game ends a flight there at once (Stage.onStopFlying), so it would
            // be paid for and hold nobody (found 2026-12-29 by a review). At a jump they are leaving the ground, though
            // the server still has them on it. Given up with this: a blast or another player's blow throws them up in
            // the same tick as it hurts them, and a hang begun at that hurt may have caught them on the way.
            if (held instanceof Player && held.isOnGround() && doing.occasion() != obtuseloot.abilities.AbilityTrigger.ON_JUMP) return null;
            if (!(held instanceof LivingEntity) && !(held instanceof Projectile) || !may(doing, held, true)) return null;
            return doing(doing, args, () -> stage.hold(held, count("lasts", args) * 20L));
        }
    }

    /** The holder looks from where a thing is, for a while, and is back in their body afterwards. */
    static final class View extends Verb {
        View() { super(new Sense.Skill("view", Set.of(Reach.TOWARD), List.of(Dial.count("lasts", 2, 30)), false, false, false), 100, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "shows you the view from there for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Gaze"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            if (!stage.mayView(player)) return null;
            var at = doing.at();
            // Along the way a shot is going, looking down on where it is headed; otherwise on past the thing from the holder.
            Vector heading = doing.subject() instanceof Projectile shot && shot.getVelocity().setY(0).lengthSquared() > 1e-4 ? shot.getVelocity().setY(0)
                    : new Vector(at.x() - player.getLocation().getX(), 0, at.z() - player.getLocation().getZ());
            if (heading.lengthSquared() < 1e-6) heading = player.getLocation().getDirection().setY(0);
            if (heading.lengthSquared() < 1e-6) heading = new Vector(1, 0, 0);
            double up = doing.subject() instanceof Projectile ? 0.4 : doing.subject() instanceof Entity entity ? entity.getHeight() + 0.3 : 1.6;
            var place = new Location(player.getWorld(), at.x(), at.y() + up, at.z()).setDirection(heading);
            place.setPitch(doing.subject() instanceof Projectile ? 35 : 15);
            if (place.distanceSquared(player.getLocation()) > Stage.FARTHEST_VIEW * Stage.FARTHEST_VIEW) return null;
            return doing(doing, args, () -> stage.view(player, place, count("lasts", args) * 20L));
        }
    }

    /**
     * The holder's eyes go with something that moves, a shot of their own or a creature they met, and are back in their
     * body afterwards. It is over early when the shot lands or the creature dies or is gone too far.
     */
    static final class Follow extends Verb {
        Follow() { super(new Sense.Skill("follow", Set.of(Reach.OWN, Reach.MET), List.of(Dial.count("lasts", 2, 20)), false, false, false), 100, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "sends your eyes along with it for up to " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Outrider"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            if (!stage.mayView(player) || !(doing.subject() instanceof Entity led) || !led.isValid() || led.isDead() || led == player) return null;
            // Nobody looks out of another player's eyes. Nothing is done to what is followed, so nobody is asked about it.
            if (led instanceof Player || !(led instanceof LivingEntity) && !(led instanceof Projectile)) return null;
            if (!led.getWorld().equals(player.getWorld()) || led.getLocation().distanceSquared(player.getLocation()) > Stage.FARTHEST_VIEW * Stage.FARTHEST_VIEW) return null;
            return doing(doing, args, () -> stage.follow(player, led, count("lasts", args) * 20L));
        }
    }

    /** The holder, or a creature they met, becomes another size. The number is how tall a player then is, in half blocks. */
    static final class Size extends Verb {
        Size() {
            super(new Sense.Skill("size", Set.of(Reach.HOLDER, Reach.MET), List.of(Dial.count("tall", 1, 8), Dial.count("lasts", 5, 120)),
                    false, false, true), 60, 5, "lasts");
        }
        /** How many times the usual size: a player stands 1.8 blocks tall. */
        static double factor(int tall) { return tall / 2.0 / 1.8; }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            int tall = count("tall", args);
            if (self) return kept ? "keeps you about " + blocks(tall / 2.0) + " tall" : "makes you about " + blocks(tall / 2.0) + " tall for " + seconds(count("lasts", args));
            return "makes it " + Math.round(factor(tall) * 100) + "% of its size for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return count("tall", args) < 4 ? "Dwindling" : "Towering"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            if (!(doing.subject() instanceof LivingEntity body) || !body.isValid()) return null;
            double factor = factor(count("tall", args));
            return stage.roomFor(body, factor) && may(doing, body, true) ? doing(doing, args, () -> stage.size(body, factor, count("lasts", args) * 20L)) : null;
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            double factor = factor(count("tall", args));
            // Of two items that want another size, the one that wants the bigger change has its way.
            return new Sense.Kept(name(), "size", Math.abs(Math.log(factor)), () -> stage.keepSize(player, factor));
        }
    }

    /** One of the game's status effects, on the holder or on a creature they met. */
    static final class Give extends Verb {
        Give(List<String> effects) {
            super(new Sense.Skill("give", Set.of(Reach.HOLDER, Reach.MET), List.of(Dial.of("what", effects), Dial.count("lasts", 2, 60)), false, false, true), 40, 10, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            String effect = words(value("what", args));
            return kept ? "keeps " + effect + " on you" : (self ? "gives you " : "gives it ") + effect + " for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return title(value("what", args)); }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            if (!(doing.subject() instanceof LivingEntity on) || !on.isValid() || !stage.canGive(on, value("what", args), count("lasts", args) * 20)) return null;
            // What the game counts as good for a creature is help; anything else is done against its will.
            if (!may(doing, on, !stage.helps(value("what", args)))) return null;
            return doing(doing, args, () -> stage.give(on, value("what", args), count("lasts", args) * 20));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            String effect = value("what", args);
            return new Sense.Kept(name(), "give:" + effect, 1, () -> stage.keepEffect(player, effect));
        }
    }

    /**
     * The holder goes along with a shot of their own, sitting on it, and is set down where it comes to rest. A shot still
     * at hand is climbed onto; one farther off is joined as a pearl would take them there, and whoever guards the place
     * is asked. A hook on a line is no ride.
     */
    static final class Hitch extends Verb {
        Hitch() { super(new Sense.Skill("hitch", Set.of(Reach.OWN), List.of(Dial.count("lasts", 2, 20)), false, false, false), 200, 20, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "carries you along with it for up to " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Stowaway"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            if (!(doing.subject() instanceof Projectile shot) || shot instanceof org.bukkit.entity.FishHook || !stage.mayHitch(player, shot)) return null;
            // A shot that is landing carries nobody. The game tells of a landing before it marks the shot as landed, so
            // the stage would still let them on: they would be on it for a tick, be put back where they stood, and have
            // paid for that (found 2026-12-29 by reading the act against the game's order of things).
            if (doing.occasion() == obtuseloot.abilities.AbilityTrigger.ON_PROJECTILE_LAND) return null;
            return doing(doing, args, () -> stage.hitch(player, shot, count("lasts", args) * 20L));
        }
    }

    /** What a creature of that kind lends whoever takes after it, by the game's name for the effect, or null: for the evolution test world. */
    public static String lends(String kind) { return Mimic.LENDS.get(kind); }
    /**
     * The holder takes after a creature they met: what its kind is known for is theirs for a while. Nothing is done to
     * the creature, so nobody is asked about it. A kind that is not in {@link #LENDS} has nothing to lend, and neither
     * has another player.
     */
    static final class Mimic extends Verb {
        /** What each kind lends, both by the game's own names. Only what moves a body or lets it see or breathe: nothing that makes a blow harder or softer. */
        static final Map<String, String> LENDS = Map.ofEntries(
                Map.entry("dolphin", "dolphins_grace"),
                Map.entry("cod", "water_breathing"), Map.entry("salmon", "water_breathing"), Map.entry("tropical_fish", "water_breathing"),
                Map.entry("pufferfish", "water_breathing"), Map.entry("squid", "water_breathing"), Map.entry("turtle", "water_breathing"),
                Map.entry("axolotl", "water_breathing"), Map.entry("guardian", "water_breathing"), Map.entry("drowned", "water_breathing"),
                Map.entry("tadpole", "water_breathing"), Map.entry("nautilus", "water_breathing"),
                Map.entry("glow_squid", "glowing"),
                Map.entry("bat", "night_vision"), Map.entry("cat", "night_vision"), Map.entry("fox", "night_vision"),
                Map.entry("spider", "night_vision"), Map.entry("cave_spider", "night_vision"),
                Map.entry("chicken", "slow_falling"), Map.entry("parrot", "slow_falling"), Map.entry("bee", "slow_falling"),
                Map.entry("allay", "slow_falling"), Map.entry("phantom", "slow_falling"),
                Map.entry("rabbit", "jump_boost"), Map.entry("frog", "jump_boost"), Map.entry("goat", "jump_boost"), Map.entry("slime", "jump_boost"),
                Map.entry("horse", "speed"), Map.entry("skeleton_horse", "speed"), Map.entry("zombie_horse", "speed"),
                Map.entry("wolf", "speed"), Map.entry("ocelot", "speed"),
                Map.entry("strider", "fire_resistance"), Map.entry("blaze", "fire_resistance"), Map.entry("magma_cube", "fire_resistance"),
                Map.entry("shulker", "levitation"));
        Mimic() { super(new Sense.Skill("mimic", Set.of(Reach.MET), List.of(Dial.count("lasts", 5, 60)), false, false, false), 60, 10, "lasts"); }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "lets you take after it for " + seconds(count("lasts", args)); }
        @Override public String noun(List<String> args) { return "Mimicry"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            if (!(doing.subject() instanceof LivingEntity creature) || creature instanceof Player || !creature.isValid()) return null;
            String lends = LENDS.get(doing.at().kind());
            int ticks = count("lasts", args) * 20;
            if (lends == null || !stage.canGive(player, lends, ticks)) return null;
            return doing(doing, args, () -> stage.mimic(player, creature, lends, ticks));
        }
    }

    // ------------------------------------------------------------------ only for show

    /**
     * Five notes on one of the game's note sounds, where the holder or the thing is. It changes nothing. Each note is a
     * dial of its own, so a line hands its tune down and a birth that turns one dial moves one note a step: kin sound
     * alike, and the longer two lines have been apart the less they do.
     */
    static final class Tune extends Verb {
        static final List<String> VOICES = List.of("harp", "bell", "chime", "flute", "pling", "xylophone", "guitar", "banjo", "bit");
        /** Ten steps of a five-note scale, in half steps above the lowest note the game plays: any five of them sound well together. */
        static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21};
        private static final List<String> NOTES = List.of("first", "second", "third", "fourth", "fifth");
        Tune() {
            super(new Sense.Skill("tune", Set.of(Reach.HOLDER, Reach.TOWARD), dials(), false, true, false), 0, 0, null);
        }
        private static List<Dial> dials() {
            var dials = new java.util.ArrayList<Dial>();
            dials.add(Dial.of("voice", VOICES));
            for (String note : NOTES) dials.add(Dial.count(note, 0, SCALE.length - 1));
            return dials;
        }
        /** The tune as half steps above the lowest note. */
        int[] halfSteps(List<String> args) {
            int[] steps = new int[NOTES.size()];
            for (int at = 0; at < steps.length; at++) steps[at] = SCALE[count(NOTES.get(at), args)];
            return steps;
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            var notes = new StringBuilder();
            for (String note : NOTES) notes.append(notes.isEmpty() ? "" : " ").append(count(note, args) + 1);
            return "plays its tune on a " + words(value("voice", args)) + " (" + notes + ")";
        }
        @Override public String noun(List<String> args) { return title(value("voice", args)) + " Refrain"; }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            // A tune of the holder's own goes with them; one about a thing stays where the thing was.
            var at = doing.self() ? null : new Location(player.getWorld(), doing.at().x(), doing.at().y(), doing.at().z());
            return doing(doing, args, () -> stage.tune(player, at, value("voice", args), halfSteps(args)));
        }
    }

    /** Particles, in one of a few shapes, where the holder or the thing is. They change nothing. */
    static final class Show extends Verb {
        Show(List<String> particles) {
            super(new Sense.Skill("show", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.of("what", particles), Dial.of("shape", Motion.SHAPES)), false, true, true), 0, 0, null);
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return (kept ? "keeps " : "shows ") + "a " + value("shape", args) + " of " + words(value("what", args)) + (kept ? " about you" : "");
        }
        @Override public String noun(List<String> args) { return title(value("what", args)) + " " + title(value("shape", args)); }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            var at = doing.self() ? player.getLocation() : new Location(player.getWorld(), doing.at().x(), doing.at().y(), doing.at().z());
            double height = doing.self() ? player.getHeight() : doing.subject() instanceof Entity entity ? entity.getHeight() : 1;
            return doing(doing, args, () -> stage.show(player, at, height, value("what", args), value("shape", args)));
        }
        @Override public Sense.Kept keep(Stage stage, Player player, List<String> args) {
            String what = value("what", args), shape = value("shape", args);
            return new Sense.Kept(name(), "show:" + what + ":" + shape, 1, () -> stage.keepShow(player, what, shape));
        }
    }

    /** One of the game's sounds, where the holder or the thing is. It changes nothing. */
    static final class Sound extends Verb {
        Sound(List<String> sounds) {
            super(new Sense.Skill("sound", Set.of(Reach.HOLDER, Reach.TOWARD), List.of(Dial.of("what", sounds), Dial.count("pitch", 5, 20)), false, true, false), 0, 0, null);
        }
        @Override public String says(List<String> args, boolean self, boolean kept) { return "sounds like " + words(heard(value("what", args))); }
        /** "entity.zombie.ambient" is a zombie's ambient sound: the first word only says what kind of thing makes it. */
        private static String heard(String sound) { int dot = sound.indexOf('.'); return dot < 0 ? sound : sound.substring(dot + 1); }
        @Override public String noun(List<String> args) {
            String heard = heard(value("what", args));
            int dot = heard.indexOf('.');
            return title(dot < 0 ? heard : heard.substring(0, dot)) + " Call";
        }
        @Override public Sense.Act act(Stage stage, Doing doing, List<String> args) {
            Player player = doing.player();
            var at = doing.self() ? player.getLocation() : new Location(player.getWorld(), doing.at().x(), doing.at().y(), doing.at().z());
            return doing(doing, args, () -> stage.sound(player, at, value("what", args), count("pitch", args) / 10f));
        }
    }
}
