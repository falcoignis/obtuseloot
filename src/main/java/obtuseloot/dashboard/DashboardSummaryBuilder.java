package obtuseloot.dashboard;

import java.util.Locale;
import java.util.stream.Collectors;

public class DashboardSummaryBuilder {
    public String build(DashboardMetrics metrics) {
        String sources = metrics.dataSources().stream()
                .map(source -> source.id() + "=" + source.sourceKind() + (source.authoritative() ? "(authoritative)" : "(context)"))
                .collect(Collectors.joining(", "));
        String health = metrics.endArtifacts() == null ? ", EcosystemHealth=not measured on a live server"
                : ", END=" + fmt(metrics.endArtifacts())
                + ", TNT=" + fmt(metrics.latestTnt())
                + ", NSER=" + fmt(metrics.latestNser())
                + ", PNNC=" + metrics.latestPnnc()
                + ", EcosystemStatus=" + (metrics.ecosystemStatus() == null ? "no data" : metrics.ecosystemStatus().name())
                + ", EcologyDiagnostic=" + (metrics.diagnosticState() == null ? "no data" : metrics.diagnosticState().name())
                + ", DiagnosticConfidence=" + fmt(metrics.diagnosticConfidence())
                + ", WarningFlags=" + metrics.diagnosticWarningFlags();
        return "Dominance=" + fmt(metrics.dominanceIndex())
                + ", BranchEntropy=" + fmt(metrics.branchEntropy())
                + ", TraitVariance=" + fmt(metrics.traitVariance())
                + ", LineageConcentration=" + fmt(metrics.lineageConcentration())
                + health
                + " | Data sources: " + sources;
    }

    private String fmt(Double value) {
        return value == null ? "no data" : String.format(Locale.ROOT, "%.4f", value);
    }
}
