package obtuseloot.dashboard;

import obtuseloot.analytics.EcosystemStatus;
import obtuseloot.analytics.EcologyDiagnosticState;

import java.util.List;

/**
 * What the dashboard shows. A null value was not measured: the report counted no items, or only a finished offline
 * simulation measures the value.
 */
public record DashboardMetrics(
        Double dominanceIndex,
        Double branchEntropy,
        Double lineageConcentration,
        Double traitVariance,
        Double endArtifacts,
        Double endSpecies,
        Double latestTnt,
        Double latestNser,
        Integer latestPnnc,
        List<Double> endTrend,
        List<Double> tntTrend,
        List<Double> nserTrend,
        List<Integer> pnncTrend,
        String nserInterpretation,
        EcosystemStatus ecosystemStatus,
        EcologyDiagnosticState diagnosticState,
        Double diagnosticConfidence,
        List<String> diagnosticWarningFlags,
        Boolean ecologicalMemoryActive,
        Double dominantAttractorDuration,
        Double memoryPressureMagnitude,
        java.util.List<DashboardDataSourceDescriptor> dataSources
) {
}
