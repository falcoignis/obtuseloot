package obtuseloot.drift;

import obtuseloot.text.TransitionMessage;
import obtuseloot.evolution.GenomeEvolutionEngine;

import obtuseloot.artifacts.Artifact;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.entity.Player;
import obtuseloot.text.ArtifactTextChannel;
import obtuseloot.text.ArtifactTextResolver;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class DriftEngine {
    private final GenomeEvolutionEngine genomeEvolution;

    public DriftEngine() { this(new GenomeEvolutionEngine()); }

    public DriftEngine(GenomeEvolutionEngine genomeEvolution) {
        this.genomeEvolution = genomeEvolution;
    }

    private final ArtifactTextResolver textResolver = new ArtifactTextResolver();
    public boolean shouldDrift(ArtifactReputation reputation) {
        return shouldDrift(reputation, ThreadLocalRandom.current().nextDouble());
    }

    /** With a roll from the caller, so a simulation can draw it from its own seed. */
    public boolean shouldDrift(ArtifactReputation reputation, double roll) {
        RuntimeSettings.Snapshot s = RuntimeSettings.get();
        double chance = s.driftBaseChance() + reputation.getChaos() * s.driftChaosMultiplier()
                - reputation.getConsistency() * s.driftConsistencyReduction();
        chance = Math.max(0.0D, Math.min(s.driftMaxChance(), chance));
        return roll < chance;
    }

    public DriftMutation applyDrift(Player player, Artifact artifact, ArtifactReputation reputation) {
        DriftProfile profile = resolveProfile(artifact, reputation);
        // Somebody who kills fast with single blows has an item that drifts at every second or third kill. While it is
        // unstable in the same way already, one more drift is no news.
        boolean news = artifact.isInstabilityExpired(System.currentTimeMillis()) || !profile.instabilityType().equals(artifact.getCurrentInstabilityState());
        return applyProfile(player, artifact, profile, news);
    }


    public DriftMutation applyDriftSimulation(Artifact artifact, ArtifactReputation reputation) {
        DriftProfile profile = resolveProfile(artifact, reputation);
        applyBiasMutation(artifact, profile);
        artifact.incrementDriftLevel();
        artifact.incrementTotalDrifts();
        long now = System.currentTimeMillis();
        artifact.setLastDriftTimestamp(now);
        artifact.setDriftAlignment(profile.name().toLowerCase(java.util.Locale.ROOT));
        String instability = maybeApplyInstability(artifact, profile);
        String msg = buildDriftMessage(artifact, profile);
        artifact.addDriftHistory(msg);
        artifact.addLoreHistory(msg);
        artifact.addNotableEvent("drift." + profile.name().toLowerCase(java.util.Locale.ROOT));
        genomeEvolution.advance(artifact);
        return new DriftMutation(true, profile.name().toLowerCase(java.util.Locale.ROOT), msg, true, instability);
    }
    public DriftMutation forceDrift(Player player, Artifact artifact, ArtifactReputation reputation) {
        DriftProfile profile = resolveProfile(artifact, reputation);
        return applyProfile(player, artifact, profile, true);
    }

    private DriftMutation applyProfile(Player player, Artifact artifact, DriftProfile profile, boolean news) {
        applyBiasMutation(artifact, profile);
        artifact.incrementDriftLevel();
        artifact.incrementTotalDrifts();
        long now = System.currentTimeMillis();
        artifact.setLastDriftTimestamp(now);
        artifact.setDriftAlignment(profile.name().toLowerCase(java.util.Locale.ROOT));
        String instability = maybeApplyInstability(artifact, profile);
        String msg = buildDriftMessage(artifact, profile);
        artifact.addDriftHistory(msg);
        artifact.addLoreHistory(msg);
        artifact.addNotableEvent("drift." + profile.name().toLowerCase(java.util.Locale.ROOT));
        genomeEvolution.advance(artifact);
        if (news) player.sendMessage(TransitionMessage.of(obtuseloot.text.Look.STEP, artifact, "drifted", profile.name(), msg));
        return new DriftMutation(true, profile.name().toLowerCase(java.util.Locale.ROOT), msg, true, instability);
    }

    public DriftProfile resolveProfile(Artifact artifact, ArtifactReputation reputation) {
        Map<String, Double> scores = new java.util.LinkedHashMap<>();
        scores.put("chaos", (double) reputation.getChaos());
        scores.put("brutality", (double) reputation.getBrutality());
        scores.put("precision", (double) reputation.getPrecision());
        scores.put("survival", (double) reputation.getSurvival());
        scores.put("mobility", (double) reputation.getMobility());
        return switch (obtuseloot.evolution.HighestScore.of(scores, artifact.getArtifactSeed())) {
            case "chaos" -> DriftProfile.VOLATILE;
            case "brutality" -> DriftProfile.PREDATORY;
            case "precision" -> DriftProfile.ASCETIC;
            case "survival" -> DriftProfile.HOLLOW;
            case "mobility" -> DriftProfile.TEMPEST;
            default -> DriftProfile.PARADOX;
        };
    }

    public void applyBiasMutation(Artifact artifact, DriftProfile profile) {
        profile.biasDeltaMap().forEach((k, v) -> artifact.getDriftBiasAdjustments().merge(k, v, Double::sum));
    }

    public String maybeApplyInstability(Artifact artifact, DriftProfile profile) {
        long expiry = System.currentTimeMillis() + (RuntimeSettings.get().driftInstabilityDurationSeconds() * 1000L);
        artifact.setInstabilityState(profile.instabilityType(), expiry);
        return profile.instabilityType();
    }

    public String buildDriftMessage(Artifact artifact, DriftProfile profile) {
        return textResolver.compose(artifact, ArtifactTextChannel.DRIFT, profile.name().toLowerCase(java.util.Locale.ROOT));
    }
}
