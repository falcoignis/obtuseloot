package obtuseloot.config;

import obtuseloot.names.ArtifactLexemeRegistry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RuntimeSettings {
    private static volatile Snapshot current = Snapshot.defaults();

    private RuntimeSettings() {
    }

    public static void load(FileConfiguration config) {
        apply(parse(config));
    }

    /** Reads and validates settings without installing them; throws {@link IllegalArgumentException} on invalid values. */
    public static Snapshot parse(FileConfiguration config) {
        return new Snapshot(
                config.getLong("reputation.combat-window-ms", 10000L),
                config.getDouble("reputation.low-health-threshold", 6.0D),
                config.getDouble("reputation.mobility-distance-threshold", 12.0D),
                config.getLong("reputation.kill-chain-window-ms", 8000L),
                config.getInt("reputation.multi-target-chaos-threshold", 3),
                config.getStringList("reputation.boss-types"),
                config.getInt("reputation.volatile-decay-interval-seconds", 300),
                config.getDouble("reputation.volatile-decay-factor", 0.96D),
                config.getInt("reputation.context-cleanup-seconds", 120),
                config.getDouble("combat.precision-threshold-damage", 10.0D),
                config.getInt("evolution.archetype-threshold", 10),
                config.getInt("evolution.tempered-threshold", 25),
                config.getInt("evolution.advanced-threshold", 45),
                config.getInt("evolution.hybrid-threshold", 70),
                config.getDouble("evolution.archetype-switch-margin", 4.0D),
                config.getDouble("evolution.current-archetype-inertia", 2.0D),
                config.getDouble("drift.base-chance", 0.05D),
                config.getDouble("drift.max-chance", 0.40D),
                config.getDouble("drift.chaos-multiplier", 0.01D),
                config.getDouble("drift.consistency-reduction", 0.005D),
                config.getInt("drift.instability-duration-seconds", 600),
                config.getInt("persistence.autosave-interval-seconds", 300),
                readLexemePools(config),
                config.getInt("text.channels.name.max-words", 4),
                config.getInt("text.channels.lore.max-words", 18),
                config.getInt("text.channels.identify.max-words", 16),
                config.getInt("text.channels.awakening.max-words", 18),
                config.getInt("text.channels.lineage.max-words", 16),
                config.getInt("text.channels.memory.max-words", 16),
                config.getInt("text.channels.drift.max-words", 16),
                config.getInt("text.channels.convergence.max-words", 16),
                config.getBoolean("runtime.triggerSubscriptionIndexing", true),
                config.getBoolean("runtime.activeArtifactCache", true),
                config.getInt("runtime.activeArtifactCacheMaxEntries", 2048),
                config.getLong("runtime.activeArtifactCacheIdleExpireMs", 300000L),
                config.getLong("evolution.noncombat-update-interval-ticks", 100L),
                config.getInt("ecology.inheritance-radius-chunks", 20),
                config.getLong("ecology.inheritance-outcome-window-ticks", 24000L),
                config.getDouble("abilities.passive-speed.bonus", 0.05D),
                obtuseloot.abilities.PassiveAbilityEffect.Stacking.valueOf(config.getString("abilities.passive-speed.stacking", "strongest").toUpperCase(java.util.Locale.ROOT)),
                config.getBoolean("abilities.double-jump.enabled", false),
                config.getDouble("abilities.double-jump.upward-velocity", 0.42D),
                config.getLong("abilities.double-jump.cooldown-ticks", 60L),
                config.getInt("abilities.material-insight.base-facts", 4),
                config.getLong("abilities.material-insight.recovery-ticks", 60L),
                readUtilityTuning(config),
                !askByEvents(config).isEmpty(), askByEvents(config),
                config.getBoolean("protection.hooks", true),
                config.getDouble("motion.max-speed", 3.0D),
                config.getBoolean("anticheat.excuse-own-movement", true)
        );
    }

    public static void apply(Snapshot snapshot) {
        current = java.util.Objects.requireNonNull(snapshot, "snapshot");
    }

    private static Map<String, List<String>> readLexemePools(FileConfiguration config) {
        Map<String, List<String>> defaults = ArtifactLexemeRegistry.defaultPools();
        ConfigurationSection section = config.getConfigurationSection("naming.lexeme-pools");
        if (section == null) {
            return defaults;
        }
        Map<String, List<String>> pools = new LinkedHashMap<>(defaults);
        for (String key : section.getKeys(false)) {
            pools.put(key, section.getStringList(key));
        }
        return pools;
    }


    public static Snapshot get() { return current; }

    /** Effect classes own their defaults; configuration does not enumerate catalog IDs. */
    /** The kinds of act that are asked about by event: all four for true, none for false, or the ones listed. */
    static java.util.Set<String> askByEvents(org.bukkit.configuration.ConfigurationSection config) {
        var all = java.util.List.of("build", "use", "tend", "harm");
        if (!config.isList("protection.ask-by-events")) return config.getBoolean("protection.ask-by-events", true) ? java.util.Set.copyOf(all) : java.util.Set.of();
        var listed = new java.util.TreeSet<String>();
        for (String kind : config.getStringList("protection.ask-by-events")) {
            String name = kind == null ? "" : kind.trim().toLowerCase(java.util.Locale.ROOT);
            if (all.contains(name)) listed.add(name);
        }
        return java.util.Collections.unmodifiableSet(listed);
    }

    private static Map<String, UtilityTuning> readUtilityTuning(FileConfiguration config) {
        var section = config.getConfigurationSection("abilities.utility");
        if (section == null) return Map.of();
        var result = new LinkedHashMap<String, UtilityTuning>();
        for (String key : section.getKeys(false)) {
            var entry = section.getConfigurationSection(key);
            if (entry == null) throw new IllegalArgumentException("Invalid utility ability settings: " + key);
            if (entry.contains("base-output") && !entry.isDouble("base-output") && !entry.isInt("base-output")
                    && !entry.isLong("base-output")) throw new IllegalArgumentException("Invalid utility output: " + key);
            if (entry.contains("recovery-ticks") && !entry.isInt("recovery-ticks") && !entry.isLong("recovery-ticks"))
                throw new IllegalArgumentException("Invalid utility recovery: " + key);
            result.put(key, new UtilityTuning(entry.contains("base-output") ? entry.getDouble("base-output") : null,
                    entry.contains("recovery-ticks") ? entry.getLong("recovery-ticks") : null));
        }
        return Map.copyOf(result);
    }

    public record UtilityTuning(Double output, Long recoveryTicks) {
        public UtilityTuning {
            if (output != null && (!Double.isFinite(output) || output <= 0)
                    || recoveryTicks != null && recoveryTicks < 0) throw new IllegalArgumentException("Invalid utility tuning");
        }
    }

    public record Snapshot(
            long combatWindowMs,
            double lowHealthThreshold,
            double mobilityDistanceThreshold,
            long killChainWindowMs,
            int multiTargetChaosThreshold,
            List<String> bossTypes,
            int volatileDecayIntervalSeconds,
            double volatileDecayFactor,
            int contextCleanupSeconds,
            double precisionThresholdDamage,
            int archetypeThreshold,
            int temperedThreshold,
            int advancedThreshold,
            int hybridThreshold,
            double archetypeSwitchMargin,
            double currentArchetypeInertia,
            double driftBaseChance,
            double driftMaxChance,
            double driftChaosMultiplier,
            double driftConsistencyReduction,
            int driftInstabilityDurationSeconds,
            int autosaveIntervalSeconds,
            Map<String, List<String>> namingLexemePools,
            int textNameMaxWords,
            int textLoreMaxWords,
            int textIdentifyMaxWords,
            int textAwakeningMaxWords,
            int textLineageMaxWords,
            int textMemoryMaxWords,
            int textDriftMaxWords,
            int textConvergenceMaxWords,
            boolean triggerSubscriptionIndexing,
            boolean activeArtifactCache,
            int activeArtifactCacheMaxEntries,
            long activeArtifactCacheIdleExpireMs,
            long noncombatUpdateIntervalTicks,
            int inheritanceRadiusChunks,
            long inheritanceOutcomeWindowTicks,
            double passiveSpeedBonus,
            obtuseloot.abilities.PassiveAbilityEffect.Stacking passiveSpeedStacking,
            boolean doubleJumpEnabled, double doubleJumpVelocity, long doubleJumpCooldownTicks,
            int materialInsightBaseFacts, long materialInsightRecoveryTicks,
            Map<String, UtilityTuning> utilityTuning,
            boolean protectionAskByEvents, java.util.Set<String> protectionAskKinds, boolean protectionHooks,
            double motionMaxSpeed,
            boolean anticheatExcuseOwnMovement
    ) {
        public Snapshot {
            utilityTuning = Map.copyOf(utilityTuning);
            if (!Double.isFinite(motionMaxSpeed) || motionMaxSpeed <= 0) throw new IllegalArgumentException("motion.max-speed must be a positive number of blocks a tick");
            if (materialInsightBaseFacts <= 0 || materialInsightRecoveryTicks < 0) throw new IllegalArgumentException("Invalid material insight settings");
            if (!Double.isFinite(doubleJumpVelocity) || doubleJumpVelocity <= 0 || doubleJumpCooldownTicks < 0) throw new IllegalArgumentException("Invalid double jump settings");
            if (!Double.isFinite(passiveSpeedBonus) || passiveSpeedBonus < 0 || passiveSpeedStacking == null) throw new IllegalArgumentException("Invalid passive speed settings");
            if (inheritanceRadiusChunks <= 0 || inheritanceOutcomeWindowTicks <= 0) throw new IllegalArgumentException("Inheritance radius/window must be positive");
            if (noncombatUpdateIntervalTicks <= 0) throw new IllegalArgumentException("Noncombat evolution interval must be positive");
            // A zero period makes the Bukkit scheduler run the task every tick; a negative one runs it once.
            if (autosaveIntervalSeconds <= 0) throw new IllegalArgumentException("persistence.autosave-interval-seconds must be positive");
            if (volatileDecayIntervalSeconds <= 0) throw new IllegalArgumentException("reputation.volatile-decay-interval-seconds must be positive");
            if (contextCleanupSeconds <= 0) throw new IllegalArgumentException("reputation.context-cleanup-seconds must be positive");
        }
        public double utilityOutput(String key, double fallback) {
            var tuning = utilityTuning.get(key);
            return tuning == null || tuning.output() == null ? fallback : tuning.output();
        }
        public long utilityRecovery(String key, long fallback) {
            var tuning = utilityTuning.get(key);
            return tuning == null || tuning.recoveryTicks() == null ? fallback : tuning.recoveryTicks();
        }
        private static Snapshot defaults() {
            return new Snapshot(10000L, 6.0D, 12.0D, 8000L, 3, List.of("ENDER_DRAGON", "WITHER", "WARDEN"),
                    300, 0.96D, 120, 10.0D, 10, 25, 45, 70, 4.0D, 2.0D, 0.05D, 0.40D, 0.01D, 0.005D, 600, 300,
                    ArtifactLexemeRegistry.defaultPools(),
                    4, 18, 16, 18, 16, 16, 16, 16, true, true, 2048, 300000L, 100L, 20, 24000L, 0.05D, obtuseloot.abilities.PassiveAbilityEffect.Stacking.STRONGEST, false, 0.42D, 60L, 4, 60L, Map.of(),
                    true, java.util.Set.of("build", "use", "tend", "harm"), true, 3.0D, true);
        }
    }
}
