package obtuseloot.abilities.verbs;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the verbs of 2026-12-27 are made of: a tune's notes, and what a creature's kind lends. */
class LaterVerbsTest {
    @Test void aTuneIsFiveNotesOfAScaleTheGameCanPlayAndEachIsADialOfItsOwn() {
        var tune = new Verbs.Tune();
        assertEquals(List.of("voice", "first", "second", "third", "fourth", "fifth"), tune.skill().dials().stream().map(dial -> dial.name()).toList());
        for (int at = 1; at < Verbs.Tune.SCALE.length; at++) assertTrue(Verbs.Tune.SCALE[at] > Verbs.Tune.SCALE[at - 1]);
        assertTrue(Verbs.Tune.SCALE[0] >= 0 && Verbs.Tune.SCALE[Verbs.Tune.SCALE.length - 1] <= 24, "the game plays two octaves");
        assertArrayEquals(new int[] {0, 4, 9, 12, 16}, tune.halfSteps(List.of("harp", "0", "2", "4", "5", "7")));
        // A note that cannot be read is the lowest, as any dial that cannot be read is its first value.
        assertArrayEquals(new int[] {0, 0, 0, 0, 21}, tune.halfSteps(tune.skill().settled(List.of("harp", "x", "10", "", "0", "9"))));
        assertEquals("plays its tune on a bell (10 1 5 5 2)", tune.says(List.of("bell", "9", "0", "4", "4", "1"), true, false));
        assertEquals("Bell Refrain", tune.noun(List.of("bell", "9", "0", "4", "4", "1")));
        assertEquals(0, tune.ticks(List.of("bell", "9", "0", "4", "4", "1")));
    }

    @Test void whatAKindLendsMovesABodyOrLetsItSeeOrBreatheAndNeverMakesABlowHarderOrSofter() {
        var lends = Set.copyOf(Verbs.Mimic.LENDS.values());
        assertEquals(Set.of("dolphins_grace", "water_breathing", "glowing", "night_vision", "slow_falling", "jump_boost", "speed", "fire_resistance", "levitation"), lends);
        for (String kind : Verbs.Mimic.LENDS.keySet()) assertTrue(kind.matches("[a-z_]+"), kind);
        assertFalse(Verbs.Mimic.LENDS.containsKey("player"));
        assertEquals("water_breathing", Verbs.Mimic.LENDS.get("turtle"));
        assertEquals("lets you take after it for 30 s", new Verbs.Mimic().says(List.of("30"), false, false));
        assertEquals("carries you along with it for up to 10 s", new Verbs.Hitch().says(List.of("10"), false, false));
    }

    // What the verbs of the air (2026-12-27, later) are made of.

    @Test void aGlideAndASpringEachHaveOneDialAndSayWhatTheyDo() {
        var soar = new MoreVerbs.Soar();
        assertEquals(List.of("lasts"), soar.skill().dials().stream().map(dial -> dial.name()).toList());
        assertEquals("lets you glide without wings for up to 10 s", soar.says(List.of("10"), true, false));
        assertEquals("Wingspan", soar.noun(List.of("10")));
        // A number outside the dial cannot be read, and what cannot be read is the dial's first value, as everywhere.
        assertEquals(List.of("2"), soar.skill().settled(List.of("1")), "no glide is shorter than two seconds");
        assertEquals(List.of("2"), soar.skill().settled(List.of("99")), "or longer than twenty");
        assertEquals(List.of("20"), soar.skill().settled(List.of("20")));

        var bounce = new MoreVerbs.Bounce();
        assertEquals(List.of("times"), bounce.skill().dials().stream().map(dial -> dial.name()).toList());
        assertEquals("has your next hard landing within a minute throw you back up unhurt", bounce.says(List.of("1"), true, false));
        assertEquals("has your next 3 hard landings within a minute throw you back up unhurt", bounce.says(List.of("3"), true, false));
        assertEquals(List.of("5"), bounce.skill().settled(List.of("5")));
        assertEquals(List.of("1"), bounce.skill().settled(List.of("9")), "no spring holds more than five landings");
        assertFalse(soar.skill().show() || bounce.skill().show(), "both move a body: neither is for show");
    }

    @Test void aBurstIsTheGamesOwnFireworkInTheItemsShapeAndColorsAndIsForShowOnly() {
        var flare = new MoreVerbs.Flare();
        assertEquals(List.of("shape", "first", "then", "finish"), flare.skill().dials().stream().map(dial -> dial.name()).toList());
        assertTrue(flare.skill().show(), "seen and heard, nothing else");
        assertEquals(0, flare.ticks(List.of("star", "red", "yellow", "trail")));
        assertEquals(16, MoreVerbs.Flare.COLORS.size());
        for (String color : MoreVerbs.Flare.COLORS) assertEquals(color, org.bukkit.DyeColor.valueOf(color.toUpperCase(java.util.Locale.ROOT)).name().toLowerCase(java.util.Locale.ROOT));

        var star = MoreVerbs.Flare.effect("star", "red", "yellow", "trail");
        assertEquals(org.bukkit.FireworkEffect.Type.STAR, star.getType());
        assertEquals(List.of(org.bukkit.DyeColor.RED.getFireworkColor()), star.getColors());
        assertEquals(List.of(org.bukkit.DyeColor.YELLOW.getFireworkColor()), star.getFadeColors());
        assertTrue(star.hasTrail() && !star.hasFlicker());
        var both = MoreVerbs.Flare.effect("creeper", "lime", "lime", "both");
        assertEquals(org.bukkit.FireworkEffect.Type.CREEPER, both.getType());
        assertTrue(both.hasTrail() && both.hasFlicker());
        var twinkle = MoreVerbs.Flare.effect("large_ball", "light_blue", "white", "twinkle");
        assertEquals(org.bukkit.FireworkEffect.Type.BALL_LARGE, twinkle.getType());
        assertTrue(!twinkle.hasTrail() && twinkle.hasFlicker());
        // Words that cannot be read give the first of each dial: a plain white ball.
        var plain = MoreVerbs.Flare.effect("?", "?", "?", "?");
        assertEquals(org.bukkit.FireworkEffect.Type.BALL, plain.getType());
        assertEquals(List.of(org.bukkit.DyeColor.WHITE.getFireworkColor()), plain.getColors());
        assertTrue(!plain.hasTrail() && !plain.hasFlicker());
        // Every shape the dial has is one of the game's, and no two are the same.
        assertEquals(5, MoreVerbs.Flare.SHAPES.stream().map(shape -> MoreVerbs.Flare.effect(shape, "red", "red", "plain").getType()).distinct().count());

        assertEquals("lights a harmless red star that fades to yellow there", flare.says(List.of("star", "red", "yellow", "trail"), false, false));
        assertEquals("lights a harmless light blue great burst above you", flare.says(List.of("large_ball", "light_blue", "light_blue", "plain"), true, false));
        assertEquals("Red Star", flare.noun(List.of("star", "red", "yellow", "trail")));
        assertEquals("Lime Creeper Face", flare.noun(List.of("creeper", "lime", "lime", "both")));
        // A line differs from its kin by one dial: the next of kin of a red star is a red something else, or a star of another color.
        assertEquals(List.of("star", "red", "yellow", "trail"), flare.skill().settled(List.of("star", "red", "yellow", "trail")));
    }
}
