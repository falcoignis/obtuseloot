package obtuseloot.abilities;

/** A catalog-owned effect. Timing and feedback depend on its observation, never its ID. */
@FunctionalInterface
public interface LiveAbilityEffect {
    default boolean enabledForSelection() { return true; }
    /** Triggers it can answer besides the catalog entry's own. */
    default java.util.Set<AbilityTrigger> otherTriggers() { return java.util.Set.of(); }
    /**
     * Whether the ability changes the event that sets it off: takes damage off a blow, refuses an effect, keeps soil from
     * being trampled, turns what a block drops into something else. Such an ability has to act while the event can still
     * be changed. Every other one acts once it is settled that the event happens, so that nothing is done to the world
     * on account of a blow or a broken block that a guard then refuses.
     */
    default boolean amends() { return false; }
    /** Input applicability is checked before an attempt or budget is recorded. */
    default boolean applicable(AbilityEventContext context) { return true; }
    /** Whether something that happens on this occasion matters to the ability although it does not answer it. */
    default boolean watches(AbilityDefinition definition, AbilityTrigger occasion) { return false; }
    /** Such an occasion came about for the holder of an item that has the ability on. */
    default void watched(AbilityDefinition definition, AbilityEventContext context, org.bukkit.entity.Player player) { }
    /** The charges the ability holds of its own, as {@code Name 1/2}, or null when it holds none. Changes nothing. */
    default String heldCharges(AbilityDefinition definition, obtuseloot.artifacts.Artifact item, org.bukkit.entity.Player player) { return null; }
    /** The holder left the server; anything remembered about what they were told can go. */
    default void forget(java.util.UUID holder) { }
    default AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context, int stage,
                                            AbilityPerformance performance) {
        return execute(definition, context, stage);
    }
    AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context, int stage);
}
