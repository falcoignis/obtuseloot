package obtuseloot.lineage;

import obtuseloot.evolution.SavedState;

import java.util.LinkedHashMap;
import java.util.Map;

public class LineageBranchProfile {
    private final String branchId;
    private final String parentLineageId;
    private final EvolutionaryBiasGenome biasGenome;
    private int stabilizationCount;
    private int ageWindows;
    private int windowsSinceLastContribution;
    private double lastSurvivalScore;
    private double lastMaintenanceCost;
    private double lastCrowdingPenalty;
    private double lastStagnationPenalty;
    private BranchLifecycleState lifecycleState = BranchLifecycleState.STABLE;
    private int persistentWeakWindows;
    private int persistentRecoveryWindows;
    private int collapseGraceRemaining;
    private String lastCollapseReason = "na";

    public LineageBranchProfile(String branchId, String parentLineageId, EvolutionaryBiasGenome biasGenome) {
        this.branchId = branchId;
        this.parentLineageId = parentLineageId;
        this.biasGenome = biasGenome;
    }

    public String branchId() {
        return branchId;
    }

    public String parentLineageId() {
        return parentLineageId;
    }

    public EvolutionaryBiasGenome biasGenome() {
        return biasGenome;
    }

    public int stabilizationCount() {
        return stabilizationCount;
    }

    public int ageWindows() { return ageWindows; }
    public int windowsSinceLastContribution() { return windowsSinceLastContribution; }
    public double lastSurvivalScore() { return lastSurvivalScore; }
    public double lastMaintenanceCost() { return lastMaintenanceCost; }
    public double lastCrowdingPenalty() { return lastCrowdingPenalty; }
    public double lastStagnationPenalty() { return lastStagnationPenalty; }
    public BranchLifecycleState lifecycleState() { return lifecycleState; }
    public int persistentWeakWindows() { return persistentWeakWindows; }
    public int persistentRecoveryWindows() { return persistentRecoveryWindows; }
    public int collapseGraceRemaining() { return collapseGraceRemaining; }
    public String lastCollapseReason() { return lastCollapseReason; }

    public void registerMember() {
        stabilizationCount++;
        windowsSinceLastContribution = 0;
    }

    public void advanceWindow(boolean contributedInWindow) {
        ageWindows++;
        if (!contributedInWindow) {
            windowsSinceLastContribution++;
        } else {
            windowsSinceLastContribution = 0;
        }
    }

    public void applySurvivalSignals(double survivalScore,
                                     double maintenanceCost,
                                     double crowdingPenalty,
                                     double stagnationPenalty) {
        this.lastSurvivalScore = survivalScore;
        this.lastMaintenanceCost = maintenanceCost;
        this.lastCrowdingPenalty = crowdingPenalty;
        this.lastStagnationPenalty = stagnationPenalty;
    }

    public void setLifecycleState(BranchLifecycleState lifecycleState) {
        this.lifecycleState = lifecycleState;
    }

    public void setPersistentWeakWindows(int persistentWeakWindows) {
        this.persistentWeakWindows = persistentWeakWindows;
    }

    public void setPersistentRecoveryWindows(int persistentRecoveryWindows) {
        this.persistentRecoveryWindows = persistentRecoveryWindows;
    }

    public void setCollapseGraceRemaining(int collapseGraceRemaining) {
        this.collapseGraceRemaining = collapseGraceRemaining;
    }

    public void setLastCollapseReason(String lastCollapseReason) {
        this.lastCollapseReason = lastCollapseReason == null || lastCollapseReason.isBlank() ? "na" : lastCollapseReason;
    }

    public void resetStagnation() {
        windowsSinceLastContribution = 0;
    }

    Map<String, Object> toSaved() {
        Map<String, Object> saved = new LinkedHashMap<>();
        saved.put("id", branchId);
        saved.put("bias", biasGenome.toSaved());
        saved.put("stabilizations", stabilizationCount);
        saved.put("age-windows", ageWindows);
        saved.put("windows-since-contribution", windowsSinceLastContribution);
        saved.put("survival-score", lastSurvivalScore);
        saved.put("maintenance-cost", lastMaintenanceCost);
        saved.put("crowding-penalty", lastCrowdingPenalty);
        saved.put("stagnation-penalty", lastStagnationPenalty);
        saved.put("state", lifecycleState.name());
        saved.put("weak-windows", persistentWeakWindows);
        saved.put("recovery-windows", persistentRecoveryWindows);
        saved.put("collapse-grace", collapseGraceRemaining);
        saved.put("collapse-reason", lastCollapseReason);
        return saved;
    }

    static LineageBranchProfile fromSaved(String lineageId, Map<?, ?> saved) {
        LineageBranchProfile branch = new LineageBranchProfile(SavedState.text(saved, "id"), lineageId,
                EvolutionaryBiasGenome.fromSaved(SavedState.map(saved, "bias")));
        branch.stabilizationCount = SavedState.count(saved, "stabilizations");
        branch.ageWindows = SavedState.count(saved, "age-windows");
        branch.windowsSinceLastContribution = SavedState.count(saved, "windows-since-contribution");
        branch.applySurvivalSignals(SavedState.number(saved, "survival-score"), SavedState.number(saved, "maintenance-cost"),
                SavedState.number(saved, "crowding-penalty"), SavedState.number(saved, "stagnation-penalty"));
        branch.lifecycleState = BranchLifecycleState.valueOf(SavedState.text(saved, "state"));
        branch.persistentWeakWindows = SavedState.count(saved, "weak-windows");
        branch.persistentRecoveryWindows = SavedState.count(saved, "recovery-windows");
        branch.collapseGraceRemaining = SavedState.count(saved, "collapse-grace");
        branch.lastCollapseReason = SavedState.text(saved, "collapse-reason");
        return branch;
    }
}
