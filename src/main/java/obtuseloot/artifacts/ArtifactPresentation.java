package obtuseloot.artifacts;

import obtuseloot.abilities.AbilityDefinition;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The player-readable text written onto an artifact item. */
public final class ArtifactPresentation {
    /** Prefix of a name ObtuseLoot rendered; a name without it was set by the player and is kept. */
    public static final String NAME_STYLE = "§d";

    private ArtifactPresentation() {
    }

    public static List<String> loreLines(List<String> narrative, List<AbilityDefinition> abilities) {
        List<String> lines = new ArrayList<>();
        for (String line : narrative) {
            if (line != null && !line.isBlank()) {
                lines.add(line);
            }
        }
        lines.add("");
        if (abilities.isEmpty()) {
            lines.add("§8No abilities have formed yet.");
            return lines;
        }
        lines.add("§7Abilities:");
        Set<String> seen = new LinkedHashSet<>();
        for (AbilityDefinition ability : abilities) {
            if (!seen.add(ability.id())) {
                continue;
            }
            lines.add("§b• " + ability.name());
            String hint = ability.effectPattern();
            if (hint != null && !hint.isBlank()) {
                lines.add("§8  " + hint);
            }
        }
        return lines;
    }
}
