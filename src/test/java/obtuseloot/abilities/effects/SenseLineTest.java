package obtuseloot.abilities.effects;

import obtuseloot.abilities.sense.Sense;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Above the hotbar a new line takes the place of the one before, so what is told in one tick is sent as one line. */
class SenseLineTest {
    private static String plain(String styled) { return styled.replaceAll("\u00a7.", ""); }

    @Test void whatSeveralItemsTellInOneTickIsOneLine() {
        var first = SenseEffect.joined(null, MeasuredUtilityEffect.chat("Cow Sense: cow 3 blocks east | wheat 5 blocks north"), 7);
        assertEquals("Cow Sense: cow 3 blocks east | wheat 5 blocks north", plain(first.text()));
        assertEquals(plain(first.text()).length(), first.length(), "colors take no room");
        var both = SenseEffect.joined(first, MeasuredUtilityEffect.chat("Poppy Sense: poppy 6 blocks south"), 7);
        assertEquals("Cow Sense: cow 3 blocks east | wheat 5 blocks north" + Sense.BETWEEN + "Poppy Sense: poppy 6 blocks south", plain(both.text()));
        assertEquals(plain(both.text()).length(), both.length(), "which is what the next sense is told is taken");
        assertTrue(both.text().startsWith(first.text()), "the line that stood there is sent again with the new one behind it");
        assertNull(SenseEffect.joined(first, MeasuredUtilityEffect.chat(""), 7), "a sense that found no room sends nothing, and the line stays");
        assertNull(SenseEffect.joined(null, "", 7));
    }
}
