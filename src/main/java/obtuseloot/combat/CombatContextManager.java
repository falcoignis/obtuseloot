package obtuseloot.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public class CombatContextManager {
    private final Map<UUID, CombatContext> contexts = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public CombatContextManager() { this(System::currentTimeMillis); }
    public CombatContextManager(LongSupplier clock) { this.clock = clock; }

    public long now() { return clock.getAsLong(); }

    public CombatContext get(UUID playerId) { return contexts.computeIfAbsent(playerId, id -> new CombatContext()); }
    public void remove(UUID playerId) { contexts.remove(playerId); }
    public Map<UUID, CombatContext> getLoadedContexts() { return contexts; }

    public void resetTransient(UUID playerId) {
        CombatContext context = contexts.get(playerId);
        if (context != null) {
            context.resetTransient();
        }
    }

    public void clearContext(UUID playerId) {
        contexts.remove(playerId);
    }

    public void cleanupStaleContexts(long maxAgeMs) {
        long now = now();
        contexts.entrySet().removeIf(e -> now - e.getValue().getLastCombatTimestamp() > maxAgeMs);
    }
}
