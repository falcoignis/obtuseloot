package obtuseloot.abilities.verbs;

import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Sense.Dial;
import obtuseloot.abilities.sense.Sense.Reach;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

/**
 * The verbs that show a picture made of the game's own display things (2026-12-30), kept by {@link Images}. Like every
 * verb they know no ability and never decide when they are used. None of them changes anything in the world, so no guard
 * of the ground is asked.
 */
final class ImageVerbs {
    private ImageVerbs() { }

    /**
     * A ghost of the holder goes the last of their way again, as fast as they went it, for their eyes alone: to race, or
     * to see how they came. Only where they stood is gone over again; nothing they did is done again. Where they have
     * hardly moved there is nothing to go over, and nothing is spent.
     */
    static final class Ghost extends Verb {
        Ghost() { super(new Sense.Skill("ghost", Set.of(Reach.HOLDER), List.of(Dial.count("back", 5, Images.LONGEST)), false, false, false), 60, 5, "back"); }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "sends a ghost of you over the way you went in the last " + seconds(count("back", args)) + ", for your eyes alone";
        }
        @Override public String noun(List<String> args) { return "Ghost"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var images = Images.live();
            Player player = doing.player();
            if (images == null || player.isDead() || images.haunted(player)) return null;
            var way = images.way(player, count("back", args));
            return way.isEmpty() ? null : doing(doing, args, () -> images.ghost(player, way));
        }
    }

    /**
     * The land around the holder stands before them as a small model, as high as a table: what lies open to the sky, as
     * their game has it already, and their own small head where they are on it. Only when they asked for it by a click:
     * it stands where they look. Not under a ceiling as the Nether has, where the top of the land is only that ceiling.
     */
    static final class Model extends Verb {
        Model() {
            super(new Sense.Skill("model", Set.of(Reach.ASKED), List.of(Dial.count("far", 16, 64), Dial.count("lasts", 10, 60)), false, false, false), 100, 5, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "sets up the land within " + blocks(count("far", args)) + " as a small model before you for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Diorama"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var images = Images.live();
            Player player = doing.player();
            if (images == null || doing.reach() != Reach.ASKED || player.isDead() || images.modelled(player)) return null;
            var at = images.table(player);
            if (at == null) return null;
            int far = count("far", args);
            var land = images.land(player, far);
            return land == null ? null : doing(doing, args, () -> images.model(player, at, land, far, count("lasts", args) * 20L));
        }
    }

    /**
     * Small images of the blocks the holder broke, or that a blast near them took, stand where the blocks stood, for
     * the holder's eyes alone, until something stands there again. Where nothing is missing nothing is spent.
     */
    static final class Ruins extends Verb {
        Ruins() {
            super(new Sense.Skill("ruins", Set.of(Reach.HOLDER), List.of(Dial.count("wide", 3, 12), Dial.count("lasts", 10, 60)), false, false, false), 60, 2, "lasts");
        }
        @Override public String says(List<String> args, boolean self, boolean kept) {
            return "shows you the blocks you broke or a blast took within " + blocks(count("wide", args)) + ", where they stood, for " + seconds(count("lasts", args));
        }
        @Override public String noun(List<String> args) { return "Afterimage"; }
        @Override public boolean once() { return true; }
        @Override public Sense.Act act(Stage stage, Verb.Doing doing, List<String> args) {
            var images = Images.live();
            Player player = doing.player();
            if (images == null || player.isDead() || images.ruined(player)) return null;
            var lost = images.lost(player, count("wide", args));
            return lost.isEmpty() ? null : doing(doing, args, () -> images.ruins(player, lost, count("lasts", args) * 20L));
        }
    }
}
