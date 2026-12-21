package obtuseloot.telemetry;

import java.util.Map;

/**
 * A rollup plus the per-artifact placement it was counted from.
 *
 * <p>{@code placements} is what a restart restores the niche and lineage populations from. Restoring only the totals
 * would count an artifact twice as soon as it reported again.
 */
public record TelemetryRollupSnapshot(
        int version,
        long createdAtMs,
        String initializationMode,
        EcosystemSnapshot ecosystemSnapshot,
        Map<Long, ArtifactPlacement> placements
) {
    public static final int CURRENT_VERSION = 2;

    /** Where an artifact was last seen; either part is null when no event has named it. */
    public record ArtifactPlacement(String niche, String lineage) { }

    public TelemetryRollupSnapshot {
        placements = Map.copyOf(placements);
    }

    /** For rollup files that are analysed offline and never restored into a running buffer. */
    public TelemetryRollupSnapshot(int version, long createdAtMs, String initializationMode, EcosystemSnapshot ecosystemSnapshot) {
        this(version, createdAtMs, initializationMode, ecosystemSnapshot, Map.of());
    }

    public static TelemetryRollupSnapshot coldStart(long nowMs) {
        EcosystemSnapshot empty = new EcosystemSnapshot(0L, Map.of(),
                new NichePopulationRollup(0L, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of()),
                new LineagePopulationRollup(0L, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of()),
                0L, 0.0D, 0.0D, 0.0D, 0L, 0L, Map.of(), java.util.List.of(), 0L, Map.of());
        return new TelemetryRollupSnapshot(CURRENT_VERSION, nowMs, "cold_start", empty);
    }
}
