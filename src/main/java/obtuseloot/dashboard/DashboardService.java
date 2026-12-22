package obtuseloot.dashboard;

import obtuseloot.analytics.EcosystemStatus;
import obtuseloot.analytics.EcologyDiagnosticState;
import obtuseloot.analytics.RankAbundanceAnalyzer;
import obtuseloot.analytics.RankAbundanceAnalyzer.RankAbundanceResult;
import obtuseloot.bootstrap.PluginPathLayout;

import java.io.IOException;
import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DashboardService {
    private static final Pattern SECTION_PATTERN_TEMPLATE = Pattern.compile("\"%s\"\\s*:\\s*\\{([^}]*)}", Pattern.DOTALL);
    private static final Pattern ENTRY_PATTERN = Pattern.compile("\"([^\"]+)\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");

    private final RankAbundanceAnalyzer analyzer = new RankAbundanceAnalyzer();
    private final EcosystemDashboard ecosystemDashboard = new EcosystemDashboard();
    private final PluginPathLayout paths;

    public DashboardService(Path analyticsRoot) {
        this(PluginPathLayout.forAnalyticsRoot(analyticsRoot));
    }

    public DashboardService(PluginPathLayout paths) {
        this.paths = paths;
    }

    public Path dashboardRoot() {
        return paths.dashboardRoot();
    }

    public Path dashboardFile() {
        return dashboardRoot().resolve("ecosystem-dashboard.html");
    }

    public DashboardMetrics calculateMetrics() throws IOException {
        String content = Files.readString(paths.ecosystemBalanceDataPath());

        Map<String, Integer> ecosystemMap = parseIntegerMap(content, "familyDistribution");
        Map<String, Integer> branchMap = parseIntegerMap(content, "branchDistribution");
        Map<String, Integer> triggerMap = parseIntegerMap(content, "triggerDiversity");
        Map<String, Integer> mechanicMap = parseIntegerMap(content, "mechanicDiversity");

        Map<String, Integer> lineageMap = parseIntegerMap(content, "lineageDistribution");
        Map<String, Integer> traitMap = mergeTraits(triggerMap, mechanicMap);

        RankAbundanceResult ecosystem = analyzer.analyze(ecosystemMap);
        RankAbundanceResult lineage = analyzer.analyze(lineageMap);
        RankAbundanceResult branch = analyzer.analyze(branchMap);
        RankAbundanceResult trait = analyzer.analyze(traitMap);

        EcosystemGaugeData gaugeData = loadEcosystemGaugeData();
        EcologicalMemoryData ecologicalMemory = loadEcologicalMemoryData();

        return new DashboardMetrics(
                counted(ecosystem, ecosystem.dominanceRatio()),
                counted(branch, branch.entropy()),
                counted(lineage, lineage.concentration()),
                counted(trait, trait.variance()),
                gaugeData.endArtifacts(),
                gaugeData.endSpecies(),
                gaugeData.latestTnt(),
                gaugeData.latestNser(),
                gaugeData.latestPnnc(),
                gaugeData.endTrend(),
                gaugeData.tntTrend(),
                gaugeData.nserTrend(),
                gaugeData.pnncTrend(),
                gaugeData.nserInterpretation(),
                gaugeData.status(),
                gaugeData.diagnosticState(),
                gaugeData.diagnosticConfidence(),
                gaugeData.warningFlags(),
                ecologicalMemory.active(),
                ecologicalMemory.attractorDuration(),
                ecologicalMemory.memoryPressure(),
                buildDataSourceDescriptors());
    }

    public Path regenerateDashboard() throws IOException {
        DashboardMetrics metrics = calculateMetrics();
        Path output = ecosystemDashboard.generate(paths.analyticsRoot(), metrics, dashboardFile(),
                "../visualizations/trait-interaction-heatmap.png");
        writeGenerationMetadata(new ReportGenerationMetadata(Instant.now(), "runtime-dashboard", output.toString(), metrics.dataSources()), output);
        return output;
    }

    public Path generateSeasonDashboard(int season) throws IOException {
        Path output = paths.seasonDashboard(season);
        DashboardMetrics metrics = calculateMetrics();
        Path rendered = ecosystemDashboard.generate(paths.analyticsRoot(), metrics, output,
                "../visualizations/seasons/season-" + season + "/trait-interaction-heatmap.png");
        writeGenerationMetadata(new ReportGenerationMetadata(Instant.now(), "season-dashboard", rendered.toString(), metrics.dataSources()), rendered);
        return rendered;
    }

    /** Only the files the metrics were read from: a server has none of the simulator's. */
    private java.util.List<DashboardDataSourceDescriptor> buildDataSourceDescriptors() {
        java.util.List<DashboardDataSourceDescriptor> sources = new java.util.ArrayList<>();
        sources.add(new DashboardDataSourceDescriptor("ecosystem-balance", paths.ecosystemBalanceDataPath().toString(),
                DashboardDataSourceDescriptor.DashboardSourceKind.ITEM_COUNTS, true,
                "Ability family, branch, trigger, mechanic and lineage counts of real items."));
        Path truth = paths.analyticsRoot().resolve("ecology-truth-snapshot.json");
        Path gauge = paths.analyticsRoot().resolve("ecosystem-health-gauge.json");
        if (Files.exists(truth)) {
            sources.add(new DashboardDataSourceDescriptor("ecology-truth", truth.toString(),
                    DashboardDataSourceDescriptor.DashboardSourceKind.SIMULATION_SNAPSHOT, true,
                    "END/TNT/NSER/PNNC of a finished offline simulation."));
        } else if (Files.exists(gauge)) {
            sources.add(new DashboardDataSourceDescriptor("ecosystem-gauge", gauge.toString(),
                    DashboardDataSourceDescriptor.DashboardSourceKind.DERIVED_ANALYTIC, true,
                    "END/TNT/NSER/PNNC gauge rollup from world-lab evidence."));
        }
        Path diagnostic = paths.analyticsRoot().resolve("ecology-diagnostic-state.json");
        if (sources.size() > 1 && Files.exists(diagnostic)) {
            sources.add(new DashboardDataSourceDescriptor("ecology-diagnostic", diagnostic.toString(),
                    DashboardDataSourceDescriptor.DashboardSourceKind.DERIVED_ANALYTIC, true,
                    "Diagnostic state and confidence used for status light."));
        }
        Path memory = paths.analyticsRoot().resolve("world-lab").resolve("world-sim-data.json");
        if (Files.exists(memory)) {
            sources.add(new DashboardDataSourceDescriptor("world-sim-memory", memory.toString(),
                    DashboardDataSourceDescriptor.DashboardSourceKind.SIMULATION_SNAPSHOT, false,
                    "Ecological memory context panel input."));
        }
        return sources;
    }

    private void writeGenerationMetadata(ReportGenerationMetadata metadata, Path dashboardPath) throws IOException {
        Path meta = dashboardPath.resolveSibling(dashboardPath.getFileName() + ".meta.json");
        Files.createDirectories(meta.getParent());
        StringBuilder json = new StringBuilder();
        json.append("{\n")
                .append("  \"generatedAt\": \"" ).append(metadata.generatedAt()).append("\",\n")
                .append("  \"reportType\": \"" ).append(jsonEscape(metadata.reportType())).append("\",\n")
                .append("  \"outputPath\": \"" ).append(jsonEscape(metadata.outputPath())).append("\",\n")
                .append("  \"dataSources\": [\n");
        for (int i = 0; i < metadata.dataSources().size(); i++) {
            DashboardDataSourceDescriptor source = metadata.dataSources().get(i);
            json.append("    {")
                    .append("\"id\":\"").append(jsonEscape(source.id())).append("\",")
                    .append("\"path\":\"").append(jsonEscape(source.path())).append("\",")
                    .append("\"sourceKind\":\"").append(source.sourceKind()).append("\",")
                    .append("\"authoritative\":").append(source.authoritative()).append(",")
                    .append("\"notes\":\"").append(jsonEscape(source.notes())).append("\"}");
            if (i < metadata.dataSources().size() - 1) {
                json.append(',');
            }
            json.append("\n");
        }
        json.append("  ]\n}");
        Files.writeString(meta, json.toString());
    }

    private String jsonEscape(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Double counted(RankAbundanceResult counts, double value) {
        return counts.totalCount() == 0 ? null : value;
    }

    private Map<String, Integer> mergeTraits(Map<String, Integer> triggerMap, Map<String, Integer> mechanicMap) {
        Map<String, Integer> traits = new LinkedHashMap<>();
        triggerMap.forEach((k, v) -> traits.put("trigger." + k, v));
        mechanicMap.forEach((k, v) -> traits.put("mechanic." + k, v));
        return traits;
    }

    private Map<String, Integer> parseIntegerMap(String content, String section) {
        Pattern sectionPattern = Pattern.compile(String.format(SECTION_PATTERN_TEMPLATE.pattern(), section), Pattern.DOTALL);
        Matcher sectionMatcher = sectionPattern.matcher(content);
        if (!sectionMatcher.find()) {
            return Map.of();
        }
        String block = sectionMatcher.group(1);
        Matcher entryMatcher = ENTRY_PATTERN.matcher(block);
        Map<String, Integer> result = new LinkedHashMap<>();
        while (entryMatcher.find()) {
            result.put(entryMatcher.group(1), (int) Math.round(Double.parseDouble(entryMatcher.group(2))));
        }
        return result;
    }

    private EcosystemGaugeData loadEcosystemGaugeData() throws IOException {
        Path truthPath = paths.analyticsRoot().resolve("ecology-truth-snapshot.json");
        if (Files.exists(truthPath)) {
            String truth = Files.readString(truthPath);
            double endArtifacts = extractNumber(truth, "END");
            Double endSpecies = extractNullableNumber(truth, "END_species");
            List<Double> endTrend = extractDoubleArray(truth, "END_trend");
            List<Double> tntTrend = extractDoubleArray(truth, "TNT_trend");
            List<Double> nserTrend = extractDoubleArray(truth, "NSER_trend");
            List<Integer> pnncTrend = extractIntArray(truth, "PNNC_trend");
            Double latestTnt = tntTrend.isEmpty() ? null : extractNumber(truth, "TNT_latest");
            double latestNser = extractNumber(truth, "NSER_latest");
            int latestPnnc = (int) Math.round(extractNumber(truth, "PNNC_latest"));
            EcologyDiagnosticState diagnosticState = loadDiagnosticState();
            Double confidence = loadDiagnosticConfidence();
            List<String> warnings = loadDiagnosticWarnings();
            EcosystemStatus status = diagnosticState == null ? null : (diagnosticState == EcologyDiagnosticState.EMERGENT_ECOLOGY
                    || diagnosticState == EcologyDiagnosticState.HEALTHY_MULTI_ATTRACTOR)
                    ? EcosystemStatus.HEALTHY_ECOSYSTEM : EcosystemStatus.STAGNANT;
            return new EcosystemGaugeData(endArtifacts, endSpecies, latestTnt, latestNser, latestPnnc, endTrend, tntTrend, nserTrend, pnncTrend,
                    "Derived from authoritative ecology truth snapshot.", status, diagnosticState, confidence, warnings);
        }
        Path path = paths.analyticsRoot().resolve("ecosystem-health-gauge.json");
        if (!Files.exists(path)) {
            // Only the offline simulator measures these. On a server there is nothing to show, which is not a bad result.
            return new EcosystemGaugeData(null, null, null, null, null, List.of(), List.of(), List.of(), List.of(), "NSER not available.", null, null, null, List.of());
        }
        String content = Files.readString(path);
        double endArtifacts = extractNumber(content, "END_artifacts");
        Double endSpecies = extractNullableNumber(content, "END_species");
        List<Double> endTrend = extractDoubleArray(content, "END_trend");
        List<Double> tntTrend = extractDoubleArray(content, "TNT_trend");
        List<Double> nserTrend = extractDoubleArray(content, "NSER_trend");
        double latestNser = nserTrend.isEmpty() ? extractNumber(content, "NSER_latest") : nserTrend.get(nserTrend.size() - 1);
        String interpretation = extractString(content, "interpretation");
        String statusRaw = extractString(content, "ecosystem_status");
        EcosystemStatus status;
        try {
            status = statusRaw == null || statusRaw.isBlank() ? null : EcosystemStatus.valueOf(statusRaw);
        } catch (IllegalArgumentException ex) {
            status = null;
        }
        Double latestTnt = tntTrend.isEmpty() ? null : tntTrend.get(tntTrend.size() - 1);
        int latestPnnc = (int) Math.round(extractNumber(content, "PNNC_current"));
        java.util.List<Integer> pnncTrend = extractIntArray(content, "PNNC_trend");
        if (latestPnnc <= 0) {
            latestPnnc = loadCurrentPnncFromReport();
            if (pnncTrend.isEmpty() && latestPnnc > 0) {
                pnncTrend = java.util.List.of(latestPnnc);
            }
        }
        EcologyDiagnosticState diagnosticState = loadDiagnosticState();
        Double confidence = loadDiagnosticConfidence();
        List<String> warnings = loadDiagnosticWarnings();
        return new EcosystemGaugeData(endArtifacts, endSpecies, latestTnt, latestNser, latestPnnc, endTrend, tntTrend, nserTrend, pnncTrend,
                interpretation == null ? "NSER not available." : interpretation, status, diagnosticState, confidence, warnings);
    }


    private EcologicalMemoryData loadEcologicalMemoryData() throws IOException {
        Path path = paths.analyticsRoot().resolve("world-lab").resolve("world-sim-data.json");
        if (!Files.exists(path)) {
            return new EcologicalMemoryData(null, null, null);
        }
        String content = Files.readString(path);
        Matcher section = Pattern.compile("\"ecological_memory\"\\s*:\\s*\\{([^}]*)}", Pattern.DOTALL).matcher(content);
        if (!section.find()) {
            return new EcologicalMemoryData(null, null, null);
        }
        String block = section.group(1);
        boolean active = extractBoolean(block, "active");
        double attractorDuration = extractNumber(block, "attractorDuration");
        double pressure = extractNumber(block, "memoryPressure");
        return new EcologicalMemoryData(active, attractorDuration, pressure);
    }

    private EcologyDiagnosticState loadDiagnosticState() throws IOException {
        Path path = paths.analyticsRoot().resolve("ecology-diagnostic-state.json");
        if (!Files.exists(path)) {
            return null;
        }
        String raw = extractString(Files.readString(path), "diagnostic_state");
        try {
            return raw == null ? null : EcologyDiagnosticState.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Double loadDiagnosticConfidence() throws IOException {
        Path path = paths.analyticsRoot().resolve("ecology-diagnostic-state.json");
        if (!Files.exists(path)) {
            return null;
        }
        return extractNumber(Files.readString(path), "confidence");
    }

    private List<String> loadDiagnosticWarnings() throws IOException {
        Path path = paths.analyticsRoot().resolve("ecology-diagnostic-state.json");
        if (!Files.exists(path)) {
            return List.of();
        }
        return extractStringArray(Files.readString(path), "warning_flags");
    }

    private double extractNumber(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").matcher(content);
        return matcher.find() ? Double.parseDouble(matcher.group(1)) : 0.0D;
    }

    private Double extractNullableNumber(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(null|[0-9]+(?:\\.[0-9]+)?)").matcher(content);
        if (!matcher.find()) {
            return null;
        }
        return "null".equals(matcher.group(1)) ? null : Double.parseDouble(matcher.group(1));
    }

    private boolean extractBoolean(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)").matcher(content);
        return matcher.find() && Boolean.parseBoolean(matcher.group(1));
    }

    private String extractString(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]+)\"").matcher(content);
        return matcher.find() ? matcher.group(1) : null;
    }

    private List<Double> extractDoubleArray(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[([^]]*)]", Pattern.DOTALL).matcher(content);
        if (!matcher.find()) {
            return List.of();
        }
        String body = matcher.group(1).trim();
        if (body.isEmpty()) {
            return List.of();
        }
        String[] parts = body.split(",");
        List<Double> out = new java.util.ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                out.add(Double.parseDouble(trimmed));
            }
        }
        return out;
    }


    private int loadCurrentPnncFromReport() throws IOException {
        Path pnncPath = paths.analyticsRoot().resolve("persistent-novel-niche.json");
        if (!Files.exists(pnncPath)) {
            return 0;
        }
        return (int) Math.round(extractNumber(Files.readString(pnncPath), "currentPNNC"));
    }

    private List<Integer> extractIntArray(String content, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[([^]]*)]", Pattern.DOTALL).matcher(content);
        if (!matcher.find()) {
            return List.of();
        }
        String body = matcher.group(1).trim();
        if (body.isEmpty()) {
            return List.of();
        }
        String[] parts = body.split(",");
        List<Integer> out = new java.util.ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                out.add((int) Math.round(Double.parseDouble(trimmed)));
            }
        }
        return out;
    }

    private List<String> extractStringArray(String content, String key) {
        Matcher matcher = Pattern.compile("\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*\\[([^]]*)]", Pattern.DOTALL).matcher(content);
        if (!matcher.find()) {
            return List.of();
        }
        Matcher strMatcher = Pattern.compile("\"([^\"]+)\"").matcher(matcher.group(1));
        List<String> out = new java.util.ArrayList<>();
        while (strMatcher.find()) {
            out.add(strMatcher.group(1));
        }
        return out;
    }

    private record EcologicalMemoryData(Boolean active, Double attractorDuration, Double memoryPressure) {}

    private record EcosystemGaugeData(Double endArtifacts,
                                      Double endSpecies,
                                      Double latestTnt,
                                      Double latestNser,
                                      Integer latestPnnc,
                                      List<Double> endTrend,
                                      List<Double> tntTrend,
                                      List<Double> nserTrend,
                                      List<Integer> pnncTrend,
                                      String nserInterpretation,
                                      EcosystemStatus status,
                                      EcologyDiagnosticState diagnosticState,
                                      Double diagnosticConfidence,
                                      List<String> warningFlags) {}
}
