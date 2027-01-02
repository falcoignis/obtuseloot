package obtuseloot;

import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.artifacts.ArtifactItemStorage;
import obtuseloot.awakening.AwakeningEngine;
import obtuseloot.bootstrap.BootstrapContext;
import obtuseloot.bootstrap.CommandBootstrap;
import obtuseloot.bootstrap.DashboardBootstrap;
import obtuseloot.bootstrap.EngineBootstrap;
import obtuseloot.bootstrap.PersistenceBootstrap;
import obtuseloot.bootstrap.PluginPathLayout;
import obtuseloot.bootstrap.TelemetryBootstrap;
import obtuseloot.combat.CombatContextManager;
import obtuseloot.analytics.EnvironmentalPressureReporter;
import obtuseloot.analytics.TriggerSubscriptionIndexReporter;
import obtuseloot.dashboard.DashboardService;
import obtuseloot.config.ConfigReload;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.convergence.ConvergenceEngine;
import obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine;
import obtuseloot.ecosystem.EcosystemMapRenderer;
import obtuseloot.drift.DriftEngine;
import obtuseloot.evolution.ArtifactUsageTracker;
import obtuseloot.evolution.ExperienceEvolutionEngine;
import obtuseloot.evolution.EvolutionEngine;
import obtuseloot.evolution.params.EvolutionParameterRegistry;
import obtuseloot.lineage.LineageInfluenceResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.lore.LoreEngine;
import obtuseloot.memory.ArtifactMemoryEngine;
import obtuseloot.names.NamePoolManager;
import obtuseloot.obtuseengine.EngineScheduler;
import obtuseloot.obtuseengine.ObtuseEngine;
import obtuseloot.persistence.PersistenceManager;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.ReputationManager;
import obtuseloot.telemetry.EcosystemTelemetryEmitter;
import obtuseloot.telemetry.TelemetryAggregationAnalytics;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

public class ObtuseLoot extends JavaPlugin {
    private static ObtuseLoot instance;
    private ObtuseEngine engine;

    private PluginPathLayout paths;

