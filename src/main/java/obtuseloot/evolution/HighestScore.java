package obtuseloot.evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Picks the highest-scoring option. Tied options are settled by the item's own seed: the same item gets the same answer
 * on every server start, and tied items do not all collapse onto one option.
 */
public final class HighestScore {
    private HighestScore() {
    }

    /** {@code scores} must have a fixed iteration order, which {@code Map.of} and {@code Map.copyOf} do not. */
    public static String of(Map<String, Double> scores, long artifactSeed) {
        List<String> best = new ArrayList<>();
        double highest = Double.NEGATIVE_INFINITY;
        for (Map.Entry<String, Double> entry : scores.entrySet()) {
            int comparison = Double.compare(entry.getValue(), highest);
            if (comparison > 0) {
                best.clear();
                highest = entry.getValue();
            }
            if (comparison >= 0) {
                best.add(entry.getKey());
            }
        }
        if (best.isEmpty()) {
            throw new IllegalArgumentException("No options to choose from");
        }
        return best.get((int) Math.floorMod(artifactSeed, (long) best.size()));
    }
}
