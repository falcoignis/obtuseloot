package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What items leave for other items. A block that a sense remembers bears a mark, and any sense can look for marks the way
 * it looks for blocks. So items give each other something to live on that the world does not contain. A mark says what it
 * is on and where, not in what state that was and never who left it. It fades after the evidence window and when the server stops.
 */
public final class Marks {
    /** A block bears one mark, the latest. {@code definition} and {@code context} are those of the sense that left it. */
    public record Mark(UUID world, Thing thing, AbilityDefinition definition, AbilityEventContext context, long recovery, long tick) {
        Thing seen() { return new Thing(Thing.MARKED + thing.id(), Thing.MARK_OF + thing.kind(), new java.util.TreeMap<>(), thing.x(), thing.y(), thing.z()); }
    }
    /** Only to bound memory; at one mark every few seconds an item leaves a few hundred before the first ones fade. */
    private static final int KEPT_PER_KIND = 1024;
    private final Map<String, LinkedHashMap<String, Mark>> byKind = new HashMap<>();
    private final Map<String, String> kinds = new HashMap<>();

    /** Creatures walk away and air is nothing to find, so only other blocks can bear a mark. */
    public static boolean canBear(Thing thing) { return thing.id().startsWith("block:") && !thing.kind().endsWith("air"); }

    public void leave(UUID world, Thing thing, AbilityDefinition definition, AbilityEventContext context, long recovery, long tick) {
        if (!canBear(thing)) return;
        remove(thing.id());
        var marks = byKind.computeIfAbsent(thing.kind(), ignored -> new LinkedHashMap<>());
        marks.put(thing.id(), new Mark(world, thing, definition, context, recovery, tick));
        kinds.put(thing.id(), thing.kind());
        if (marks.size() > KEPT_PER_KIND) remove(marks.firstEntry().getKey());
    }

    /** The mark on that block, or null. */
    public Mark on(String block) {
        String kind = kinds.get(block);
        return kind == null ? null : byKind.get(kind).get(block);
    }
    public void remove(String block) {
        String kind = kinds.remove(block);
        if (kind == null) return;
        var marks = byKind.get(kind);
        marks.remove(block);
        if (marks.isEmpty()) byKind.remove(kind);
    }

    /** The nearest fitting mark on a block that is still {@code there}; marks on anything else are removed on the way. */
    public Thing nearest(UUID world, Thing from, Sense.Nearest wanted, Predicate<Thing> there) {
        Thing best = null;
        double closest = Double.MAX_VALUE;
        String kind = wanted.kind().name().substring(Thing.MARK_OF.length());
        var gone = new java.util.ArrayList<String>();
        for (var mark : byKind.getOrDefault(kind, new LinkedHashMap<>()).values()) {
            var thing = mark.thing();
            double x = thing.x() - from.x(), y = thing.y() - from.y(), z = thing.z() - from.z(), far = x * x + y * y + z * z;
            if (!mark.world().equals(world) || far >= closest || Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) > wanted.reach()) continue;
            var seen = mark.seen();
            if (seen.id().equals(from.id()) || !wanted.kind().fits(seen)) continue;
            if (!there.test(thing)) { gone.add(thing.id()); continue; }
            best = seen; closest = far;
        }
        gone.forEach(this::remove);
        return best;
    }

    void fade(long before) {
        for (Iterator<LinkedHashMap<String, Mark>> all = byKind.values().iterator(); all.hasNext(); ) {
            var marks = all.next();
            while (!marks.isEmpty() && marks.firstEntry().getValue().tick() <= before) kinds.remove(marks.pollFirstEntry().getKey());
            if (marks.isEmpty()) all.remove();
        }
    }
}
