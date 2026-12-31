package obtuseloot.abilities.sense;

import java.util.List;
import java.util.Map;

/**
 * Which parts of an evolved ability stand behind an outcome, each by its place in {@link Sense#tell}. Abilities made by
 * hand have none. {@code did} are the parts that did what the outcome counts for. {@code named} says of each thing the
 * holder was told about, or something was done to, which parts it came from: whichever thing they go on to deal with,
 * those parts were of use.
 */
public record Parts(List<Integer> did, Map<String, List<Integer>> named) {
    public static final Parts NONE = new Parts(List.of(), Map.of());
    public Parts { did = List.copyOf(did); named = Map.copyOf(named); }
    public static Parts of(List<Integer> did) { return did.isEmpty() ? NONE : new Parts(did, Map.of()); }
    /** These and those. */
    public Parts and(Parts other) { return of(java.util.stream.Stream.concat(did.stream(), other.did.stream()).distinct().toList()); }
    /** The parts that led to {@code thing}. */
    public Parts to(String thing) { return of(named.getOrDefault(thing, List.of())); }
}
