package obtuseloot.obtuseengine;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityDispatchResult;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.eligibility.ArtifactEligibility;
import obtuseloot.combat.CombatContext;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.drift.DriftMutation;
import obtuseloot.memory.ArtifactMemoryEvent;
import obtuseloot.names.ArtifactNameResolver;
import obtuseloot.artifacts.ArtifactArchetypeValidator;
import obtuseloot.artifacts.ArtifactIdentityTransition;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.List;

public final class ArtifactProcessor {
    /** Two precise hits kill an ordinary mob of 20 health, so a streak outlasts one enemy. */
    private static final int PRECISION_STREAK_HITS = 3;
    /** A battle is long once it has lasted this many combat windows: 30 seconds with the default settings. */
    private static final int LONG_BATTLE_WINDOWS = 3;

    private ArtifactProcessor() {
    }

    public static void processKill(Player player) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return; // stored state unreadable; never act on (or create) a substitute
        }
        plugin.getArtifactManager().markDirty(artifact);
        plugin.getArtifactUsageTracker().trackUse(artifact);
        CombatContext context = plugin.getCombatContextManager().get(player.getUniqueId());

        String oldArchetype = artifact.getArchetypePath();
        String oldEvolution = artifact.getEvolutionPath();
        String oldAwakening = artifact.getAwakeningPath();
        String oldConvergence = artifact.getConvergencePath();
        int oldDriftLevel = artifact.getDriftLevel();

        rep.recordKill();
        plugin.getArtifactUsageTracker().trackKillParticipation(artifact);
        if (rep.getKills() == 1) { recordMemoryEvent(plugin, artifact, rep, ArtifactMemoryEvent.FIRST_KILL, "first-kill"); }
        applyContextKillBonuses(player, context, rep, artifact);

        plugin.getEvolutionEngine().evaluate(player, artifact, rep);
        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_KILL, 1D, "kill");
        if (plugin.getDriftEngine().shouldDrift(rep)) {
            DriftMutation mutation = plugin.getDriftEngine().applyDrift(player, artifact, rep);
            if (mutation.applied()) {
                plugin.getEvolutionEngine().evaluate(player, artifact, rep);
                triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_DRIFT_MUTATION, 1D, mutation.profileId());
            }
        }

        ArtifactIdentityTransition awakeningTransition = plugin.getAwakeningEngine().evaluate(player, artifact, rep);
        if (awakeningTransition != null) {
            Artifact replacement = plugin.getArtifactManager().replaceIdentity(player.getUniqueId(), awakeningTransition);
            plugin.getArtifactUsageTracker().transitionIdentity(artifact, replacement);
            plugin.getLineageRegistry().recordIdentityTransition(artifact, replacement, awakeningTransition.reason(), replacement.getConvergencePath());
            artifact = replacement;
            plugin.getEvolutionEngine().evaluate(player, artifact, rep); // now, so the next kill doesn't change its abilities again
            plugin.getArtifactUsageTracker().trackAwakening(artifact);
            recordMemoryEvent(plugin, artifact, rep, ArtifactMemoryEvent.AWAKENING, "awakening");
            triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_AWAKENING, 1D, artifact.getAwakeningPath());
        }
        ArtifactIdentityTransition convergenceTransition = plugin.getConvergenceEngine().evaluate(player, artifact, rep);
        if (convergenceTransition != null) {
            Artifact replacement = plugin.getArtifactManager().replaceIdentity(player.getUniqueId(), convergenceTransition);
            plugin.getArtifactUsageTracker().transitionIdentity(artifact, replacement);
            plugin.getLineageRegistry().recordIdentityTransition(artifact, replacement, convergenceTransition.reason(), replacement.getConvergencePath());
            artifact = replacement;
            plugin.getEvolutionEngine().evaluate(player, artifact, rep);
            plugin.getArtifactUsageTracker().trackConvergenceParticipation(artifact);
            recordMemoryEvent(plugin, artifact, rep, ArtifactMemoryEvent.CONVERGENCE, "convergence");
            triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_CONVERGENCE, 1D, artifact.getConvergencePath());
        }

        recordStateTransitions(artifact, oldArchetype, oldEvolution, oldAwakening, oldConvergence, oldDriftLevel);
        plugin.getItemAbilityManager().rebuildSubscriptions(player.getUniqueId(), artifact, rep, "kill-cycle-state-change");
        context.resetAfterKill();
        plugin.getLoreEngine().refreshLore(player, artifact, rep);
        plugin.getArtifactManager().markDirty(player.getUniqueId());
    }

    public static void processCombat(Player player, EntityDamageByEntityEvent event) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return; // stored state unreadable; never act on (or create) a substitute
        }
        plugin.getArtifactUsageTracker().trackUse(artifact);
        CombatContext context = plugin.getCombatContextManager().get(player.getUniqueId());

        long now = plugin.getCombatContextManager().now();
        enterFight(context, rep, now);
        context.addTarget(event.getEntity().getUniqueId());

        boolean precise = event.getFinalDamage() >= RuntimeSettings.get().precisionThresholdDamage();
        boolean aimed = event.getCause() == DamageCause.ENTITY_ATTACK || event.getCause() == DamageCause.PROJECTILE;
        if (aimed && rep.recordAimedHit(precise) >= PRECISION_STREAK_HITS) {
            recordMemoryOfFight(artifact, ArtifactMemoryEvent.PRECISION_STREAK);
        }
        if (rep.fightDuration(now) >= LONG_BATTLE_WINDOWS * RuntimeSettings.get().combatWindowMs()) {
            recordMemoryOfFight(artifact, ArtifactMemoryEvent.LONG_BATTLE);
        }

        if (precise) {
            applyReputationGainWithAwakening(artifact, rep, "precision");
        } else {
            applyReputationGainWithAwakening(artifact, rep, "brutality");
        }
        applyReputationGainWithAwakening(artifact, rep, "consistency");

        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_HIT, event.getFinalDamage(), "combat");
        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_CHAIN_COMBAT, 1D, "combat-chain");
        applyCombatContextBonuses(player, context, rep, artifact);
        plugin.getLoreEngine().refreshLore(player, artifact, rep);
        plugin.getArtifactManager().markDirty(player.getUniqueId());
    }

    public static void processAbilityTrigger(Player player, AbilityTrigger trigger, double value, String source) {
        processAbilityTriggerWithResult(player, trigger, value, source, AbilityRuntimeContext.passive(obtuseloot.abilities.AbilitySource.OTHER));
    }

    public static AbilityDispatchResult processAbilityTriggerWithResult(Player player, AbilityTrigger trigger, double value, String source) {
        return processAbilityTriggerWithResult(player, trigger, value, source, AbilityRuntimeContext.passive(obtuseloot.abilities.AbilitySource.OTHER));
    }

    public static AbilityDispatchResult processAbilityTriggerWithResult(Player player,
                                                                        AbilityTrigger trigger,
                                                                        double value,
                                                                        String source,
                                                                        AbilityRuntimeContext runtimeContext) {
        return processAbilityTriggerWithResult(player, trigger, value, source, runtimeContext, null);
    }

    public static AbilityDispatchResult processAbilityTriggerWithResult(Player player,
                                                                        AbilityTrigger trigger,
                                                                        double value,
                                                                        String source,
                                                                        AbilityRuntimeContext runtimeContext,
                                                                        org.bukkit.event.Event liveEvent) {
        ObtuseLoot plugin = ObtuseLoot.get();
        if (plugin.getEquipmentAbilities() != null) {
            var input = liveEvent instanceof org.bukkit.event.player.PlayerInteractEvent interaction
                    ? obtuseloot.abilities.AbilityInput.secondary(interaction.getHand(), interaction.getAction())
                    : liveEvent instanceof org.bukkit.event.player.PlayerInteractAtEntityEvent interaction
                    ? obtuseloot.abilities.AbilityInput.secondary(interaction.getHand(), null)
                    : obtuseloot.abilities.AbilityInput.event();
            var token = plugin.getEquipmentAbilities().capture(player, input);
            return plugin.getEquipmentAbilities().dispatch(player, token, trigger, value, source, runtimeContext, liveEvent);
        }
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return new AbilityDispatchResult(null, List.of()); // stored state unreadable; dispatch nothing
        }
        plugin.getArtifactUsageTracker().trackUse(artifact);
        ArtifactArchetypeValidator.requireValid(artifact, "ability dispatch");
        AbilityEventContext eventContext = new AbilityEventContext(trigger, artifact, rep, value, source, runtimeContext, liveEvent);
        AbilityDispatchResult activated = plugin.getItemAbilityManager() == null
                ? new AbilityDispatchResult(eventContext, List.of())
                : plugin.getItemAbilityManager().resolveDispatch(eventContext);
        plugin.getLoreEngine().refreshLore(player, artifact, rep);
        plugin.getArtifactManager().markDirty(player.getUniqueId());
        return activated;
    }

    public static void processSimulatedCombat(Player player, double damage) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return; // stored state unreadable; never act on (or create) a substitute
        }
        plugin.getArtifactUsageTracker().trackUse(artifact);
        CombatContext context = plugin.getCombatContextManager().get(player.getUniqueId());

        enterFight(context, rep, plugin.getCombatContextManager().now());

        if (damage >= RuntimeSettings.get().precisionThresholdDamage()) {
            applyReputationGainWithAwakening(artifact, rep, "precision");
        } else {
            applyReputationGainWithAwakening(artifact, rep, "brutality");
        }
        applyReputationGainWithAwakening(artifact, rep, "consistency");

        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_HIT, damage, "combat-sim");
        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_CHAIN_COMBAT, 1D, "combat-chain");
        applyCombatContextBonuses(player, context, rep, artifact);
        plugin.getLoreEngine().refreshLore(player, artifact, rep);
        plugin.getArtifactManager().markDirty(player.getUniqueId());
    }

    public static void processSimulatedKill(Player player) {
        processKill(player);
    }

    public static void processSimulatedMultiKill(Player player, int count) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return; // stored state unreadable; never act on (or create) a substitute
        }
        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_MULTI_KILL, count, "multi-kill");
        recordMemoryEvent(plugin, artifact, rep, ArtifactMemoryEvent.MULTIKILL_CHAIN, "multi-kill");
        for (int i = 0; i < count; i++) {
            processKill(player);
        }
    }

    public static void processSimulatedBossKill(Player player) {
        ObtuseLoot plugin = ObtuseLoot.get();
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        ArtifactReputation rep = artifact == null ? null : artifact.getItemReputation();
        if (rep == null || artifact == null) {
            return; // stored state unreadable; never act on (or create) a substitute
        }
        rep.recordBossKill();
        if (rep.getBossKills() == 1) { recordMemoryEvent(plugin, artifact, rep, ArtifactMemoryEvent.FIRST_BOSS_KILL, "boss-kill"); }
        triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_BOSS_KILL, rep.getBossKills(), "boss-kill");
        processKill(player);
    }

    public static void applyCombatContextBonuses(Player player, CombatContext context, ArtifactReputation rep, Artifact artifact) {
        if (context.getRecentMovementDistance() >= RuntimeSettings.get().mobilityDistanceThreshold()) {
            applyReputationGainWithAwakening(artifact, rep, "mobility");
            triggerAbility(ObtuseLoot.get(), artifact, rep, AbilityTrigger.ON_MOVEMENT, context.getRecentMovementDistance(), "movement");
            triggerAbility(ObtuseLoot.get(), artifact, rep, AbilityTrigger.ON_REPOSITION, context.getRecentMovementDistance(), "movement");
            context.consumeMovement(RuntimeSettings.get().mobilityDistanceThreshold());
        }

        if (player.getHealth() <= RuntimeSettings.get().lowHealthThreshold()) {
            applyReputationGainWithAwakening(artifact, rep, "survival");
            triggerAbility(ObtuseLoot.get(), artifact, rep, AbilityTrigger.ON_LOW_HEALTH, player.getHealth(), "low-health");
        }
    }

    public static void applyContextKillBonuses(Player player, CombatContext context, ArtifactReputation rep, Artifact artifact) {
        if (context.getRecentMovementDistance() >= RuntimeSettings.get().mobilityDistanceThreshold()) {
            applyReputationGainWithAwakening(artifact, rep, "mobility");
            triggerAbility(ObtuseLoot.get(), artifact, rep, AbilityTrigger.ON_MOVEMENT, context.getRecentMovementDistance(), "movement");
            triggerAbility(ObtuseLoot.get(), artifact, rep, AbilityTrigger.ON_REPOSITION, context.getRecentMovementDistance(), "movement");
            context.consumeMovement(RuntimeSettings.get().mobilityDistanceThreshold());
        }
    }

    public static void applyReputationGainWithAwakening(Artifact artifact, ArtifactReputation rep, String statKey) {
        double multiplier = Math.max(1.0D, artifact.getAwakeningGainMultiplier(statKey));
        int applications = Math.max(1, (int) Math.floor(multiplier));
        for (int i = 0; i < applications; i++) {
            incrementRep(rep, statKey);
        }
    }


    private static AbilityDispatchResult triggerAbility(ObtuseLoot plugin, Artifact artifact, ArtifactReputation rep, AbilityTrigger trigger, double value, String source) {
        return triggerAbility(plugin, artifact, rep, trigger, value, source, AbilityRuntimeContext.passive(obtuseloot.abilities.AbilitySource.OTHER));
    }

    private static AbilityDispatchResult triggerAbility(ObtuseLoot plugin,
                                                        Artifact artifact,
                                                        ArtifactReputation rep,
                                                        AbilityTrigger trigger,
                                                        double value,
                                                        String source,
                                                        AbilityRuntimeContext runtimeContext) {
        ArtifactArchetypeValidator.requireValid(artifact, "ability dispatch");
        if (plugin.getItemAbilityManager() == null) {
            return new AbilityDispatchResult(new AbilityEventContext(trigger, artifact, rep, value, source, runtimeContext), List.of());
        }
        if (plugin.getEquipmentAbilities() != null) {
            var player = org.bukkit.Bukkit.getPlayer(artifact.getOwnerId());
            if (player == null) return new AbilityDispatchResult(null, List.of());
            var token = plugin.getEquipmentAbilities().capture(player, obtuseloot.abilities.AbilityInput.event());
            return plugin.getEquipmentAbilities().dispatch(player, token, trigger, value, source, runtimeContext, null);
        }
        return plugin.getItemAbilityManager().resolveDispatch(new AbilityEventContext(trigger, artifact, rep, value, source, runtimeContext, null, true));
    }

    /** The held item is in combat now. A new fight starts with no targets. */
    public static void enterFight(CombatContext context, ArtifactReputation rep, long now) {
        if (rep.enterFight(now, RuntimeSettings.get().combatWindowMs())) {
            context.getRecentTargets().clear();
        }
        context.markCombat(now);
    }

    /** Something the held item lived through. */
    public static void recordMemory(Artifact artifact, ArtifactMemoryEvent event) {
        recordMemoryEvent(ObtuseLoot.get(), artifact, artifact.getItemReputation(), event, "live");
    }

    /** At most once in each fight: a memory is a notable moment, not a count of hits. */
    public static void recordMemoryOfFight(Artifact artifact, ArtifactMemoryEvent event) {
        if (artifact.getItemReputation().firstInFight(event)) {
            recordMemory(artifact, event);
        }
    }

    private static void recordMemoryEvent(ObtuseLoot plugin,
                                          Artifact artifact,
                                          ArtifactReputation rep,
                                          ArtifactMemoryEvent event,
                                          String source) {
        plugin.getArtifactMemoryEngine().recordAndProfile(artifact, event);
        long now = System.currentTimeMillis();
        if (plugin.getArtifactMemoryEngine().shouldEmitMemoryTrigger(artifact, event, now)) {
            triggerAbility(plugin, artifact, rep, AbilityTrigger.ON_MEMORY_EVENT, artifact.getMemory().pressure(), "memory-event:" + source + ":" + event.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static void incrementRep(ArtifactReputation rep, String statKey) {
        switch (statKey) {
            case "precision" -> rep.recordPrecision();
            case "brutality" -> rep.recordBrutality();
            case "survival" -> rep.recordSurvival();
            case "mobility" -> rep.recordMobility();
            case "chaos" -> rep.recordChaos();
            case "consistency" -> rep.recordConsistency();
            default -> {
            }
        }
    }

    public static void recordStateTransitions(Artifact artifact,
                                              String oldArchetype,
                                              String oldEvolution,
                                              String oldAwakening,
                                              String oldConvergence,
                                              int oldDriftLevel) {
        if (!oldArchetype.equals(artifact.getArchetypePath())) {
            artifact.addLoreHistory("Archetype shifted: " + oldArchetype + " -> " + artifact.getArchetypePath());
            artifact.addNotableEvent("archetype." + artifact.getArchetypePath());
        }
        if (!oldEvolution.equals(artifact.getEvolutionPath())) {
            artifact.addLoreHistory("Evolution path: " + oldEvolution + " -> " + artifact.getEvolutionPath());
            artifact.addNotableEvent("evolution." + artifact.getEvolutionPath());
        }
        if (!oldAwakening.equals(artifact.getAwakeningPath())) {
            artifact.addLoreHistory("Awakening manifested: " + artifact.getAwakeningPath());
            artifact.addNotableEvent("awakening." + artifact.getAwakeningPath().toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
        }
        if (!oldConvergence.equals(artifact.getConvergencePath())) {
            artifact.addLoreHistory("Convergence milestone: " + artifact.getConvergencePath());
            artifact.addNotableEvent("convergence." + artifact.getConvergencePath());
        }
        if (oldDriftLevel != artifact.getDriftLevel()) {
            artifact.addLoreHistory("Drift level increased to " + artifact.getDriftLevel());
        }
        ArtifactNameResolver.refresh(artifact, artifact.getNaming());
    }
}
