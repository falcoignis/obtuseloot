package obtuseloot.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * What {@code /ol reload} can and cannot apply to a running server.
 *
 * <p>Everything outside {@link #RESTART_ONLY} is read live or re-applied by the reload. The listed paths are bound
 * when the plugin enables (storage backend and connections, file locations, the safety guard windows, the artifact
 * cache, the telemetry pipeline, which abilities items can get, and how often one acts unasked), so a change to them is reported instead of
 * silently ignored.
 */
public final class ConfigReload {
    public static final List<String> RESTART_ONLY = List.of(
            "storage",
            "sqlite",
            "mysql",
            "paths",
            "safety",
            "runtime.activeArtifactCache",
            "runtime.activeArtifactCacheMaxEntries",
            "runtime.activeArtifactCacheIdleExpireMs",
            "abilities.double-jump.enabled",
            "anticheat.flag-events",
            "ecology.unasked-pass-one-in",
            "ecosystem.parameters.telemetryArchiveBatchSize",
            "ecosystem.parameters.telemetryRollupIntervalMs",
            "ecosystem.parameters.telemetryRehydrateReplayWindowEvents"
    );

    private ConfigReload() {
    }

    /**
     * Reads config.yml, or fails. Bukkit's own {@code getConfig()} answers a file with a typo in it with an empty
     * config, which would quietly start the plugin on the default storage instead of the server's own.
     */
    public static YamlConfiguration read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.load(file);
        return config;
    }

    /** Restart-only paths whose values differ between the running config and the candidate. */
    public static List<String> changedRestartOnly(ConfigurationSection running, ConfigurationSection candidate) {
        List<String> changed = new ArrayList<>();
        for (String path : RESTART_ONLY) {
            if (!Objects.equals(flatten(running, path), flatten(candidate, path))) {
                changed.add(path);
            }
        }
        return List.copyOf(changed);
    }

    private static Object flatten(ConfigurationSection root, String path) {
        Object value = root.get(path);
        if (!(value instanceof ConfigurationSection section)) {
            return value;
        }
        Map<String, Object> leaves = new TreeMap<>();
        for (Map.Entry<String, Object> entry : section.getValues(true).entrySet()) {
            if (!(entry.getValue() instanceof ConfigurationSection)) {
                leaves.put(entry.getKey(), entry.getValue());
            }
        }
        return leaves;
    }

    public record Result(boolean applied, String error, List<String> restartRequired) {
        public Result {
            restartRequired = List.copyOf(restartRequired);
        }

        public static Result failed(String error) {
            return new Result(false, error, List.of());
        }

        public static Result applied(List<String> restartRequired) {
            return new Result(true, null, restartRequired);
        }
    }
}
