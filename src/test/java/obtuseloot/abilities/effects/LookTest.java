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

    @Test void aReadingGoesThroughTheBlocksOfItsKindOnlyAndABlocksStateIsReadOnce() {
        // A floor of stone below y 64 with one ore in it, air above; nothing can be read below y 60.
        var look = new Look<String>(0, 64, 0, 10, (x, y, z) -> y < 60 ? null : x == 3 && y == 62 && z == -2 ? "ore" : y < 64 ? "stone" : "air");
        look.widen(4);
        var found = new java.util.ArrayList<String>();
        look.each("ore", 4, (x, y, z) -> found.add(x + ":" + y + ":" + z));
        assertEquals(java.util.List.of("3:62:-2"), found);
        found.clear();
        look.each("ore", 2, (x, y, z) -> found.add(x + ":" + y + ":" + z));
        assertEquals(java.util.List.of(), found, "it stands three blocks off, and this reading sees two");
        look.each("gold", 4, (x, y, z) -> found.add("gold"));
        assertEquals(java.util.List.of(), found, "a kind that is not there costs nothing to go through");
        var stone = new java.util.TreeSet<String>();
        look.each("stone", 4, (x, y, z) -> stone.add(x + ":" + y + ":" + z));
        assertEquals(9 * 9 * 4 - 1, stone.size(), "four layers of nine by nine, less the ore; what cannot be read is no kind");
        look.widen(10);
        stone.clear();
        look.each("stone", 10, (x, y, z) -> { assertTrue(stone.add(x + ":" + y + ":" + z), "every block once, also after looking further"); });
        assertEquals(21 * 21 * 4 - 1, stone.size());
        stone.clear();
        look.each("stone", 4, (x, y, z) -> stone.add(x + ":" + y + ":" + z));
        assertEquals(9 * 9 * 4 - 1, stone.size(), "and a reading that sees less still gets only what lies within its reach");
        assertThrows(IllegalArgumentException.class, () -> new Look<String>(0, 0, 0, 10, (x, y, z) -> "air").widen(3).each("air", 4, (x, y, z) -> { }), "not read that far");

        var reads = new AtomicInteger();
        assertEquals("age=7", look.<String>more(3, 62, -2, () -> { reads.incrementAndGet(); return "age=7"; }));
        assertEquals("age=7", look.<String>more(3, 62, -2, () -> { reads.incrementAndGet(); return "age=0"; }), "what was found out is kept for this moment");
        assertEquals(1, reads.get());
        assertThrows(IllegalArgumentException.class, () -> new Look<String>(0, 0, 0, 10, (x, y, z) -> "air").widen(3).more(4, 0, 0, () -> "x"));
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
