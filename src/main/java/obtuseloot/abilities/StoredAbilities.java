package obtuseloot.abilities;

import obtuseloot.evolution.SavedState;

import obtuseloot.abilities.sense.Sense;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The abilities an item was born with or gained, saved with the item. Name, family and metadata are not part of it:
 * those are catalog facts and follow the catalog.
 */
public record StoredAbilities(String profileId, List<Entry> entries) {
    public record Entry(String id, AbilityTrigger trigger, AbilityMechanic mechanic, String effectPattern, String memoryVariant,
                        List<String> stages, List<AbilityEffect> effects, List<AbilityModifier> modifiers) {
        public Entry {
            stages = List.copyOf(stages);
            effects = List.copyOf(effects);
            modifiers = List.copyOf(modifiers);
        }
        /** The inherited program of a sense, which is saved as its effect pattern; null for every other ability. */
        public Sense sense() { return evolved() ? Sense.parse(effectPattern) : null; }
        /** Whether it is a sense, without reading its program. */
        public boolean evolved() { return id.indexOf('#') >= 0; }
    }

    static Entry entry(AbilityTemplate template) {
        return new Entry(template.id(), template.trigger(), template.mechanic(), template.effectPattern(), template.memoryVariant(),
                List.of(template.effectPattern(), template.evolutionVariant(), template.driftVariant(), template.awakeningVariant(),
                        template.convergenceVariant()), List.of(), template.supportModifiers());
    }
    /** The id names the program, because an item can hold several senses and each recovers on its own. */
    static Entry entry(AbilityTemplate template, Sense sense) { return entry(template, sense, sense.name()); }
    static Entry entry(AbilityTemplate template, Sense sense, String name) {
        String program = sense.encode();
        return new Entry(template.id() + "#" + String.format("%08x", program.hashCode()), sense.input(), template.mechanic(), program,
                template.memoryVariant(), java.util.Collections.nCopies(5, name), List.of(), template.supportModifiers());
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
            AbilityDefinition ability = definition(entry, registry);
            if (ability != null && registry.executableVariant(ability, null) != null) {
                abilities.add(ability);
            }
        }
        return new AbilityProfile(profileId, List.copyOf(abilities));
    }

    /** The ability with that id, or null when the item or the catalog no longer has it. */
    public AbilityDefinition ability(String id, AbilityRegistry registry) {
        return entries.stream().filter(entry -> entry.id().equals(id)).findFirst().map(entry -> definition(entry, registry)).orElse(null);
    }

    static AbilityDefinition definition(Entry entry, AbilityRegistry registry) {
        AbilityTemplate template = registry.templateById(entry.id());
        if (template == null) return null;
        Sense sense = entry.sense();
        return new AbilityDefinition(entry.id(), sense == null ? template.name() : registry.name(sense), template.family(), entry.trigger(), entry.mechanic(),
                entry.effectPattern(), template.evolutionVariant(), template.driftVariant(), template.awakeningVariant(),
                template.convergenceVariant(), entry.memoryVariant(), entry.modifiers(), entry.effects(),
                sense == null ? template.metadata() : registry.withBudgetDefaults(entry.trigger(), template.metadata()),
                entry.stages().get(0), entry.stages().get(1), entry.stages().get(2), entry.stages().get(3), entry.stages().get(4));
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
        entries.forEach(Entry::sense); // an unreadable program is refused here, not when it is first used
        if (profileId == null || profileId.isBlank() || entries.isEmpty()) {
            throw new IllegalArgumentException("Incomplete ability set");
        }
        return new StoredAbilities(profileId, entries);
    }
}
