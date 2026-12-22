package obtuseloot.memory;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

public class ArtifactMemory {
    private final EnumMap<ArtifactMemoryEvent, Integer> events = new EnumMap<>(ArtifactMemoryEvent.class);

    public void record(ArtifactMemoryEvent event) { events.merge(event, 1, Integer::sum); }
    public int count(ArtifactMemoryEvent event) { return events.getOrDefault(event, 0); }
    public Map<ArtifactMemoryEvent, Integer> snapshot() { return Collections.unmodifiableMap(new EnumMap<>(events)); }

    /** The same in every JVM. A map with enum keys is not: their hash codes change each time the server starts. */
    public int stableHash() {
        Map<String, Integer> byName = new TreeMap<>();
        events.forEach((event, count) -> byName.put(event.name(), count));
        return byName.hashCode();
    }


    public void restore(Map<ArtifactMemoryEvent, Integer> snapshot) {
        events.clear();
        if (snapshot != null) {
            events.putAll(snapshot);
        }
    }
    public int pressure() { return events.values().stream().mapToInt(Integer::intValue).sum(); }
}
