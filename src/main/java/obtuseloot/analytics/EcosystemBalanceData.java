package obtuseloot.analytics;

import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTemplate;
import obtuseloot.abilities.StoredAbilities;
import obtuseloot.artifacts.Artifact;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * The counts behind the static dashboard: how often each ability family, branch path, trigger and mechanic occurs, and
 * how many items each lineage has.
 * They come from items the engine produced, either a simulation's or those equipped on this server.
 */
public record EcosystemBalanceData(Map<String, Integer> families, Map<String, Integer> branches,
                                   Map<String, Integer> triggers, Map<String, Integer> mechanics,
                                   Map<String, Integer> lineages) {

    /** Counts the abilities these items currently carry. Reading them chooses nothing and changes no item. */
    public static EcosystemBalanceData of(Collection<Artifact> artifacts, AbilityRegistry registry) {
        Map<String, Integer> families = new TreeMap<>();
        Map<String, Integer> branchPaths = new TreeMap<>();
        Map<String, Integer> triggers = new TreeMap<>();
        Map<String, Integer> mechanics = new TreeMap<>();
        Map<String, Integer> lineages = new TreeMap<>();
        for (Artifact artifact : artifacts) {
            StoredAbilities abilities = artifact.getAbilities();
            if (abilities == null) {
                continue;
            }
            count(branchPaths, artifact.getLastAbilityBranchPath());
            count(lineages, artifact.getLatentLineage());
            for (StoredAbilities.Entry entry : abilities.entries()) {
                AbilityTemplate template = registry.templateById(entry.id());
                if (template != null) {
                    count(families, template.family().name().toLowerCase(Locale.ROOT));
                }
                count(triggers, entry.trigger().name().toLowerCase(Locale.ROOT));
                count(mechanics, entry.mechanic().name().toLowerCase(Locale.ROOT));
            }
        }
        return ofCounts(families, branchPaths, triggers, mechanics, lineages);
    }

    /** Without lineage counts, the dashboard says that it has no lineage data. */
    public static EcosystemBalanceData ofCounts(Map<String, Integer> families, Map<String, Integer> branchPaths,
                                                Map<String, Integer> triggers, Map<String, Integer> mechanics) {
        return ofCounts(families, branchPaths, triggers, mechanics, Map.of());
    }

    /** @param branchPaths how many items have each path, a list such as {@code [ability->branch, ability->branch]} */
    public static EcosystemBalanceData ofCounts(Map<String, Integer> families, Map<String, Integer> branchPaths,
                                                Map<String, Integer> triggers, Map<String, Integer> mechanics,
                                                Map<String, Integer> lineages) {
        Map<String, Integer> branches = new TreeMap<>();
        branchPaths.forEach((path, items) -> {
            for (String branch : path.replaceAll("[\\[\\]]", "").split(",")) {
                if (!branch.isBlank()) {
                    branches.merge(branch.trim(), items, Integer::sum);
                }
            }
        });
        return new EcosystemBalanceData(families, branches, triggers, mechanics, lineages);
    }

    public void write(Path target) throws IOException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        Files.writeString(target, "{\n"
                + "  \"familyDistribution\": " + json(families) + ",\n"
                + "  \"branchDistribution\": " + json(branches) + ",\n"
                + "  \"triggerDiversity\": " + json(triggers) + ",\n"
                + "  \"mechanicDiversity\": " + json(mechanics) + ",\n"
                + "  \"lineageDistribution\": " + json(lineages) + "\n}\n");
    }

    private static void count(Map<String, Integer> counts, String key) {
        counts.merge(key, 1, Integer::sum);
    }

    private static String json(Map<String, Integer> counts) {
        StringJoiner entries = new StringJoiner(", ", "{", "}");
        new TreeMap<>(counts).forEach((key, count) -> entries.add("\"" + key.replace("\\", "\\\\").replace("\"", "\\\"") + "\": " + count));
        return entries.toString();
    }
}
