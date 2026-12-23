package obtuseloot.abilities;

import obtuseloot.abilities.sense.Sense;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    public Sense sense() { return id.indexOf('#') < 0 ? null : PROGRAMS.computeIfAbsent(effectPattern, Sense::parse); }
    /** Read again and again while playing, and the same text always means the same program. */
    private static final Map<String, Sense> PROGRAMS = Collections.synchronizedMap(new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Sense> eldest) { return size() > 4096; }
    });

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
