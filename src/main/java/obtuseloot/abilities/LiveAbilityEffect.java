package obtuseloot.abilities;

/** A catalog-owned effect. Timing and feedback depend on its observation, never its ID. */
@FunctionalInterface
public interface LiveAbilityEffect {
    default boolean enabledForSelection() { return true; }
    /** Input applicability is checked before an attempt or budget is recorded. */
    default boolean applicable(AbilityEventContext context) { return true; }
    /** The holder left the server; anything remembered about what they were told can go. */
    default void forget(java.util.UUID holder) { }
    default AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context, int stage,
                                            AbilityPerformance performance) {
        return execute(definition, context, stage);
    }
    AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context, int stage);
}
