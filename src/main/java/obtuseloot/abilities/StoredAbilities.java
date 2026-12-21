package obtuseloot.abilities;

import obtuseloot.evolution.SavedState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The abilities an item chose for its current genome revision, saved with the item. Name, family and metadata are not
 * part of it: those are catalog facts and follow the catalog.
 */
public record StoredAbilities(String profileId, List<Entry> entries) {
    public record Entry(String id, AbilityTrigger trigger, AbilityMechanic mechanic, String effectPattern, String memoryVariant,
                        List<String> stages, List<AbilityEffect> effects, List<AbilityModifier> modifiers) {
        public Entry {
            stages = List.copyOf(stages);
            effects = List.copyOf(effects);
            modifiers = List.copyOf(modifiers);
        }
    }

    public StoredAbilities {
        entries = List.copyOf(entries);
    }

    static StoredAbilities of(AbilityProfile profile) {
        return new StoredAbilities(profile.profileId(), profile.abilities().stream().map(ability -> new Entry(ability.id(),
                ability.trigger(), ability.mechanic(), ability.effectPattern(), ability.memoryVariant(),
                List.of(ability.stage1(), ability.stage2(), ability.stage3(), ability.stage4(), ability.stage5()),
                ability.effects(), ability.supportModifiers())).toList());
    }

    /**
     * The usable abilities. One that has left the catalog, or that the catalog now binds to another trigger or
     * mechanic, is left out but stays stored, so it is back once the catalog offers it again.
     */
    AbilityProfile restore(AbilityRegistry registry) {
        List<AbilityDefinition> abilities = new ArrayList<>();
        for (Entry entry : entries) {
            AbilityTemplate template = registry.templateById(entry.id());
            if (template == null) {
                continue;
            }
            AbilityDefinition ability = new AbilityDefinition(template.id(), template.name(), template.family(), entry.trigger(), entry.mechanic(),
                    entry.effectPattern(), template.evolutionVariant(), template.driftVariant(), template.awakeningVariant(),
                    template.convergenceVariant(), entry.memoryVariant(), entry.modifiers(), entry.effects(), template.metadata(),
                    entry.stages().get(0), entry.stages().get(1), entry.stages().get(2), entry.stages().get(3), entry.stages().get(4));
            if (registry.executableVariant(ability, null) != null) {
                abilities.add(ability);
            }
        }
        return new AbilityProfile(profileId, List.copyOf(abilities));
    }

    public List<Map<String, Object>> toRows() {
        return entries.stream().map(entry -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", entry.id());
            row.put("trigger", entry.trigger().name());
            row.put("mechanic", entry.mechanic().name());
            row.put("effect-pattern", entry.effectPattern());
            row.put("memory-variant", entry.memoryVariant());
            row.put("stages", entry.stages());
            row.put("effects", entry.effects().stream().map(effect -> {
                Map<String, Object> effectRow = new LinkedHashMap<>();
                effectRow.put("description", effect.description());
                effectRow.put("type", effect.type().name());
                effectRow.put("scale", effect.supportModifier());
                return effectRow;
            }).toList());
            row.put("modifiers", entry.modifiers().stream().map(modifier -> {
                Map<String, Object> modifierRow = new LinkedHashMap<>();
                modifierRow.put("id", modifier.id());
                modifierRow.put("description", modifier.description());
                modifierRow.put("scale", modifier.scalar());
                modifierRow.put("behavioral", modifier.behavioral());
                return modifierRow;
            }).toList());
            return row;
        }).toList();
    }

    /** Free text from the catalog may be empty, but never missing. */
    private static String wording(Map<?, ?> row, String key) {
        if (row.get(key) instanceof String text) {
            return text;
        }
        throw new IllegalArgumentException("Missing or invalid saved value: " + key);
    }

    /** Throws on anything missing or invalid. */
    public static StoredAbilities fromRows(String profileId, Map<?, ?> saved, String key) {
        List<Entry> entries = new ArrayList<>();
        for (Map<?, ?> row : SavedState.rows(saved, key)) {
            List<String> stages = SavedState.list(row, "stages").stream().map(String.class::cast).toList();
            if (stages.size() != 5) {
                throw new IllegalArgumentException("An ability has five stages");
            }
            entries.add(new Entry(SavedState.text(row, "id"), AbilityTrigger.valueOf(SavedState.text(row, "trigger")),
                    AbilityMechanic.valueOf(SavedState.text(row, "mechanic")), wording(row, "effect-pattern"),
                    wording(row, "memory-variant"), stages,
                    SavedState.rows(row, "effects").stream().map(effect -> new AbilityEffect(wording(effect, "description"),
                            AbilityEffectType.valueOf(SavedState.text(effect, "type")), SavedState.number(effect, "scale"))).toList(),
                    SavedState.rows(row, "modifiers").stream().map(modifier -> new AbilityModifier(SavedState.text(modifier, "id"),
                            wording(modifier, "description"), SavedState.number(modifier, "scale"),
                            SavedState.flag(modifier, "behavioral"))).toList()));
        }
        if (profileId == null || profileId.isBlank() || entries.isEmpty()) {
            throw new IllegalArgumentException("Incomplete ability set");
        }
        return new StoredAbilities(profileId, entries);
    }
}
