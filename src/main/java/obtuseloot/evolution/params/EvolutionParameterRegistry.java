package obtuseloot.evolution.params;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.concurrent.atomic.AtomicReference;

public class EvolutionParameterRegistry {
    private final AtomicReference<EcosystemTuningProfile> activeProfile = new AtomicReference<>(EcosystemTuningProfile.defaults());

    public void load(FileConfiguration config) {
        reload(config);
    }

    public void reload(FileConfiguration config) {
        activeProfile.set(parse(config));
    }

    /** Reads and validates the profile without installing it; throws {@link IllegalArgumentException} on invalid values. */
    public static EcosystemTuningProfile parse(FileConfiguration config) {
        EcosystemTuningProfile defaults = EcosystemTuningProfile.defaults();
        return new EcosystemTuningProfile(
                config.getDouble("ecosystem.parameters.nicheSaturationSensitivity", defaults.nicheSaturationSensitivity()),
                config.getDouble("ecosystem.parameters.lineageMomentumInfluence", defaults.lineageMomentumInfluence()),
                config.getDouble("ecosystem.parameters.mutationAmplitudeMin", defaults.mutationAmplitudeMin()),
                config.getDouble("ecosystem.parameters.mutationAmplitudeMax", defaults.mutationAmplitudeMax()),
                config.getInt("ecosystem.parameters.driftWindowDurationTicks", defaults.driftWindowDurationTicks()),
                config.getDouble("ecosystem.parameters.competitionReinforcementCurve", defaults.competitionReinforcementCurve()),
                config.getInt("ecosystem.parameters.telemetryFlushIntervalTicks", defaults.telemetryFlushIntervalTicks()),
                config.getInt("ecosystem.parameters.telemetryArchiveBatchSize", defaults.telemetryArchiveBatchSize()),
                config.getLong("ecosystem.parameters.telemetryRollupIntervalMs", defaults.telemetryRollupIntervalMs()),
                config.getInt("ecosystem.parameters.telemetryRehydrateReplayWindowEvents", defaults.telemetryRehydrateReplayWindowEvents())
        );
    }

    public void apply(EcosystemTuningProfile profile) {
        activeProfile.set(java.util.Objects.requireNonNull(profile, "profile"));
    }

    public EcosystemTuningProfile profile() {
        return activeProfile.get();
    }
}
