package obtuseloot.equipment;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.inventory.EquipmentSlot;

/** Immutable, read-only publication boundary for asynchronous PlaceholderAPI consumers. */
public final class EquipmentViews {
    private volatile Map<String, String> integrations = Map.of();
    public void integrations(Map<String, String> status) { integrations = Map.copyOf(status); }
    private final Map<UUID, Map<String, Map<String, String>>> snapshots = new ConcurrentHashMap<>();
    private static final Map<String, EquipmentSlot> SLOTS = Map.of("mainhand", EquipmentSlot.HAND,
            "offhand", EquipmentSlot.OFF_HAND, "head", EquipmentSlot.HEAD, "chest", EquipmentSlot.CHEST,
            "legs", EquipmentSlot.LEGS, "feet", EquipmentSlot.FEET);
    public static String slotId(EquipmentSlot slot) {
        return SLOTS.entrySet().stream().filter(e -> e.getValue() == slot).findFirst().orElseThrow().getKey();
    }
    /** What changes while an item is worn: ticks of shared recovery left and the charges its abilities hold. */
    public record Status(long recoveryTicks, List<String> charges) {
        private static final Status NONE = new Status(0, List.of());
    }
    private volatile java.util.function.Consumer<UUID> contextsChanged = player -> { };
    /** Told the player whose {@link #contexts} changed; null to stop. */
    public void onContextsChange(java.util.function.Consumer<UUID> listener) {
        contextsChanged = listener == null ? player -> { } : listener;
    }
    /** What of a player's worn artifacts permissions may depend on. */
    public Map<String, String> contexts(UUID player) {
        var items = player == null ? List.<Map<String, String>>of() : snapshots.getOrDefault(player, Map.of()).values();
        return Map.of("obtuseloot:equipped", Boolean.toString(!items.isEmpty()),
                "obtuseloot:awakened", Boolean.toString(items.stream().anyMatch(item -> "true".equals(item.get("awakened")))),
                "obtuseloot:converged", Boolean.toString(items.stream().anyMatch(item -> "true".equals(item.get("converged")))));
    }
    public void publish(UUID player, Map<EquipmentSlot, EquippedArtifact> bindings,
                        Map<EquipmentSlot, List<String>> abilities, Set<String> passive) {
        publish(player, bindings, abilities, passive, Map.of());
    }
    public void publish(UUID player, Map<EquipmentSlot, EquippedArtifact> bindings,
                        Map<EquipmentSlot, List<String>> abilities, Set<String> passive, Map<EquipmentSlot, Status> status) {
        Map<String, Map<String, String>> result = new HashMap<>();
        for (var entry : bindings.entrySet()) {
            var binding = entry.getValue(); var artifact = binding.artifact();
            var values = new HashMap<String, String>();
            values.put("present", "true"); values.put("name", Objects.toString(artifact.getDisplayName(), ""));
            values.put("key", binding.key()); values.put("seed", Long.toString(binding.seed()));
            values.put("lineage", Objects.toString(artifact.getLatentLineage(), ""));
            values.put("generation", Integer.toString(artifact.getInheritanceGeneration()));
            values.put("rarity", artifact.getRarity().word());
            values.put("traits", String.join(", ", obtuseloot.lore.LoreEngine.traits(artifact)));
            values.put("evolution", Objects.toString(artifact.getEvolutionPath(), ""));
            values.put("reputation", Integer.toString(artifact.getItemReputation().getTotalScore()));
            values.put("abilities", String.join(", ", abilities.getOrDefault(entry.getKey(), List.of())));
            values.put("passives", passive.stream().filter(k -> k.startsWith(binding.key() + "@"))
                    .map(k -> k.substring(binding.key().length() + 1)).sorted().collect(java.util.stream.Collectors.joining(", ")));
            var now = status.getOrDefault(entry.getKey(), Status.NONE);
            values.put("ready", Boolean.toString(now.recoveryTicks() <= 0));
            values.put("recovery", Long.toString(Math.ceilDiv(Math.max(0, now.recoveryTicks()), 20L)));
            values.put("charges", String.join(", ", now.charges()));
            values.put("awakened", Boolean.toString(!"dormant".equalsIgnoreCase(artifact.getAwakeningPath())));
            values.put("converged", Boolean.toString(!"none".equalsIgnoreCase(artifact.getConvergencePath())));
            result.put(slotId(entry.getKey()), Map.copyOf(values));
        }
        var before = contexts(player);
        snapshots.put(player, Map.copyOf(result));
        if (!before.equals(contexts(player))) contextsChanged.accept(player);
    }
    public void remove(UUID player) {
        var before = contexts(player);
        snapshots.remove(player);
        if (!before.equals(contexts(player))) contextsChanged.accept(player);
    }
    public void clear() { snapshots.clear(); }
    public String value(UUID player, String parameter) {
        if (parameter.startsWith("integration_")) return integrations.get(parameter.substring("integration_".length()));
        var snapshot = player == null ? Map.<String, Map<String, String>>of() : snapshots.getOrDefault(player, Map.of());
        if (parameter.equals("equipped_count")) return Integer.toString(snapshot.size());
        int split = parameter.indexOf('_');
        if (split <= 0 || !SLOTS.containsKey(parameter.substring(0, split))) return null;
        String field = parameter.substring(split + 1);
        if (!Set.of("present", "name", "key", "seed", "lineage", "generation", "rarity", "traits", "evolution", "reputation", "abilities", "passives",
                "ready", "recovery", "charges", "awakened", "converged").contains(field)) return null;
        var item = snapshot.get(parameter.substring(0, split));
        if (item != null) return item.get(field);
        return switch (field) { case "present", "ready", "awakened", "converged" -> "false";
            case "generation", "reputation", "seed", "recovery" -> "0"; default -> ""; };
    }
}
