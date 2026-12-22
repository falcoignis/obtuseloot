package obtuseloot.abilities;

import java.util.List;

public record AbilityDefinition(
        String id,
        String name,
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
        List<AbilityEffect> effects,
        AbilityMetadata metadata,
        String stage1,
        String stage2,
        String stage3,
        String stage4,
        String stage5
) {
    /** The catalog entry this ability belongs to. A sense's id also names its program, as one item can hold several. */
    public String catalogId() { return catalogId(id); }
    public static String catalogId(String id) {
        int program = id.indexOf('#');
        return program < 0 ? id : id.substring(0, program);
    }

    /** The inherited program of a sense, or null for every other ability. */
    public obtuseloot.abilities.sense.Sense sense() {
        return id.indexOf('#') < 0 ? null : obtuseloot.abilities.sense.Sense.parse(effectPattern);
    }

    public String stageDescription(int stage) {
        return switch (Math.max(1, Math.min(5, stage))) {
            case 1 -> stage1;
            case 2 -> stage2;
            case 3 -> stage3;
            case 4 -> stage4;
            default -> stage5;
        };
    }
}
