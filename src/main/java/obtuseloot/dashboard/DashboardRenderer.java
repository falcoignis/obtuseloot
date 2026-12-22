package obtuseloot.dashboard;

import obtuseloot.analytics.EcologyDiagnosticState;
import obtuseloot.analytics.EcosystemStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public class DashboardRenderer {
    private static final String NOT_MEASURED =
            "Not measured on a live server. Only a finished offline simulation writes these values.";

    public Path render(Path output, Map<String, Object> data, String summary) throws IOException {
        Files.createDirectories(output.getParent());

        DashboardMetrics metrics = (DashboardMetrics) data.get("metrics");
        String html = htmlTemplate().formatted(
                summary,
                fmt(metrics.dominanceIndex(), "No data"),
                fmt(metrics.branchEntropy(), "No data"),
                fmt(metrics.traitVariance(), "No data"),
                fmt(metrics.lineageConcentration(), "No data"),
                fmt(metrics.endArtifacts(), "Not measured"),
                fmt(metrics.latestTnt(), "Not measured"),
                fmt(metrics.latestNser(), "Not measured"),
                metrics.latestPnnc() == null ? "Not measured" : metrics.latestPnnc().toString(),
                statusBadgeForDiagnostic(metrics.diagnosticState()),
                statusBadge(metrics.ecosystemStatus()),
                renderMap((Map<String, Integer>) data.get("rank")),
                data.get("heatmapImage"),
                renderMap((Map<String, Integer>) data.get("traits")),
                renderMap((Map<String, Integer>) data.get("lineages")),
                renderSpeciesNiche((Map<String, Object>) data.get("speciesNicheMetrics")),
                renderCoEvolution((Map<String, Object>) data.get("coEvolutionMetrics")),
                renderEcosystemHealth(metrics),
                renderEcologyDiagnostic(metrics)
        );

        Files.writeString(output, html);
        return output;
    }

    private String htmlTemplate() {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset=\"UTF-8\">
                  <title>ObtuseLoot Ecosystem Dashboard</title>
                  <style>
                    body{font-family:Arial;background:#0f1524;color:#eaf0ff;margin:20px}
                    .grid{display:grid;grid-template-columns:repeat(2,minmax(360px,1fr));gap:14px}
                    .panel{background:#1a243b;border-radius:10px;padding:12px}
                    .strip{display:grid;grid-template-columns:repeat(auto-fit,minmax(250px,1fr));gap:8px;margin-bottom:14px}
                    .metric{background:#25304d;padding:10px;border-radius:8px}
                    .small{color:#9bb1de;font-size:12px}
                    pre{white-space:pre-wrap}
                    .badge{display:inline-block;margin-top:2px;padding:2px 8px;border-radius:999px;font-weight:bold;font-size:13px}
                    .green{background:#1d7f49;color:#d7ffe7}
                    .yellow{background:#957500;color:#fff6cc}
                    .red{background:#962c2c;color:#ffd7d7}
                  </style>
                </head>
                <body>
                  <h1>ObtuseLoot Ecosystem Dashboard</h1>
                  <p class=\"small\">%s</p>
                  <div class=\"strip\">
                    <div class=\"metric\"><div class=\"small\">Dominance Index</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Branch Entropy</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Trait Variance</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Lineage Concentration</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Effective Niches (END)</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Temporal Niche Turnover (TNT)</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Novel Strategy Emergence Rate (NSER)</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Persistent Novel Niches (PNNC)</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Diagnostic Status Light</div><b>%s</b></div>
                    <div class=\"metric\"><div class=\"small\">Ecosystem Status</div><b>%s</b></div>
                  </div>
                  <div class=\"grid\">
                    <div class=\"panel\"><h3>Ability Families, Most Common First</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Trait Interaction Heatmap</h3><img src=\"%s\" style=\"max-width:100%%\"></div>
                    <div class=\"panel\"><h3>Ability Triggers and Mechanics</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Items per Lineage</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Species & Niche Health</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Co-Evolution Context</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Ecosystem Health Gauge</h3><pre>%s</pre></div>
                    <div class=\"panel\"><h3>Ecology Diagnostic (END+TNT+NSER+PNNC)</h3><pre>%s</pre></div>
                  </div>
                </body>
                </html>
                """;
    }

    private String renderMap(Map<String, Integer> data) {
        if (data.isEmpty()) {
            return "No data";
        }
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, Integer> entry : data.entrySet()) {
            builder.append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
        return builder.toString();
    }

    private String fmt(Double value, String missing) {
        return value == null ? missing : String.format(Locale.ROOT, "%.4f", value);
    }

    private String renderSpeciesNiche(Map<String, Object> speciesNicheMetrics) {
        if (speciesNicheMetrics == null || speciesNicheMetrics.isEmpty()) {
            return NOT_MEASURED;
        }
        return "activeSpecies=" + speciesNicheMetrics.getOrDefault("activeSpecies", 0)
                + "\ndominantSpeciesShare=" + speciesNicheMetrics.getOrDefault("dominantSpeciesShare", 0)
                + "\nnicheCount=" + speciesNicheMetrics.getOrDefault("nicheCount", 0)
                + "\nspeciesPerNiche=" + speciesNicheMetrics.getOrDefault("speciesPerNiche", Map.of())
                + "\nnicheTurnover=" + speciesNicheMetrics.getOrDefault("nicheTurnover", 0)
                + "\ndominantNicheShare=" + speciesNicheMetrics.getOrDefault("dominantNicheShare", 0)
                + "\novercrowdedNicheCount=" + speciesNicheMetrics.getOrDefault("overcrowdedNicheCount", 0)
                + "\nfitnessSharingActive=" + speciesNicheMetrics.getOrDefault("fitnessSharingActive", false)
                + "\nfitnessSharingMode=" + speciesNicheMetrics.getOrDefault("fitnessSharingMode", "niche")
                + "\naverageSharingLoad=" + speciesNicheMetrics.getOrDefault("averageSharingLoad", 1.0D)
                + "\nadaptiveNicheCapacityEnabled=" + speciesNicheMetrics.getOrDefault("adaptiveNicheCapacityEnabled", false)
                + "\nadaptiveNicheCapacityAverage=" + speciesNicheMetrics.getOrDefault("adaptiveNicheCapacityAverage", 0.0D)
                + "\nroleBasedRepulsionEnabled=" + speciesNicheMetrics.getOrDefault("roleBasedRepulsionEnabled", false)
                + "\nroleRepulsionBeta=" + speciesNicheMetrics.getOrDefault("roleRepulsionBeta", 0.0D)
                + "\nnicheSeparationMode=" + speciesNicheMetrics.getOrDefault("nicheSeparationMode", "trait-behavior-driven");
    }

    private String renderCoEvolution(Map<String, Object> coEvolutionMetrics) {
        if (coEvolutionMetrics == null || coEvolutionMetrics.isEmpty()) {
            return NOT_MEASURED;
        }
        return "averageCompetitionPressure=" + coEvolutionMetrics.getOrDefault("averageCompetitionPressure", 0)
                + "\naverageSupportPressure=" + coEvolutionMetrics.getOrDefault("averageSupportPressure", 0)
                + "\nnicheMigrationPressure=" + coEvolutionMetrics.getOrDefault("nicheMigrationPressure", 0)
                + "\ncompetitivePairings=" + coEvolutionMetrics.getOrDefault("competitivePairings", java.util.List.of())
                + "\nsupportivePairings=" + coEvolutionMetrics.getOrDefault("supportivePairings", java.util.List.of());
    }

    private String renderEcosystemHealth(DashboardMetrics metrics) {
        if (metrics.endArtifacts() == null) {
            return NOT_MEASURED;
        }
        return "END_artifacts=" + fmt(metrics.endArtifacts(), "N/A")
                + "\nEND_species=" + fmt(metrics.endSpecies(), "N/A")
                + "\nTNT_latest=" + fmt(metrics.latestTnt(), "N/A")
                + "\nNSER_latest=" + fmt(metrics.latestNser(), "N/A")
                + "\nPNNC_latest=" + metrics.latestPnnc()
                + "\nEND_trend=" + metrics.endTrend()
                + "\nTNT_trend=" + metrics.tntTrend()
                + "\nNSER_trend=" + metrics.nserTrend()
                + "\nPNNC_trend=" + metrics.pnncTrend()
                + "\nNSER_note=" + metrics.nserInterpretation()
                + "\nstatus=" + (metrics.ecosystemStatus() == null ? "N/A" : metrics.ecosystemStatus());
    }

    private String renderEcologyDiagnostic(DashboardMetrics metrics) {
        if (metrics.diagnosticState() == null) {
            return NOT_MEASURED;
        }
        String memory = metrics.ecologicalMemoryActive() == null ? "N/A" : metrics.ecologicalMemoryActive() ? "active" : "inactive";
        return "state=" + metrics.diagnosticState()
                + "\nconfidence=" + fmt(metrics.diagnosticConfidence(), "N/A")
                + "\nwarningFlags=" + metrics.diagnosticWarningFlags()
                + "\nEND=" + fmt(metrics.endArtifacts(), "N/A")
                + "\nTNT=" + fmt(metrics.latestTnt(), "N/A")
                + "\nNSER=" + fmt(metrics.latestNser(), "N/A")
                + "\nPNNC=" + metrics.latestPnnc()
                + "\nEcologicalMemory=" + memory
                + "\nAttractorDuration=" + fmt(metrics.dominantAttractorDuration(), "N/A")
                + "\nMemoryPressure=" + fmt(metrics.memoryPressureMagnitude(), "N/A");
    }

    private String statusBadge(EcosystemStatus status) {
        if (status == null) {
            return "Not measured";
        }
        String colorClass = switch (status) {
            case HEALTHY_ECOSYSTEM -> "green";
            case EARLY_DIVERGENCE, TURBULENT, STAGNANT -> "yellow";
            case COLLAPSED, FRAGMENTED -> "red";
        };
        return "<span class=\"badge " + colorClass + "\">" + status.name() + "</span>";
    }

    private String statusBadgeForDiagnostic(EcologyDiagnosticState state) {
        if (state == null) {
            return "Not measured";
        }
        String colorClass = switch (state) {
            case HEALTHY_MULTI_ATTRACTOR, EMERGENT_ECOLOGY -> "green";
            case FALSE_DIVERGENCE, TURBULENT_THRASH -> "yellow";
            case COLLAPSED_MONOCULTURE, STAGNANT_ATTRACTOR -> "red";
        };
        return "<span class=\"badge " + colorClass + "\">" + state.name() + "</span>";
    }
}