    private PersistenceManager persistenceManager;
    private PlayerStateStore playerStateStore;
    private ArtifactManager artifactManager;
    private ArtifactItemStorage artifactItemStorage;
    private obtuseloot.ecology.LocalEcosystem localEcosystem;
    public obtuseloot.ecology.LocalEcosystem getLocalEcosystem() { return localEcosystem; }
    private obtuseloot.equipment.EquipmentAbilityService equipmentAbilities;
    private obtuseloot.movement.AirJumpService airJumps;
    public obtuseloot.movement.AirJumpService getAirJumps() { return airJumps; }
    /** The guards abilities ask on this server; null while the plugin is off. */
    public obtuseloot.protection.ServerWardens getWardens() { return wardens; }
    /** What takes back an anticheat's complaints about movement of ours; null while the plugin is off. */
    public obtuseloot.integrations.AnticheatBridge getAnticheat() { return anticheat; }
    private Runnable integrationShutdown = () -> { };
    private obtuseloot.protection.ServerWardens wardens;
    private obtuseloot.integrations.AnticheatBridge anticheat;
    public obtuseloot.equipment.EquipmentAbilityService getEquipmentAbilities() { return equipmentAbilities; }
    private ReputationManager reputationManager;
    private CombatContextManager combatContextManager;
    private EvolutionEngine evolutionEngine;
    private DriftEngine driftEngine;
    private AwakeningEngine awakeningEngine;
    private ConvergenceEngine convergenceEngine;
    private LoreEngine loreEngine;
    private EngineScheduler engineScheduler;
    private obtuseloot.abilities.ItemAbilityManager itemAbilityManager;
    private ArtifactMemoryEngine artifactMemoryEngine;
    private ArtifactEcosystemSelfBalancingEngine ecosystemEngine;
    private LineageRegistry lineageRegistry;
    private LineageInfluenceResolver lineageInfluenceResolver;
    private ArtifactUsageTracker artifactUsageTracker;
    private ExperienceEvolutionEngine experienceEvolutionEngine;
    private DashboardService dashboardService;
    private EcosystemMapRenderer ecosystemMapRenderer;
    private BukkitTask environmentalPressureTask;
    private BukkitTask telemetryRollupTask;
    private EcosystemTelemetryEmitter ecosystemTelemetryEmitter;
    private TelemetryAggregationAnalytics telemetryAggregationAnalytics;
    private EvolutionParameterRegistry evolutionParameterRegistry;
    private final EnvironmentalPressureReporter environmentalPressureReporter = new EnvironmentalPressureReporter();
    private final TriggerSubscriptionIndexReporter triggerSubscriptionIndexReporter = new TriggerSubscriptionIndexReporter();

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        try {
            ConfigReload.read(new java.io.File(getDataFolder(), "config.yml"));
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException exception) {
            getLogger().severe("config.yml could not be read, so ObtuseLoot stays off and nothing was changed. "
                    + "Fix the file and restart: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        RuntimeSettings.load(getConfig());
        NamePoolManager.initialize(this);
        paths = PluginPathLayout.from(this);

        evolutionParameterRegistry = new EvolutionParameterRegistry();
        evolutionParameterRegistry.load(getConfig());
        var tuningProfile = evolutionParameterRegistry.profile();

        BootstrapContext context = new BootstrapContext();
        context.register(ObtuseLoot.class, this);
        context.register(org.bukkit.configuration.file.FileConfiguration.class, getConfig());
        context.register(java.util.logging.Logger.class, getLogger());
        context.register(PluginPathLayout.class, paths);
        context.register(obtuseloot.evolution.params.EcosystemTuningProfile.class, tuningProfile);
        context.register(EvolutionParameterRegistry.class, evolutionParameterRegistry);

        TelemetryBootstrap.initialize(context);
        if (!PersistenceBootstrap.initialize(context)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        EngineBootstrap.initialize(context);
        DashboardBootstrap.initialize(context);
        CommandBootstrap.register(context);
        assignBootstrappedComponents(context);
        equipmentAbilities = new obtuseloot.equipment.EquipmentAbilityService(this);
        airJumps = new obtuseloot.movement.AirJumpService(this);
        integrationShutdown = obtuseloot.integrations.IntegrationSupport.enable(this);
        // Before any listener of ours, so that a question an ability asks by an event is taken back before they see it.
        wardens = obtuseloot.protection.ServerWardens.start(this, () -> RuntimeSettings.get().protectionHooks(),
                kind -> RuntimeSettings.get().protectionAskKinds().contains(kind.name().toLowerCase(java.util.Locale.ROOT)));
        obtuseloot.protection.Wardens.set(wardens);
        anticheat = obtuseloot.integrations.AnticheatBridge.start(this, getConfig().getStringList("anticheat.flag-events"),
                () -> RuntimeSettings.get().anticheatExcuseOwnMovement());
        writeInitialReports();

        environmentalPressureTask = EngineBootstrap.scheduleEnvironmentalPressureTask(this, localEcosystem.pool(), experienceEvolutionEngine,
                environmentalPressureReporter, paths.environmentPressureReportPath());
        telemetryRollupTask = TelemetryBootstrap.scheduleFlushTask(this, ecosystemTelemetryEmitter,
                tuningProfile.telemetryFlushIntervalTicks());

        engine = new ObtuseEngine(this);
        engine.initialize();
        engineScheduler.startAll();
        // Startup may wait for storage. From here on, storage access on this thread is time the server does not tick.
        playerStateStore.countStorageOn(Thread.currentThread());
    }

    /** The settings as they were at start, once there has been a reload. */
    private org.bukkit.configuration.file.FileConfiguration startedWith;

    /**
     * Reloads config.yml into the running plugin. The file is parsed and every live setting validated before
     * anything changes, so a broken file leaves the server on its current settings. Settings bound at enable
     * (see {@link ConfigReload#RESTART_ONLY}) are reported back rather than applied. Loaded player state is kept.
     */
    public ConfigReload.Result reloadRuntime() {
        java.io.File file = new java.io.File(getDataFolder(), "config.yml");
        if (!file.isFile()) {
            return ConfigReload.Result.failed("config.yml is missing from " + getDataFolder() + "; nothing was changed.");
        }
        org.bukkit.configuration.file.YamlConfiguration candidate;
        try {
            candidate = ConfigReload.read(file);
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException exception) {
            return ConfigReload.Result.failed("config.yml could not be parsed, so nothing was changed: " + exception.getMessage());
        }
        if (getConfig().getDefaults() != null) {
            candidate.setDefaults(getConfig().getDefaults());
        }

        RuntimeSettings.Snapshot settings;
        obtuseloot.evolution.params.EcosystemTuningProfile profile;
        try {
            settings = RuntimeSettings.parse(candidate);
            profile = EvolutionParameterRegistry.parse(candidate);
        } catch (RuntimeException exception) {
            return ConfigReload.Result.failed("Invalid setting, so nothing was changed: " + exception.getMessage());
        }
        // Against what the server was started with and not against the last reload, which did not apply these either.
        if (startedWith == null) startedWith = getConfig();
        List<String> restartRequired = ConfigReload.changedRestartOnly(startedWith, candidate);

        reloadConfig();
        RuntimeSettings.apply(settings);
        evolutionParameterRegistry.apply(profile);
        NamePoolManager.initialize(this);

        lineageRegistry.setDriftWindowDurationTicks(profile.driftWindowDurationTicks());
        experienceEvolutionEngine.applyParameters();
        if (telemetryRollupTask != null) {
            telemetryRollupTask.cancel();
        }
        telemetryRollupTask = TelemetryBootstrap.scheduleFlushTask(this, ecosystemTelemetryEmitter,
                profile.telemetryFlushIntervalTicks());

        itemAbilityManager.setTriggerSubscriptionIndexingEnabled(settings.triggerSubscriptionIndexing());
        if (!settings.triggerSubscriptionIndexing()) {
            itemAbilityManager.clearAllSubscriptions();
        }
        // Restarts the autosave, decay, cleanup and evolution timers with the new intervals.
        engineScheduler.startAll();
        return ConfigReload.Result.applied(restartRequired);
    }

    /** Saves niches, lineages and species. Each part that fails is logged and kept in memory for the next attempt. */
    public void saveEvolutionState() {
        if (playerStateStore == null || lineageRegistry == null || artifactUsageTracker == null) {
            return;
        }
        var niches = artifactUsageTracker.nichePopulationTracker();
        saveNiches();
        var inPlay = niches.lineagesInPlay();
        lineageRegistry.saveChanged(inPlay);
        saveSpecies(inPlay);
    }

    /**
     * What {@link #saveEvolutionState()} does, in small pieces, for a periodic save that spreads the encoding over
     * ticks: the niches, then one lineage at a time, then the species.
     */
    public java.util.List<Runnable> evolutionSaveSteps() {
        if (playerStateStore == null || lineageRegistry == null || artifactUsageTracker == null) {
            return java.util.List.of();
        }
        var steps = new java.util.ArrayList<Runnable>();
        steps.add(this::saveNiches);
        for (String lineageId : lineageRegistry.loadedLineageIds()) {
            steps.add(() -> lineageRegistry.saveOne(lineageId, lineagesInPlayThisTick()));
        }
        steps.add(() -> saveSpecies(lineagesInPlayThisTick()));
        return steps;
    }

    private java.util.Set<String> lineagesInPlay = java.util.Set.of();
    private int lineagesInPlayTick = -1;

    /** A lineage is dropped from memory on this answer, so it is never older than the tick that uses it. */
    private java.util.Set<String> lineagesInPlayThisTick() {
        int tick = getServer().getCurrentTick();
        if (tick != lineagesInPlayTick) {
            lineagesInPlay = artifactUsageTracker.nichePopulationTracker().lineagesInPlay();
            lineagesInPlayTick = tick;
        }
        return lineagesInPlay;
    }

    private void saveNiches() {
        try {
            playerStateStore.saveNicheState(artifactUsageTracker.nichePopulationTracker().encodeState());
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Failed saving the niche ecology; retaining it for the next save", exception);
        }
    }

    private void saveSpecies(java.util.Set<String> inPlay) {
        lineageRegistry.dropIdleSpecies(inPlay);
        if (!lineageRegistry.speciesRegistry().hasUnsavedChanges()) {
            return;
        }
        try {
            playerStateStore.saveSpeciesSnapshot(lineageRegistry.speciesSnapshot());
            lineageRegistry.speciesRegistry().markSaved();
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Failed saving the species registry; retaining it for the next save", exception);
        }
    }

    private void assignBootstrappedComponents(BootstrapContext context) {
        persistenceManager = context.require(PersistenceManager.class);
        playerStateStore = context.require(PlayerStateStore.class);
        artifactManager = context.require(ArtifactManager.class);
        artifactItemStorage = context.require(ArtifactItemStorage.class);
        reputationManager = context.require(ReputationManager.class);

        combatContextManager = context.require(CombatContextManager.class);
        evolutionEngine = context.require(EvolutionEngine.class);
        artifactUsageTracker = context.require(ArtifactUsageTracker.class);
        ecosystemEngine = context.require(ArtifactEcosystemSelfBalancingEngine.class);
        experienceEvolutionEngine = context.require(ExperienceEvolutionEngine.class);
        driftEngine = context.require(DriftEngine.class);
        awakeningEngine = context.require(AwakeningEngine.class);
        convergenceEngine = context.require(ConvergenceEngine.class);
        artifactMemoryEngine = context.require(ArtifactMemoryEngine.class);
        ecosystemMapRenderer = context.require(EcosystemMapRenderer.class);
        lineageRegistry = context.require(LineageRegistry.class);
        lineageInfluenceResolver = context.require(LineageInfluenceResolver.class);
        itemAbilityManager = context.require(obtuseloot.abilities.ItemAbilityManager.class);
        loreEngine = context.require(LoreEngine.class);
        engineScheduler = context.require(EngineScheduler.class);
        localEcosystem = context.require(obtuseloot.ecology.LocalEcosystem.class);

        dashboardService = context.require(DashboardService.class);
        ecosystemTelemetryEmitter = context.require(EcosystemTelemetryEmitter.class);
        telemetryAggregationAnalytics = context.require(TelemetryAggregationAnalytics.class);
    }

    @Override
    public void onDisable() {
        // Shutdown may wait for storage, and does: everything below is stored before this returns.
        if (playerStateStore != null) playerStateStore.countStorageOn(null);
        if (airJumps != null) shutdownStep("clear the air jumps", airJumps::clear);
        shutdownStep("end the integrations", integrationShutdown);
        if (equipmentAbilities != null) {
            // Whoever looks from elsewhere is back in their body, and whatever hangs or is another size is as it was, before anything is saved.
            shutdownStep("end what abilities had going", () -> { var stage = obtuseloot.abilities.verbs.Stage.live(); if (stage != null) stage.stop(); });
            shutdownStep("put the equipment away", equipmentAbilities::shutdown);
        }
        // Nothing of ours acts any more, so nobody needs to be asked, and no anticheat needs to be told anything.
        obtuseloot.protection.Wardens.set(obtuseloot.protection.Wardens.NONE);
        wardens = null;
        if (anticheat != null) { shutdownStep("leave the anticheat", anticheat::stop); anticheat = null; }
        if (engineScheduler != null) shutdownStep("stop the timers", engineScheduler::stopAll);
        // The ticks are no longer counted, so a mark would never run out.
        obtuseloot.movement.Moved.forget();
        if (environmentalPressureTask != null) {
            environmentalPressureTask.cancel();
            environmentalPressureTask = null;
        }
        if (telemetryRollupTask != null) {
            telemetryRollupTask.cancel();
            telemetryRollupTask = null;
        }
        if (artifactManager != null) shutdownStep("save the artifacts", artifactManager::saveAll);
        if (reputationManager != null) shutdownStep("save the reputations", reputationManager::saveAll);
        if (localEcosystem != null) shutdownStep("save the local ecology", localEcosystem::save);
        shutdownStep("save niches, lineages and species", this::saveEvolutionState);
        // What was handed over but not yet written is written here, so this is reached whatever failed above.
        if (persistenceManager != null) shutdownStep("close the storage", persistenceManager::close);
        if (engine != null) shutdownStep("stop the engine", engine::shutdown);
        if (ecosystemMapRenderer != null) shutdownStep("stop the map", ecosystemMapRenderer::shutdown);
        if (itemAbilityManager != null) {
            try {
                triggerSubscriptionIndexReporter.writeReport(paths.triggerSubscriptionReportPath(), itemAbilityManager);
            } catch (Exception exception) {
                getLogger().warning("[Runtime] Failed to write trigger subscription report on disable: " + exception.getMessage());
            }
        }
        if (ecosystemTelemetryEmitter != null) {
            try { ecosystemTelemetryEmitter.shutdown(); }
            catch (RuntimeException exception) {
                getLogger().log(java.util.logging.Level.WARNING, "[Telemetry] Failed writing final telemetry", exception);
            }
        }
    }

    /** What fails on the way down is logged, and everything after it is still done: what comes last is the saving. */
    private void shutdownStep(String what, Runnable step) {
        try { step.run(); }
        catch (RuntimeException exception) { getLogger().log(java.util.logging.Level.SEVERE, "Could not " + what + " during shutdown; going on", exception); }
    }

    private void writeInitialReports() {
        try {
            environmentalPressureReporter.writeReport(paths.environmentPressureReportPath(),
                    experienceEvolutionEngine.pressureEngine());
        } catch (Exception exception) {
            getLogger().warning("[Ecosystem] Failed to write environment pressure report: " + exception.getMessage());
        }
    }

    public static ObtuseLoot get() { return instance; }
    public obtuseloot.ecosystem.EcosystemHealthMonitor getEcosystemHealthMonitor() { return ecosystemEngine != null ? ecosystemEngine.healthMonitor() : null; }
    public PlayerStateStore getPlayerStateStore() { return playerStateStore; }
    public PersistenceManager getPersistenceManager() { return persistenceManager; }
    public ArtifactManager getArtifactManager() { return artifactManager; }
    public ArtifactItemStorage getArtifactItemStorage() { return artifactItemStorage; }
    public ReputationManager getReputationManager() { return reputationManager; }
    public CombatContextManager getCombatContextManager() { return combatContextManager; }
    public EvolutionEngine getEvolutionEngine() { return evolutionEngine; }
    public DriftEngine getDriftEngine() { return driftEngine; }
    public AwakeningEngine getAwakeningEngine() { return awakeningEngine; }
    public ConvergenceEngine getConvergenceEngine() { return convergenceEngine; }
    public LoreEngine getLoreEngine() { return loreEngine; }
    public EngineScheduler getEngineScheduler() { return engineScheduler; }
    public obtuseloot.abilities.ItemAbilityManager getItemAbilityManager() { return itemAbilityManager; }
    public ArtifactMemoryEngine getArtifactMemoryEngine() { return artifactMemoryEngine; }
    public ArtifactEcosystemSelfBalancingEngine getEcosystemEngine() { return ecosystemEngine; }
    public LineageRegistry getLineageRegistry() { return lineageRegistry; }
    public ArtifactUsageTracker getArtifactUsageTracker() { return artifactUsageTracker; }
    public ExperienceEvolutionEngine getExperienceEvolutionEngine() { return experienceEvolutionEngine; }
    public DashboardService getDashboardService() { return dashboardService; }
    public EcosystemMapRenderer getEcosystemMapRenderer() { return ecosystemMapRenderer; }
    public EcosystemTelemetryEmitter getEcosystemTelemetryEmitter() { return ecosystemTelemetryEmitter; }
    public TelemetryAggregationAnalytics getTelemetryAggregationAnalytics() { return telemetryAggregationAnalytics; }
    public EvolutionParameterRegistry getEvolutionParameterRegistry() { return evolutionParameterRegistry; }
    public PluginPathLayout getPaths() { return paths; }
}
