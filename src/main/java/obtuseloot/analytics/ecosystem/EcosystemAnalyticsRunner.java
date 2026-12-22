package obtuseloot.analytics.ecosystem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class EcosystemAnalyticsRunner {
    private final AnalyticsJobOrchestrator jobOrchestrator;
    private final EcosystemAnalyticsOrchestrator analyticsOrchestrator;
    private final AnalysisJobPersistence persistence;

    public EcosystemAnalyticsRunner() {
        this(new AnalyticsJobOrchestrator(), new EcosystemAnalyticsOrchestrator(), new AnalysisJobPersistence());
    }

    public EcosystemAnalyticsRunner(AnalyticsJobOrchestrator jobOrchestrator,
                                    EcosystemAnalyticsOrchestrator analyticsOrchestrator,
                                    AnalysisJobPersistence persistence) {
        this.jobOrchestrator = jobOrchestrator;
        this.analyticsOrchestrator = analyticsOrchestrator;
        this.persistence = persistence;
    }

    public AnalyticsOutputBundle run(EcosystemAnalysisJob job) {
        long started = System.currentTimeMillis();
        Path outputDir = job.outputDirectory();
        Path runMetadataPath = null;
        try {
            AnalysisPipelineContext context = jobOrchestrator.prepare(job);
            EcosystemAnalyticsReport report = analyticsOrchestrator.analyze(
                    context.telemetryEvents(), context.selectedWindow(), context.rollupHistory());

            Path reportPath = outputDir.resolve(job.jobId() + "-analysis-report.txt");
            writeReport(reportPath, context, report);

            AnalysisJobRecord jobRecord = new AnalysisJobRecord(
                    job.jobId(),
                    job.datasetRoot() == null ? outputDir : job.datasetRoot(),
                    outputDir,
                    started,
                    job.bucketPolicy(),
                    context.scenarioMetadata().isEmpty() ? "offline" : "harness",
                    String.valueOf(obtuseloot.telemetry.TelemetryRollupSnapshot.CURRENT_VERSION),
                    context.scenarioMetadata());

            Path jobRecordPath = persistence.writeJobRecord(jobRecord);
            runMetadataPath = persistence.writeRunMetadata(outputDir, new AnalysisRunMetadata(
                    job.jobId(),
                    started,
                    System.currentTimeMillis(),
                    "SUCCESS",
                    jobRecord.sourceKind(),
                    job.bucketPolicy() == null ? "SCENARIO" : job.bucketPolicy().bucketType().name(),
                    context.rollupHistory().size(),
                    context.selectedWindow().size(),
                    context.telemetryEvents().size(),
                    null));

            Map<String, String> artifacts = new LinkedHashMap<>();
            artifacts.put("analysisReport", String.valueOf(reportPath));
            artifacts.put("jobRecord", String.valueOf(jobRecordPath));
            artifacts.put("runMetadata", String.valueOf(runMetadataPath));
            Path outputManifestPath = persistence.writeOutputManifest(outputDir, new JobOutputManifest(
                    job.jobId(),
                    Map.copyOf(artifacts),
                    report.longTermEvolutionReport().summary()));

            return new AnalyticsOutputBundle(job.jobId(), report, reportPath, jobRecordPath, runMetadataPath, outputManifestPath, context.scenarioMetadata());
        } catch (RuntimeException ex) {
            if (outputDir != null) {
                runMetadataPath = persistence.writeRunMetadata(outputDir, new AnalysisRunMetadata(
                        job.jobId(), started, System.currentTimeMillis(), "FAILED", "offline",
                        job.bucketPolicy() == null ? "SCENARIO" : job.bucketPolicy().bucketType().name(),
                        0, 0, 0, ex.getMessage()));
            }
            throw ex;
        }
    }

    private void writeReport(Path reportPath,
                             AnalysisPipelineContext context,
                             EcosystemAnalyticsReport report) {
        try {
            Files.createDirectories(reportPath.getParent());
            // Trends compare the first and last snapshot; one snapshot shows neither an anomaly nor its absence.
            boolean comparable = context.selectedWindow().size() >= 2;
            String text = "job=" + context.job().jobId() + "\n"
                    + "rollups_loaded=" + context.rollupHistory().size() + "\n"
                    + "window_size=" + context.selectedWindow().size() + "\n"
                    + "telemetry_events=" + context.telemetryEvents().size() + "\n"
                    + "runaway_lineages=" + (comparable ? report.anomalyReport().runawayLineages() : "not enough snapshots") + "\n"
                    + "niche_collapse=" + (comparable ? report.anomalyReport().nicheCollapse() : "not enough snapshots") + "\n"
                    + "severity=" + (comparable ? String.format(Locale.ROOT, "%.3f", report.anomalyReport().anomalySeverityScore()) : "not enough snapshots") + "\n"
                    + "branch_survival_half_life=" + String.format(Locale.ROOT, "%.3f", report.branchSurvivalHalfLifeReport().branchSurvivalHalfLife()) + "\n"
                    + "cohorts_measured=" + report.branchSurvivalHalfLifeReport().cohortsMeasured() + "\n"
                    + "branch_survival_half_life_censored=" + report.branchSurvivalHalfLifeReport().censoredCohorts() + "\n"
                    + "estimate_status=" + report.branchSurvivalHalfLifeReport().estimateStatus() + "\n"
                    + "branch_survival_half_life_censored_or_complete=" + report.branchSurvivalHalfLifeReport().estimateStatus() + "\n"
                    + "long_term_summary=" + report.longTermEvolutionReport().summary() + "\n";
            Files.writeString(reportPath, text, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist analytics report", ex);
        }
    }

}
