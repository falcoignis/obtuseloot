package obtuseloot.abilities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class EventAbilityDispatcher {
    private final AbilityExecutor executor;
    private final TriggerBudgetResolver budgetResolver = new TriggerBudgetResolver();

    public EventAbilityDispatcher() { this(new AbilityRegistry()); }

    public EventAbilityDispatcher(AbilityRegistry registry) { executor = new AbilityExecutor(registry); }

    public AbilityDispatchResult dispatchIndexed(AbilityEventContext context,
                                                 List<ArtifactTriggerBinding> bindings,
                                                 ItemAbilityManager manager) {
        return dispatch(context, bindings.stream().map(ArtifactTriggerBinding::definition).toList(), manager);
    }

    public AbilityDispatchResult dispatchFullScan(AbilityEventContext context,
                                                  AbilityProfile profile,
                                                  ItemAbilityManager manager) {
        return dispatch(context, profile.abilities().stream().filter(def -> def.trigger() == context.trigger()).toList(), manager);
    }

    /**
     * An item's abilities share one recovery, so the first to act holds the others back. The one used longest ago
     * therefore goes first; in a fixed order the first would block the rest for good.
     */
    private AbilityDispatchResult dispatch(AbilityEventContext context, List<AbilityDefinition> answering, ItemAbilityManager manager) {
        List<AbilityDefinition> turns = new ArrayList<>(answering);
        turns.sort(Comparator.comparingLong(def -> context.artifact().abilityReadyAt(def.id())));
        List<AbilityExecutionResult> executions = new ArrayList<>(turns.size());
        int stage = ArtifactEvolutionStage.resolveStage(context.artifact());
        for (AbilityDefinition def : turns) {
            if (!executor.eligible(def, context)) continue;
            manager.recordExecution(attempted(def, context));
            AbilityExecutionResult result = executeWithBudget(def, context, stage, manager);
            executions.add(result);
            manager.recordExecution(result);
        }
        return new AbilityDispatchResult(context, List.copyOf(executions));
    }

    private AbilityExecutionResult attempted(AbilityDefinition definition,
                                             AbilityEventContext context) {
        return new AbilityExecutionResult(
                definition.id(),
                definition.mechanic(),
                context.trigger(),
                context.artifact().getArtifactStorageKey(),
                context.artifact().getOwnerId(),
                AbilityExecutionStatus.ATTEMPTED,
                AbilityOutcomeType.FLAVOR_ONLY,
                false,
                null,
                null
        );
    }

    private AbilityExecutionResult executeWithBudget(AbilityDefinition definition,
                                                     AbilityEventContext context,
                                                     int stage,
                                                     ItemAbilityManager manager) {
        // Every harvest is another crop that was really broken and costs its own seed: refusing one leaves a bare spot.
        if (context.trigger() == AbilityTrigger.ON_BLOCK_HARVEST || context.trigger().reaction()) return executor.execute(definition, context, stage);
        TriggerBudgetProfile profile = budgetResolver.resolve(definition, context);
        TriggerBudgetDecision precheck = manager.triggerBudgetManager().preCheck(context, definition, profile);
        if (!precheck.allowed()) {
            return suppressed(definition, context, precheck.suppressionReason());
        }

        TriggerBudgetDecision activation = manager.triggerBudgetManager().consumeActivation(context, definition, profile);
        if (!activation.allowed()) {
            return suppressed(definition, context, activation.suppressionReason());
        }
        return executor.execute(definition, context, stage);
    }

    private AbilityExecutionResult suppressed(AbilityDefinition definition,
                                              AbilityEventContext context,
                                              TriggerSuppressionReason reason) {
        String suppression = reason == null ? "trigger-budget-unknown" : "trigger-budget-" + reason.name().toLowerCase(java.util.Locale.ROOT);
        return new AbilityExecutionResult(
                definition.id(),
                definition.mechanic(),
                context.trigger(),
                context.artifact().getArtifactStorageKey(),
                context.artifact().getOwnerId(),
                AbilityExecutionStatus.SUPPRESSED,
                AbilityOutcomeType.FLAVOR_ONLY,
                false,
                suppression,
                null
        );
    }
}
