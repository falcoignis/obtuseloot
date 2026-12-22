package obtuseloot.telemetry;

import java.util.Map;

public record TelemetryRollupSnapshot(
        int version,
        long createdAtMs,
        String initializationMode,
        EcosystemSnapshot ecosystemSnapshot
) {
    public static final int CURRENT_VERSION = 2;

    public static TelemetryRollupSnapshot coldStart(long nowMs) {
        EcosystemSnapshot empty = new EcosystemSnapshot(0L, Map.of(),
                new NichePopulationRollup(0L, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of()),
                new LineagePopulationRollup(0L, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of()),
                0L, 0.0D, 0.0D, 0.0D, 0L, 0L, Map.of(), java.util.List.of(), 0L, Map.of());
        return new TelemetryRollupSnapshot(CURRENT_VERSION, nowMs, "cold_start", empty);
    }
}
