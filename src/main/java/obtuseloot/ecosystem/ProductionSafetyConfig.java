package obtuseloot.ecosystem;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * Parameters of the ecosystem safety guards.
 * A server loads them from config.yml under {@code safety.*}, but live play never feeds its guards, so only
 * {@code safety.dump.cooldownMs} has an effect there. The offline simulator does feed its guards and always runs
 * them with {@link #defaults()}; it does not read config.yml.
 */
public record ProductionSafetyConfig(
        /** Category share above which the category weight is suppressed (0.65 = 65%). */
        double categoryDominanceThreshold,
        /** Multiplicative suppression applied to a dominant category's final weight (0.85 = 15% reduction). */
        double categorySuppressionFactor,
        /** Template share above which the template weight is suppressed (0.55 = 55%). */
        double templateDominanceThreshold,
        /** Multiplicative suppression applied to a dominant template's final weight (0.90 = 10% reduction). */
        double templateSuppressionFactor,
        /** Candidate pool size below which pool collapse is declared and eligibility relaxation triggers. */
        int candidatePoolCollapseThreshold,
        /** Number of distribution snapshots in the rolling evaluation window; at least 1. */
        int rollingWindowSize,
        /** When true, emits a logger warning each time a guard threshold is crossed. */
        boolean telemetryVerbose,
        /** How many evaluation events between automatic snapshot captures (0 = disabled). */
        int snapshotIntervalEvents,
        /** When true, logs a safety summary to console at each automatic snapshot. */
        boolean periodicConsoleLog,
        /** Read from config.yml but not used. */
        int periodicConsoleLogIntervalTicks,
        /**
         * Floor applied to the combined category × template suppression multiplier.
         * Prevents guard stacking from reducing scores below this bound (0.75 = 25% max combined reduction).
         */
        double minCombinedSuppression,
        /** Minimum milliseconds between successive {@code /ol ecosystem dump} executions. */
        long dumpCooldownMs
) {

    public static ProductionSafetyConfig defaults() {
        return new ProductionSafetyConfig(
                0.65, 0.85,
                0.55, 0.90,
                2,
                100,
                false,
                500,
                false,
                1200,
                0.75,
                3000L
        );
    }

    public static ProductionSafetyConfig from(FileConfiguration config) {
        ProductionSafetyConfig d = defaults();
        return new ProductionSafetyConfig(
                config.getDouble("safety.guards.categoryDominanceThreshold", d.categoryDominanceThreshold()),
                config.getDouble("safety.guards.categorySuppressionFactor", d.categorySuppressionFactor()),
                config.getDouble("safety.guards.templateDominanceThreshold", d.templateDominanceThreshold()),
                config.getDouble("safety.guards.templateSuppressionFactor", d.templateSuppressionFactor()),
                config.getInt("safety.guards.candidatePoolCollapseThreshold", d.candidatePoolCollapseThreshold()),
                // A window needs one slot; a smaller value must not stop the plugin over a setting without effect.
                Math.max(1, config.getInt("safety.guards.rollingWindowSize", d.rollingWindowSize())),
                config.getBoolean("safety.telemetryVerbose", d.telemetryVerbose()),
                config.getInt("safety.snapshotIntervalEvents", d.snapshotIntervalEvents()),
                config.getBoolean("safety.periodicConsoleLog", d.periodicConsoleLog()),
                config.getInt("safety.periodicConsoleLogIntervalTicks", d.periodicConsoleLogIntervalTicks()),
                config.getDouble("safety.guard.minCombinedSuppression", d.minCombinedSuppression()),
                config.getLong("safety.dump.cooldownMs", d.dumpCooldownMs())
        );
    }
}
