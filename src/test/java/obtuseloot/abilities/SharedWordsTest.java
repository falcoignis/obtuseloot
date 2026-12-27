package obtuseloot.abilities;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Comparing two abilities' words by their numbers must count exactly what comparing them as sets counts. */
class SharedWordsTest {
    @Test
    void numbersCountTheSameSharedWordsAsSets() {
        List<String> words = List.of("reveal", "ore", "pulse", "ward", "herd", "trail", "echo", "light", "door", "bell", "tide", "root");
        Random random = new Random(7);
        for (int round = 0; round < 2_000; round++) {
            Set<String> a = some(words, random), b = some(words, random);
            int[] aIds = AbilityDiversityIndex.ids(a), bIds = AbilityDiversityIndex.ids(b);
            assertNotNull(aIds);
            assertEquals(a.size(), aIds.length);
            double sets = AbilityDiversityIndex.jaccard(a, b);
            assertEquals(sets, AbilityDiversityIndex.jaccard(a, aIds, b, bIds), 0.0D, a + " " + b);
            assertEquals(sets, AbilityDiversityIndex.jaccard(a, null, b, bIds), 0.0D, "without numbers it is compared as sets");
            assertEquals(sets, AbilityDiversityIndex.jaccard(a, aIds, b, null), 0.0D);
        }
        assertEquals(1.0D, AbilityDiversityIndex.jaccard(Set.of(), new int[0], Set.of(), new int[0]), 0.0D, "nothing is like nothing");
        assertEquals(0.0D, AbilityDiversityIndex.jaccard(Set.of("ore"), AbilityDiversityIndex.ids(Set.of("ore")), Set.of(), new int[0]), 0.0D);
    }

    private static Set<String> some(List<String> words, Random random) {
        Set<String> out = new LinkedHashSet<>();
        for (int i = random.nextInt(8); i > 0; i--) out.add(words.get(random.nextInt(words.size())));
        return out;
    }
}
