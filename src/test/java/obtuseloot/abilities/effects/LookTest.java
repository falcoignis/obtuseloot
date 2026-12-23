package obtuseloot.abilities.effects;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LookTest {
    @Test void everyBlockIsReadOnceHoweverOftenAndHoweverFarSomebodyAsks() {
        var reads = new AtomicInteger();
        var look = new Look<String>(100, 64, -7, 10, (x, y, z) -> { reads.incrementAndGet(); return y < 62 ? null : x + ":" + y + ":" + z; });
        look.widen(3);
        assertEquals(7 * 7 * 7, reads.get());
        assertEquals("103:62:-10", look.at(103, 62, -10));
        assertNull(look.at(100, 61, -7), "nothing can be read there");
        look.widen(2);
        look.widen(3);
        assertEquals(7 * 7 * 7, reads.get(), "nothing is read again");
        assertThrows(IllegalArgumentException.class, () -> look.at(104, 64, -7), "not read yet");
        look.widen(10);
        assertEquals(21 * 21 * 21, reads.get(), "only what lay further out was read");
        assertEquals("90:74:3", look.at(90, 74, 3));
        assertEquals("103:62:-10", look.at(103, 62, -10), "and what was read before stays");
        assertThrows(IllegalArgumentException.class, () -> look.widen(11));
    }

    @Test void whoeverAsksAboutTheSameSpotAtTheSameMomentSharesOneLook() {
        var made = new AtomicInteger();
        var looks = new Look.Shared<String, String>(2);
        java.util.function.Supplier<Look<String>> fresh = () -> { made.incrementAndGet(); return new Look<>(0, 0, 0, 1, (x, y, z) -> "stone"); };
        var first = looks.at(7, "here", fresh);
        assertSame(first, looks.at(7, "here", fresh), "the same spot in the same tick");
        assertNotSame(first, looks.at(7, "there", fresh), "another spot");
        assertEquals(2, made.get());
        var third = looks.at(7, "elsewhere", fresh);
        assertNotSame(third, looks.at(7, "elsewhere", fresh), "only so many are kept; the rest read for themselves");
        assertSame(first, looks.at(7, "here", fresh), "and those kept stay");
        assertEquals(4, made.get());
        assertNotSame(first, looks.at(8, "here", fresh), "a tick later the world may have changed");
        assertNotSame(first, looks.at(7, "here", fresh), "and nothing is kept from an earlier one");
    }
}
