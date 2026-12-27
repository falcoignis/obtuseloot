package obtuseloot.abilities;

import java.util.List;

public record AbilityTemplate(
        String id,
        String name,
        AbilityCategory category,
        AbilityFamily family,
        AbilityTrigger trigger,
        AbilityMechanic mechanic,
        String effectPattern,
        String evolutionVariant,
        String driftVariant,
        String awakeningVariant,
        String convergenceVariant,
        String memoryVariant,
        List<AbilityModifier> supportModifiers,
        AbilityMetadata metadata
) {
    /**
     * Templates are keys of the maps the choice of an item's abilities is scored in, looked up thousands of times for
     * each new item. The hash a record makes for itself walks every part of the template each time, down to its
     * modifiers and budgets (seen in a server's stall report). Two equal templates have the same id, so the id's
     * hash, which a string keeps, is enough. Which abilities an item is given does not change by it (the same 2,500
     * items were given the same abilities with either hash, 2026-12-27).
     */
    @Override public int hashCode() { return id.hashCode(); }
}
