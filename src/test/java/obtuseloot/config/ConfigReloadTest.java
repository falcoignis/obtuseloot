package obtuseloot.config;

import obtuseloot.evolution.params.EvolutionParameterRegistry;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigReloadTest {
    private static YamlConfiguration base() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("storage.backend", "yaml");
        config.set("sqlite.file", "data/obtuseloot.db");
        config.set("mysql.host", "localhost");
        config.set("mysql.port", 3306);
        config.set("runtime.triggerSubscriptionIndexing", true);
        config.set("runtime.activeArtifactCacheMaxEntries", 2048);
        config.set("reputation.combat-window-ms", 10000);
        config.set("ecosystem.parameters.telemetryFlushIntervalTicks", 100);
        config.set("ecosystem.parameters.telemetryArchiveBatchSize", 256);
        return config;
    }

    /** Bukkit's own loader turns this file into an empty config, and the plugin would start on the default storage. */
    @Test
    void aConfigWithATypoIsAnErrorAndNotAnEmptyConfig(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) throws Exception {
        java.nio.file.Path file = folder.resolve("config.yml");
        java.nio.file.Files.writeString(file, "storage:\n\tbackend: mysql\n");
        assertThrows(org.bukkit.configuration.InvalidConfigurationException.class, () -> ConfigReload.read(file.toFile()));
        java.nio.file.Files.writeString(file, "storage:\n  backend: mysql\n");
        assertEquals("mysql", ConfigReload.read(file.toFile()).getString("storage.backend"));
        assertThrows(java.io.IOException.class, () -> ConfigReload.read(folder.resolve("missing.yml").toFile()));
    }

    @Test
    void identicalConfigsNeedNoRestart() {
        assertEquals(List.of(), ConfigReload.changedRestartOnly(base(), base()));
    }

    @Test
    void liveSettingChangesNeedNoRestart() {
        YamlConfiguration candidate = base();
        candidate.set("reputation.combat-window-ms", 5000);
        candidate.set("runtime.triggerSubscriptionIndexing", false);
        candidate.set("ecosystem.parameters.telemetryFlushIntervalTicks", 40);
        assertEquals(List.of(), ConfigReload.changedRestartOnly(base(), candidate));
    }

    @Test
    void bootBoundSettingChangesAreReported() {
        YamlConfiguration candidate = base();
        candidate.set("storage.backend", "sqlite");
        candidate.set("mysql.port", 3307); // nested leaf inside a restart-only section
        candidate.set("runtime.activeArtifactCacheMaxEntries", 64);
        candidate.set("ecosystem.parameters.telemetryArchiveBatchSize", 32);
        assertEquals(List.of("storage", "mysql", "runtime.activeArtifactCacheMaxEntries",
                "ecosystem.parameters.telemetryArchiveBatchSize"), ConfigReload.changedRestartOnly(base(), candidate));
    }

    /** Which abilities items can get is fixed at start-up; how strong they are is not. */
    @Test
    void turningDoubleJumpOnOrOffIsReported() {
        YamlConfiguration candidate = base();
        candidate.set("abilities.double-jump.enabled", true);
        candidate.set("abilities.double-jump.cooldown-ticks", 40);
        assertEquals(List.of("abilities.double-jump.enabled"), ConfigReload.changedRestartOnly(base(), candidate));
        assertEquals(List.of("abilities.double-jump.enabled"), ConfigReload.changedRestartOnly(candidate, base()));
    }

    /** An owner who stops the trials and reloads has to hear that they go on until the restart. */
    @Test
    void howOftenAnUnaskedOccasionPassesIsReported() {
        YamlConfiguration candidate = base();
        candidate.set("ecology.unasked-pass-one-in", 0);
        candidate.set("ecology.inheritance-radius-chunks", 7);
        assertEquals(List.of("ecology.unasked-pass-one-in"), ConfigReload.changedRestartOnly(base(), candidate));
    }

    @Test
    void addedOrRemovedRestartOnlyKeysAreReported() {
        YamlConfiguration candidate = base();
        candidate.set("sqlite", null);
        candidate.set("paths.analyticsRoot", "elsewhere");
        assertEquals(List.of("sqlite", "paths"), ConfigReload.changedRestartOnly(base(), candidate));
    }

    @Test
    void zeroSchedulerIntervalsAreRejectedAndKeepTheRunningSettings() {
        RuntimeSettings.Snapshot running = RuntimeSettings.get();
        for (String path : List.of("persistence.autosave-interval-seconds",
                "reputation.volatile-decay-interval-seconds", "reputation.context-cleanup-seconds")) {
            YamlConfiguration config = new YamlConfiguration();
            config.set(path, 0);
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> RuntimeSettings.load(config));
            assertTrue(error.getMessage().contains(path), error.getMessage());
            assertEquals(running, RuntimeSettings.get());
        }
    }

    @Test
    void parsingSettingsDoesNotInstallThem() {
        RuntimeSettings.Snapshot running = RuntimeSettings.get();
        YamlConfiguration config = new YamlConfiguration();
        config.set("reputation.combat-window-ms", running.combatWindowMs() + 1);
        RuntimeSettings.Snapshot parsed = RuntimeSettings.parse(config);
        assertEquals(running.combatWindowMs() + 1, parsed.combatWindowMs());
        assertEquals(running, RuntimeSettings.get());
    }

    @Test
    void zeroTelemetryFlushIntervalIsRejectedAndKeepsTheRunningProfile() {
        EvolutionParameterRegistry registry = new EvolutionParameterRegistry();
        var running = registry.profile();
        YamlConfiguration config = new YamlConfiguration();
        config.set("ecosystem.parameters.telemetryFlushIntervalTicks", 0);
        assertThrows(IllegalArgumentException.class, () -> registry.reload(config));
        assertEquals(running, registry.profile());
    }
}
