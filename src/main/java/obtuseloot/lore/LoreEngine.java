package obtuseloot.lore;

import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.significance.ArtifactSignificanceResolver;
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
        lines.add("§7" + significanceResolver.resolve(artifact).title());
        if (LoreFragmentGenerator.awakened(artifact)) {
            lines.add("§dAwakened: §f" + ReadableNames.title(artifact.getAwakeningPath()));
        }
        if (LoreFragmentGenerator.converged(artifact)) {
            lines.add("§6Converged: §f" + ReadableNames.title(artifact.getConvergencePath()));
        }
        lines.add("§7§o" + (fragmentGenerator.epithetFragment(artifact, reputation) + " "
                + fragmentGenerator.loreFragment(artifact, reputation)).trim());
        return lines;
    }

    public void recordLoreEvent(Artifact artifact, String eventId) {
        artifact.addLoreHistory(eventId);
        artifact.addNotableEvent(eventId);
    }
}
