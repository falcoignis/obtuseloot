package obtuseloot.obtuseengine;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.combat.CombatContextManager;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.reputation.ReputationManager;
import obtuseloot.abilities.ItemAbilityManager;
import obtuseloot.evolution.EvolutionEngine;
import obtuseloot.evolution.NonCombatEvolutionQueue;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public class EngineScheduler {
    private final Plugin plugin;
    private final ArtifactManager artifactManager;
    private final ReputationManager reputationManager;
    private final CombatContextManager combatContextManager;
    private final obtuseloot.ecology.LocalEcosystem localEcosystem;
    private final EvolutionEngine evolutionEngine;
    private final ItemAbilityManager itemAbilityManager;
    private final NonCombatEvolutionQueue evolutionQueue = new NonCombatEvolutionQueue();

    private BukkitTask autosaveTask;
    private PeriodicSave periodicSave;
    private BukkitTask decayTask;
    private BukkitTask combatCleanupTask;
    private BukkitTask instabilityCleanupTask;
    private BukkitTask evolutionTask;

    public EngineScheduler(Plugin plugin, ArtifactManager artifactManager, ReputationManager reputationManager,
                           CombatContextManager combatContextManager, EvolutionEngine evolutionEngine,
                           ItemAbilityManager itemAbilityManager) {
        this(plugin, artifactManager, reputationManager, combatContextManager, evolutionEngine, itemAbilityManager, null);
    }

    public EngineScheduler(Plugin plugin, ArtifactManager artifactManager, ReputationManager reputationManager,
                           CombatContextManager combatContextManager, EvolutionEngine evolutionEngine,
                           ItemAbilityManager itemAbilityManager, obtuseloot.ecology.LocalEcosystem localEcosystem) {
        this.localEcosystem = localEcosystem;
        this.plugin = plugin;
        this.artifactManager = artifactManager;
        this.reputationManager = reputationManager;
        this.combatContextManager = combatContextManager;
        this.evolutionEngine = evolutionEngine;
        this.itemAbilityManager = itemAbilityManager;
        itemAbilityManager.setOutcomeObserver(observation -> {
            evolutionQueue.observe(observation);
            if (localEcosystem != null) localEcosystem.observe(observation);
        });
    }

    public void startAll() {
        stopAll();
        startAutosaveTask();
        startDecayTask();
        startCombatCleanupTask();
        startInstabilityCleanupTask();
        startEvolutionTask();
    }

    public void stopAll() {
        // A periodic save that is under way is finished here and now, so that nothing it started is left out.
        if (periodicSave != null) periodicSave.finish();
        periodicSave = null;
        cancelTask(autosaveTask);
        cancelTask(decayTask);
        cancelTask(combatCleanupTask);
        cancelTask(instabilityCleanupTask);
        cancelTask(evolutionTask);
        evolutionQueue.flushAll(update -> applyEvolution(update, false), this::logEvolutionFailure);
        autosaveTask = null;
        decayTask = null;
        combatCleanupTask = null;
        instabilityCleanupTask = null;
        evolutionTask = null;
    }

    public void startAutosaveTask() {
        if (autosaveTask != null && !autosaveTask.isCancelled()) return;
        long ticks = RuntimeSettings.get().autosaveIntervalSeconds() * 20L;
        // Runs every tick: it starts a round every {@code ticks} ticks and gives each tick a small share of it.
        periodicSave = new PeriodicSave(ticks, this::autosaveSteps, this::handOverTogether, System::nanoTime, plugin.getLogger());
        autosaveTask = Bukkit.getScheduler().runTaskTimer(plugin, periodicSave::tick, 1L, 1L);
    }

    /** Everything the periodic save covers, as small steps: what saveAll(), save() and saveEvolutionState() do at once. */
    private java.util.List<Runnable> autosaveSteps() {
        java.util.Set<Artifact> saved = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        var steps = new java.util.ArrayList<Runnable>(artifactManager.saveSteps(saved));
        steps.addAll(reputationManager.saveSteps(saved));
        if (localEcosystem != null) steps.addAll(localEcosystem.saveSteps());
        if (plugin instanceof obtuseloot.ObtuseLoot main) steps.addAll(main.evolutionSaveSteps());
        return steps;
    }

    /** What one tick's steps save goes to the store as one batch, which a database stores as one transaction. */
    private void handOverTogether(Runnable saves) {
        var store = plugin instanceof obtuseloot.ObtuseLoot main ? main.getPlayerStateStore() : null;
        if (store == null) saves.run(); else store.handOverTogether(saves);
    }

    public void startDecayTask() {
        if (decayTask != null && !decayTask.isCancelled()) return;
        long ticks = RuntimeSettings.get().volatileDecayIntervalSeconds() * 20L;
        decayTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            var active = new java.util.HashSet<>(reputationManager.getLoadedReputations().values());
            artifactManager.equippedProfiles().forEach(a -> active.add(a.getItemReputation()));
            active.forEach(rep -> { rep.decayVolatileStats(RuntimeSettings.get().volatileDecayFactor()); rep.applySoftFloor(); });
        }, ticks, ticks);
    }

    public void startCombatCleanupTask() {
        if (combatCleanupTask != null && !combatCleanupTask.isCancelled()) return;
        long ticks = RuntimeSettings.get().contextCleanupSeconds() * 20L;
        combatCleanupTask = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> combatContextManager.cleanupStaleContexts(RuntimeSettings.get().combatWindowMs() * 2), ticks, ticks);
    }

    public void startInstabilityCleanupTask() {
        if (instabilityCleanupTask != null && !instabilityCleanupTask.isCancelled()) return;
        instabilityCleanupTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            var active = new java.util.HashSet<>(artifactManager.getLoadedArtifacts().values());
            active.addAll(artifactManager.equippedProfiles());
            for (Artifact artifact : active) {
                if (artifact != null && artifact.isInstabilityExpired(now)) {
                    artifact.clearInstability();
                    artifact.addLoreHistory("Instability faded.");
                    artifactManager.markDirty(artifact);
                    // Its text still says "unstable".
                    if (plugin instanceof obtuseloot.ObtuseLoot main)
                        main.getArtifactItemStorage().refreshCarried(artifact.getOwnerId(), artifact);
                }
            }
        }, 100L, 100L);
    }

    public void startEvolutionTask() {
        if (evolutionTask != null && !evolutionTask.isCancelled()) return;
        evolutionTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            obtuseloot.movement.Moved.tick();
            // Nothing can be measured while nobody plays, so what was measured does not grow old either.
            boolean played = localEcosystem != null && !Bukkit.getOnlinePlayers().isEmpty();
            var main = plugin instanceof obtuseloot.ObtuseLoot ours ? ours : null;
            if (played) part("ecology", () -> {
                localEcosystem.advanceTick();
                if (main != null && localEcosystem.pool().gameTick() % 20 == 0) obtuseloot.events.FollowThroughListener.checkArrivals(main);
            });
            if (main != null && main.getEquipmentAbilities() != null) part("equipment", main.getEquipmentAbilities()::tick);
            // Whatever hangs, flies or looks from elsewhere is brought back from here, whatever went wrong before.
            var stage = obtuseloot.abilities.verbs.Stage.live();
            if (stage != null) part("running abilities", stage::tick);
            if (main != null && main.getAirJumps() != null) part("air jumps", main.getAirJumps()::tick);
            part("evolution", () -> evolutionQueue.tick(RuntimeSettings.get().noncombatUpdateIntervalTicks(),
                    update -> applyEvolution(update, true), this::logEvolutionFailure));
        }, 1L, 1L);
    }

    private final java.util.Map<String, Integer> failures = new java.util.HashMap<>();
    /** One part of a tick that fails does not take the others with it. Failing at every tick it is logged once a minute. */
    void part(String what, Runnable work) {
        try { work.run(); }
        catch (RuntimeException exception) {
            if (failures.merge(what, 1, Integer::sum) % 1200 == 1)
                plugin.getLogger().log(Level.SEVERE, "The tick's work on " + what + " failed (" + failures.get(what) + " times so far)", exception);
        }
    }

    /** Called before unload/save. No extra selection roll or UI update on quit. */
    public void flushEvolution(UUID owner) {
        evolutionQueue.flush(owner, update -> applyEvolution(update, false), this::logEvolutionFailure);
        evolutionQueue.forget(owner);
    }
    public void flushEvolution(Artifact artifact) {
        evolutionQueue.flush(artifact, update -> applyEvolution(update, false), this::logEvolutionFailure);
    }

    private void applyEvolution(NonCombatEvolutionQueue.Pending update, boolean refreshAbilities) {
        Artifact current = artifactManager.getLoadedArtifacts().get(update.owner());
        var reputation = reputationManager.getLoadedReputations().get(update.owner());
        if (obtuseloot.artifacts.ArtifactStorageKeys.isItem(update.artifact().getArtifactStorageKey())) {
            current = artifactManager.resolveByStorageKey(update.artifact().getArtifactStorageKey());
            reputation = current == null ? null : current.getItemReputation();
        }
        if (!update.matches(current, reputation)) return; // stale, reset, rerolled or refused state
        artifactManager.markDirty(current);
        String oldArchetype = current.getArchetypePath();
        String oldEvolution = current.getEvolutionPath();
        String oldAwakening = current.getAwakeningPath();
        String oldConvergence = current.getConvergencePath();
        int oldDrift = current.getDriftLevel();
        evolutionEngine.evaluate(current, reputation);
        ArtifactProcessor.recordStateTransitions(current, oldArchetype, oldEvolution, oldAwakening, oldConvergence, oldDrift);
        if (refreshAbilities) {
            var player = Bukkit.getPlayer(update.owner());
            if (player != null && player.isOnline()) {
                itemAbilityManager.rebuildSubscriptions(update.owner(), current, reputation, "measured-outcome-window");
            }
        }
    }

    private void logEvolutionFailure(UUID owner, RuntimeException exception) {
        plugin.getLogger().log(Level.SEVERE, "[Evolution] Outcome update failed for " + owner + "; earned reputation is not replayed on retry.", exception);
    }
    private void cancelTask(BukkitTask task) {
        if (task != null) {
            task.cancel();
        }
    }
}
