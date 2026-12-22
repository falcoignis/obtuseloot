package obtuseloot.analytics.ecosystem;

import obtuseloot.telemetry.TelemetryRollupSnapshot;
import obtuseloot.telemetry.EcosystemTelemetryEvent;

import java.util.List;

public class EcosystemAnalyticsOrchestrator {
    private final EcosystemTrendAnalyzer trendAnalyzer;
    private final LineageSuccessAnalyzer lineageSuccessAnalyzer;
    private final EcosystemAnomalyDetector anomalyDetector;
    private final LongTermEvolutionAnalyzer longTermEvolutionAnalyzer;
    private final BranchSurvivalHalfLifeAnalyzer branchSurvivalHalfLifeAnalyzer;

    public EcosystemAnalyticsOrchestrator() {
        this(new EcosystemTrendAnalyzer(), new LineageSuccessAnalyzer(), new EcosystemAnomalyDetector(),
                new LongTermEvolutionAnalyzer(), new BranchSurvivalHalfLifeAnalyzer());
    }

    public EcosystemAnalyticsOrchestrator(EcosystemTrendAnalyzer trendAnalyzer,
                                          LineageSuccessAnalyzer lineageSuccessAnalyzer,
                                          EcosystemAnomalyDetector anomalyDetector,
                                          LongTermEvolutionAnalyzer longTermEvolutionAnalyzer,
                                          BranchSurvivalHalfLifeAnalyzer branchSurvivalHalfLifeAnalyzer) {
        this.trendAnalyzer = trendAnalyzer;
        this.lineageSuccessAnalyzer = lineageSuccessAnalyzer;
        this.anomalyDetector = anomalyDetector;
        this.longTermEvolutionAnalyzer = longTermEvolutionAnalyzer;
        this.branchSurvivalHalfLifeAnalyzer = branchSurvivalHalfLifeAnalyzer;
    }

    public EcosystemAnalyticsReport analyze(List<TelemetryRollupSnapshot> rollupHistory) {
        return analyze(List.of(), rollupHistory, rollupHistory);
    }

    public EcosystemAnalyticsReport analyze(List<EcosystemTelemetryEvent> telemetryEvents,
                                            List<TelemetryRollupSnapshot> analysisWindow,
                                            List<TelemetryRollupSnapshot> fullHistory) {
        NicheEvolutionReport nicheReport = trendAnalyzer.analyze(analysisWindow);
        LineageSuccessReport lineageReport = lineageSuccessAnalyzer.analyze(
                analysisWindow.stream().map(TelemetryRollupSnapshot::ecosystemSnapshot).toList());
        EcosystemAnomalyReport anomaly = anomalyDetector.detect(nicheReport, lineageReport, fullHistory);
        LongTermEvolutionReport longTerm = longTermEvolutionAnalyzer.analyze(fullHistory,
                HistoricalBucketPolicy.rollingSnapshots(Math.max(1, analysisWindow.size())));
        BranchSurvivalHalfLifeReport halfLife = branchSurvivalHalfLifeAnalyzer.analyze(telemetryEvents, fullHistory);

        return new EcosystemAnalyticsReport(nicheReport, lineageReport, anomaly, longTerm, halfLife);
    }

    public EcosystemAnalyticsReport analyze(List<TelemetryRollupSnapshot> analysisWindow,
                                            List<TelemetryRollupSnapshot> fullHistory) {
        return analyze(List.of(), analysisWindow, fullHistory);
    }
}
