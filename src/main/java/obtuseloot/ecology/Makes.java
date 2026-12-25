package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.artifacts.Rarity;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

/**
 * How much the items made lately tell or do: the last {@link #KEPT} of them. A new item, or one whose abilities
 * changed, is ranked against them. Nothing here is read by anything that breeds or acts.
 */
public final class Makes {
    static final int KEPT = 256;
    /** Fewer than this are nothing to call an item rare by, and one in thirty-two cannot be told among fewer. */
    static final int ENOUGH = 32;
    private final ArrayDeque<Integer> made = new ArrayDeque<>();

    /** How much an item with these abilities tells or does: one for each base ability, one for each line of an evolved one. */
    public static int much(List<AbilityDefinition> abilities) {
        var seen = new HashSet<String>();
        int much = 0;
        for (var ability : abilities) if (seen.add(ability.id())) much += ability.sense() == null ? 1 : ability.sense().tell().size();
        return much;
    }

    /** Ranks an item that tells or does this much, and counts it among those made. */
    public synchronized Rarity rank(int much) {
        Rarity rarity = Rarity.COMMON;
        if (made.size() >= ENOUGH) rarity = Rarity.of((made.stream().filter(other -> other >= much).count() + 1.0) / (made.size() + 1));
        made.addLast(much);
        if (made.size() > KEPT) made.removeFirst();
        return rarity;
    }
    public synchronized List<Integer> snapshot() { return List.copyOf(made); }
    public static Makes of(List<Integer> kept) {
        var makes = new Makes();
        for (Integer much : kept.subList(Math.max(0, kept.size() - KEPT), kept.size())) {
            if (much == null || much < 0) throw new IllegalArgumentException("Invalid record of what was made");
            makes.made.addLast(much);
        }
        return makes;
    }
}
