package obtuseloot.abilities.verbs;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the verbs of 2026-12-28 are made of: a tune's notes, and what a creature's kind lends. */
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
}
