package obtuseloot.evolution.params;

public record EcosystemTuningProfile(
        double nicheSaturationSensitivity,
        double lineageMomentumInfluence,
        double mutationAmplitudeMin,
        double mutationAmplitudeMax,
        int driftWindowDurationTicks,
        double competitionReinforcementCurve,
        int telemetryFlushIntervalTicks,
        int telemetryArchiveBatchSize,
        long telemetryRollupIntervalMs,
        int telemetryRehydrateReplayWindowEvents
) {
    public EcosystemTuningProfile {
        // Scheduler and batch settings; a zero flush period would make Bukkit run the flush every tick.
        if (telemetryFlushIntervalTicks <= 0) throw new IllegalArgumentException("ecosystem.parameters.telemetryFlushIntervalTicks must be positive");
        if (telemetryArchiveBatchSize <= 0) throw new IllegalArgumentException("ecosystem.parameters.telemetryArchiveBatchSize must be positive");
        if (telemetryRollupIntervalMs <= 0) throw new IllegalArgumentException("ecosystem.parameters.telemetryRollupIntervalMs must be positive");
        if (telemetryRehydrateReplayWindowEvents < 0) throw new IllegalArgumentException("ecosystem.parameters.telemetryRehydrateReplayWindowEvents must not be negative");
    }

    public static EcosystemTuningProfile defaults() {
        return new EcosystemTuningProfile(0.92D, 1.00D, 0.68D, 1.50D, 4, 1.05D, 100, 256, 5_000L, 512);
    }
}
