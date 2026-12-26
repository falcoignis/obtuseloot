package obtuseloot.lore;

import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.significance.ArtifactSignificanceResolver;
import obtuseloot.text.Look;
import obtuseloot.text.ReadableNames;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class LoreEngine {
    private final LoreFragmentGenerator fragmentGenerator = new LoreFragmentGenerator();
    private final LoreHistoryFormatter historyFormatter = new LoreHistoryFormatter();
    private final ArtifactSignificanceResolver significanceResolver = new ArtifactSignificanceResolver();

    /**
     * Bounds the artifact's lore history after a state change. Players are not shown
     * internal state on the action bar; the item's name and lore carry the identity.
     */
    public void refreshLore(Player player, Artifact artifact, ArtifactReputation reputation) {
        historyFormatter.trimHistory(artifact, 80);
    }

    /** Compact internal summary for debug output only. */
    public String buildDebugSummary(Artifact artifact, ArtifactReputation reputation) {
        return artifact.getArchetypePath() + "|" + artifact.getEvolutionPath() + " D" + artifact.getDriftLevel()
                + " S" + reputation.getTotalScore();
    }

    /** What the item is, what it has become, and a sentence or two of story. */
    public List<String> buildLoreLines(Artifact artifact, ArtifactReputation reputation) {
        List<String> lines = new ArrayList<>();
        lines.add(artifact.getRarity().label() + Look.DOT + Look.TEXT + significanceResolver.resolve(artifact).title());
        lines.add(Look.TEXT + "Traits " + Look.VALUE + String.join(Look.DOT + Look.VALUE, traits(artifact)));
        if (LoreFragmentGenerator.awakened(artifact)) {
            lines.add(Look.STEP + "Awakened: " + Look.VALUE + ReadableNames.title(artifact.getAwakeningPath()));
        }
        if (LoreFragmentGenerator.converged(artifact)) {
            lines.add(Look.STEP + "Converged: " + Look.VALUE + ReadableNames.title(artifact.getConvergencePath()));
        }
        lines.add(Look.STORY + (fragmentGenerator.epithetFragment(artifact, reputation) + " "
                + fragmentGenerator.loreFragment(artifact, reputation)).trim());
        return lines;
    }

    private static final java.util.Map<obtuseloot.abilities.genome.GenomeTrait, String> TRAIT_WORDS = new java.util.EnumMap<>(java.util.Map.of(
            obtuseloot.abilities.genome.GenomeTrait.PRECISION_AFFINITY, "precise", obtuseloot.abilities.genome.GenomeTrait.CHAOS_AFFINITY, "unruly",
            obtuseloot.abilities.genome.GenomeTrait.MOBILITY_AFFINITY, "swift", obtuseloot.abilities.genome.GenomeTrait.SURVIVAL_INSTINCT, "hardy",
            obtuseloot.abilities.genome.GenomeTrait.STABILITY, "steady", obtuseloot.abilities.genome.GenomeTrait.VOLATILITY, "restless",
            obtuseloot.abilities.genome.GenomeTrait.RESONANCE, "resonant", obtuseloot.abilities.genome.GenomeTrait.KINETIC_BIAS, "forceful",
            obtuseloot.abilities.genome.GenomeTrait.MUTATION_SENSITIVITY, "changeable"));
    /**
     * The three inherited traits an item has most of, strongest first. They are what its offspring take after, and they
     * are its own: nothing here compares it with another item, so the line stays true in a chest.
     */
    public static List<String> traits(Artifact artifact) {
        var genome = artifact.getGenome();
        return java.util.Arrays.stream(obtuseloot.abilities.genome.GenomeTrait.values())
                .sorted(java.util.Comparator.comparingDouble((obtuseloot.abilities.genome.GenomeTrait trait) -> -genome.trait(trait)).thenComparing(Enum::ordinal))
                .limit(3).map(TRAIT_WORDS::get).toList();
    }

    public void recordLoreEvent(Artifact artifact, String eventId) {
        artifact.addLoreHistory(eventId);
        artifact.addNotableEvent(eventId);
    }
}
