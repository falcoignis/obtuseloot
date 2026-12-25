package obtuseloot.ecology;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.Rarity;
import obtuseloot.persistence.ArtifactProfileCodec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MakesTest {
    @Test void anItemIsRareByWhatWasMadeLatelyAndNothingIsRareAmongFew() {
        var makes = new Makes();
        for (int i = 0; i < Makes.ENOUGH - 1; i++) assertEquals(Rarity.COMMON, makes.rank(1 + i % 4), "too few to compare with");
        assertEquals(Rarity.COMMON, makes.rank(40), "the thirty-second has thirty-one before it");
        // Now 32 are known: eight each of 1, 2 and 3, seven of 4 and one of 40.
        assertEquals(Rarity.COMMON, makes.rank(1));
        assertEquals(Rarity.COMMON, makes.rank(2), "more than half do as much");
        assertEquals(Rarity.UNCOMMON, makes.rank(3));
        assertEquals(Rarity.RARE, makes.rank(5), "only the one of 40 does as much");
        var even = new Makes();
        for (int i = 0; i < 32; i++) even.rank(2);
        assertEquals(Rarity.EPIC, even.rank(3), "one in thirty-three");
        assertEquals(Rarity.COMMON, Rarity.of(.51)); assertEquals(Rarity.UNCOMMON, Rarity.of(.5)); assertEquals(Rarity.RARE, Rarity.of(.125)); assertEquals(Rarity.EPIC, Rarity.of(1 / 32.0));
    }

    @Test void onlyTheLastAreKeptAndTheyOutliveARestart() {
        var pool = new LocalInheritancePool();
        assertFalse(pool.encode().contains("made"), "a place that made nothing is stored as before");
        for (int i = 0; i < Makes.KEPT + 10; i++) pool.makes().rank(i);
        var kept = pool.makes().snapshot();
        assertEquals(Makes.KEPT, kept.size()); assertEquals(10, kept.getFirst()); assertEquals(Makes.KEPT + 9, kept.getLast());
        assertEquals(kept, LocalInheritancePool.decode(pool.encode()).makes().snapshot());
        assertEquals(List.of(), LocalInheritancePool.decode(new LocalInheritancePool().encode()).makes().snapshot());
    }

    @Test void anItemKeepsItsRarityUntilWhatItDoesChanges() {
        Artifact item = LocalInheritancePoolTest.item(3);
        assertEquals(Rarity.COMMON, item.getRarity()); assertFalse(item.ranked(0)); assertFalse(item.ranked(2));
        assertFalse(ArtifactProfileCodec.encode(item).contains("rarity"), "an item never ranked is stored as before");
        item.setRarity(Rarity.RARE, 5);
        assertTrue(item.ranked(5)); assertFalse(item.ranked(6));
        var read = ArtifactProfileCodec.decode(item.getArtifactStorageKey(), ArtifactProfileCodec.encode(item));
        assertEquals(Rarity.RARE, read.getRarity()); assertTrue(read.ranked(5));
        assertThrows(IllegalArgumentException.class, () -> item.setRarity(null, 5));
    }
}
