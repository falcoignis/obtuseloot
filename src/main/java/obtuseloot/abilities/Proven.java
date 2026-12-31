package obtuseloot.abilities;

import java.util.Map;
import java.util.Set;

/**
 * What an item's abilities have measurably been of use by lately: by ability, the parts that were, each by its place in
 * {@link obtuseloot.abilities.sense.Sense#tell}. An ability that was of use without any part being known, as one made by
 * hand, stands here with none.
 */
public record Proven(Map<String, Set<Integer>> parts) {
    public static final Proven NOTHING = new Proven(Map.of());
    public Proven { parts = Map.copyOf(parts); }
    boolean ability(String id) { return parts.containsKey(id); }
    Set<Integer> of(String id) { return parts.getOrDefault(id, Set.of()); }
}
