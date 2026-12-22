package obtuseloot.equipment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Decides when an equipped but dormant copy of an artifact is worth reporting (owner, 2026-12-21). A copy must stay
 * dormant for a second, so an item caught mid-move is never called a duplicate, and an unchanged situation is
 * repeated at most every five minutes. Both intervals are implementation choices.
 */
final class DormantCopyReports {
    static final long CONFIRM_TICKS = 20L, REPEAT_TICKS = 6_000L;
    // Reconciliation runs at least every five ticks; a longer silence means the copy was put away in between.
    private static final long GAP_TICKS = 10L;
    private static final int MAX_TRACKED = 1_024;
    private record Copy(UUID holder, String storageKey) { }
    private record Sighting(long first, long last, Long reported) { }
    private final Map<Copy, Sighting> sightings = new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Copy, Sighting> eldest) { return size() > MAX_TRACKED; }
    };

    /** Records that {@code holder} has a dormant copy equipped at {@code tick}; true when it should be reported now. */
    boolean observe(UUID holder, String storageKey, long tick) {
        var copy = new Copy(holder, storageKey);
        var previous = sightings.get(copy);
        boolean continued = previous != null && tick - previous.last() <= GAP_TICKS;
        long first = continued ? previous.first() : tick;
        Long reported = previous == null ? null : previous.reported();
        boolean due = tick - first >= CONFIRM_TICKS && (reported == null || tick - reported >= REPEAT_TICKS);
        sightings.put(copy, new Sighting(first, tick, due ? Long.valueOf(tick) : reported));
        return due;
    }
}
