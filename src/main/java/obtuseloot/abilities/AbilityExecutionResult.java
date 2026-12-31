package obtuseloot.abilities;

import java.util.UUID;

public record AbilityExecutionResult(
        String abilityId,
        AbilityMechanic mechanic,
        AbilityTrigger trigger,
        String artifactStorageKey,
        UUID holderId,
        AbilityExecutionStatus status,
        AbilityOutcomeType outcomeType,
        boolean meaningfulOutcome,
        String suppressionReason,
        String outputText,
        Double observedAmount,
        String observationKey,
        AbilityPerformanceMeasurement performance,
        java.util.List<String> subjects,
        obtuseloot.abilities.sense.Parts parts
) {
    public AbilityExecutionResult {
        subjects = java.util.List.copyOf(subjects); java.util.Objects.requireNonNull(parts);
        if (performance != null && (observedAmount == null || Double.compare(performance.benefit(), observedAmount) != 0))
            throw new IllegalArgumentException("Performance measurement must match the observed response");
    }
    public AbilityExecutionResult(String abilityId, AbilityMechanic mechanic, AbilityTrigger trigger,
                                  String artifactStorageKey, UUID holderId, AbilityExecutionStatus status,
                                  AbilityOutcomeType outcomeType, boolean meaningfulOutcome,
                                  String suppressionReason, String outputText, Double observedAmount, String observationKey) {
        this(abilityId, mechanic, trigger, artifactStorageKey, holderId, status, outcomeType,
                meaningfulOutcome, suppressionReason, outputText, observedAmount, observationKey, null, java.util.List.of(), obtuseloot.abilities.sense.Parts.NONE);
    }
    public AbilityExecutionResult(String abilityId, AbilityMechanic mechanic, AbilityTrigger trigger,
                                  String artifactStorageKey, UUID holderId, AbilityExecutionStatus status,
                                  AbilityOutcomeType outcomeType, boolean meaningfulOutcome,
                                  String suppressionReason, String outputText, Double observedAmount) {
        this(abilityId, mechanic, trigger, artifactStorageKey, holderId, status, outcomeType,
                meaningfulOutcome, suppressionReason, outputText, observedAmount, null);
    }

    public AbilityExecutionResult withObservationKey(String key) {
        return new AbilityExecutionResult(abilityId, mechanic, trigger, artifactStorageKey, holderId, status,
                outcomeType, meaningfulOutcome, suppressionReason, outputText, observedAmount, key, performance, subjects, parts);
    }
    public AbilityExecutionResult withPerformance(AbilityPerformanceMeasurement measurement) {
        return new AbilityExecutionResult(abilityId, mechanic, trigger, artifactStorageKey, holderId, status,
                outcomeType, meaningfulOutcome, suppressionReason, outputText, observedAmount, observationKey, measurement, subjects, parts);
    }
    /** What the holder was told about; empty when nothing was told. */
    public AbilityExecutionResult withSubjects(java.util.List<String> things) {
        return new AbilityExecutionResult(abilityId, mechanic, trigger, artifactStorageKey, holderId, status,
                outcomeType, meaningfulOutcome, suppressionReason, outputText, observedAmount, observationKey, performance, things, parts);
    }
    /** Which parts of an evolved ability stand behind it. */
    public AbilityExecutionResult withParts(obtuseloot.abilities.sense.Parts parts) {
        return new AbilityExecutionResult(abilityId, mechanic, trigger, artifactStorageKey, holderId, status,
                outcomeType, meaningfulOutcome, suppressionReason, outputText, observedAmount, observationKey, performance, subjects, parts);
    }
    public static AbilityExecutionResult observed(AbilityDefinition definition, AbilityEventContext context,
                                                  AbilityOutcomeType type, double amount, String reason, String text) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid observation amount");
        return new AbilityExecutionResult(definition.id(), definition.mechanic(), context.trigger(),
                context.artifact().getArtifactStorageKey(), context.artifact().getOwnerId(),
                amount > 0 ? AbilityExecutionStatus.SUCCESS : AbilityExecutionStatus.NO_OP,
                type, amount > 0, reason, text, amount);
    }
    /** Legacy/offline classification has no observation. A measured no-op has amount zero. */
    public AbilityExecutionResult(String abilityId, AbilityMechanic mechanic, AbilityTrigger trigger,
                                  String artifactStorageKey, UUID holderId, AbilityExecutionStatus status,
                                  AbilityOutcomeType outcomeType, boolean meaningfulOutcome,
                                  String suppressionReason, String outputText) {
        this(abilityId, mechanic, trigger, artifactStorageKey, holderId, status, outcomeType,
                meaningfulOutcome, suppressionReason, outputText, null);
    }
}
