package obtuseloot.abilities;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

public record AbilityMetadata(
        Set<String> utilityDomains,
        Set<String> triggerClasses,
        Set<String> affinities,
        double discoveryValue,
        double explorationValue,
        double informationValue,
        double ritualValue,
        double socialValue,
        double worldUtilityValue,
        TriggerBudgetProfile triggerBudgetProfile
) {
    /** Tags are read out in order (telemetry, scores that add up), and Set.of orders them differently in every JVM. */
    public AbilityMetadata {
        utilityDomains = inOrder(utilityDomains);
        triggerClasses = inOrder(triggerClasses);
        affinities = inOrder(affinities);
    }

    private static Set<String> inOrder(Set<String> tags) {
        return Collections.unmodifiableSet(new TreeSet<>(tags));
    }

    public AbilityMetadata(Set<String> utilityDomains,
                           Set<String> triggerClasses,
                           Set<String> affinities,
                           double discoveryValue,
                           double explorationValue,
                           double informationValue,
                           double ritualValue,
                           double socialValue,
                           double worldUtilityValue) {
        this(utilityDomains, triggerClasses, affinities, discoveryValue, explorationValue, informationValue, ritualValue, socialValue, worldUtilityValue, null);
    }

    public static AbilityMetadata of(Set<String> utilityDomains,
                                     Set<String> triggerClasses,
                                     Set<String> affinities,
                                     double discoveryValue,
                                     double explorationValue,
                                     double informationValue,
                                     double ritualValue,
                                     double socialValue,
                                     double worldUtilityValue) {
        return new AbilityMetadata(utilityDomains, triggerClasses, affinities,
                discoveryValue, explorationValue, informationValue, ritualValue, socialValue, worldUtilityValue, null);
    }

    public static AbilityMetadata of(Set<String> utilityDomains,
                                     Set<String> triggerClasses,
                                     Set<String> affinities,
                                     double discoveryValue,
                                     double explorationValue,
                                     double informationValue,
                                     double ritualValue,
                                     double socialValue,
                                     double worldUtilityValue,
                                     TriggerBudgetProfile triggerBudgetProfile) {
        return new AbilityMetadata(utilityDomains, triggerClasses, affinities,
                discoveryValue, explorationValue, informationValue, ritualValue, socialValue, worldUtilityValue, triggerBudgetProfile);
    }

    public boolean hasAffinity(String affinity) {
        return affinities.contains(affinity);
    }

    public double triggerEfficiency() {
        double utility = discoveryValue + explorationValue + informationValue + ritualValue + socialValue + worldUtilityValue;
        double cost = triggerBudgetProfile == null ? 1.0D : Math.max(0.1D, triggerBudgetProfile.triggerCost() + triggerBudgetProfile.evaluationCost());
        return utility / cost;
    }

    public double utilityPotential() {
        return (discoveryValue * 0.18D)
                + (explorationValue * 0.17D)
                + (informationValue * 0.17D)
                + (ritualValue * 0.15D)
                + (socialValue * 0.15D)
                + (worldUtilityValue * 0.18D);
    }

    public double ecologicalYieldScore() {
        double utilityPotential = utilityPotential();
        double efficiency = triggerEfficiency();
        return (utilityPotential * 0.72D) + (Math.min(1.6D, efficiency) * 0.28D);
    }
}
