package obtuseloot.telemetry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

public class TelemetryRollupSnapshotStore {
    private static final String PLACEMENT_PREFIX = "artifact.";

    private final Path snapshotPath;

    public TelemetryRollupSnapshotStore(Path snapshotPath) {
        this.snapshotPath = snapshotPath;
    }

    public synchronized void write(TelemetryRollupSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        Properties p = new Properties();
        EcosystemSnapshot eco = snapshot.ecosystemSnapshot();
        p.setProperty("version", String.valueOf(snapshot.version()));
        p.setProperty("createdAtMs", String.valueOf(snapshot.createdAtMs()));
        p.setProperty("initializationMode", snapshot.initializationMode());
        p.setProperty("snapshot.generatedAtMs", String.valueOf(eco.generatedAtMs()));
        p.setProperty("snapshot.activeArtifactCount", String.valueOf(eco.activeArtifactCount()));
        p.setProperty("snapshot.carryingCapacityUtilization", String.valueOf(eco.carryingCapacityUtilization()));
        p.setProperty("snapshot.diversityIndex", String.valueOf(eco.diversityIndex()));
        p.setProperty("snapshot.turnoverRate", String.valueOf(eco.turnoverRate()));
        p.setProperty("snapshot.branchBirthCount", String.valueOf(eco.branchBirthCount()));
        p.setProperty("snapshot.branchCollapseCount", String.valueOf(eco.branchCollapseCount()));
        writeLongMap(p, "eventCounts.", stringifyEventCounts(eco.eventCounts()));
        writeLongMap(p, "niche.population.", eco.nichePopulationRollup().populationByNiche());
        writeLongMap(p, "niche.meaningful.", eco.nichePopulationRollup().meaningfulOutcomesByNiche());
        writeDoubleMap(p, "niche.utilityDensity.", eco.nichePopulationRollup().utilityDensityByNiche());
        writeDoubleMap(p, "niche.saturation.", eco.nichePopulationRollup().saturationPressureByNiche());
        writeDoubleMap(p, "niche.opportunity.", eco.nichePopulationRollup().opportunityShareByNiche());
        writeDoubleMap(p, "niche.specialization.", eco.nichePopulationRollup().specializationPressureByNiche());
        writeLongMap(p, "niche.branchContribution.", eco.nichePopulationRollup().branchContributionByNiche());
        writeLongMap(p, "lineage.population.", eco.lineagePopulationRollup().populationByLineage());
        writeLongMap(p, "lineage.branchCount.", eco.lineagePopulationRollup().branchCountByLineage());
        writeDoubleMap(p, "lineage.utilityDensity.", eco.lineagePopulationRollup().utilityDensityByLineage());
        writeDoubleMap(p, "lineage.momentum.", eco.lineagePopulationRollup().momentumByLineage());
        writeDoubleMap(p, "lineage.specializationTrajectory.", eco.lineagePopulationRollup().specializationTrajectoryByLineage());
        writeDoubleMap(p, "lineage.driftWindow.", eco.lineagePopulationRollup().driftWindowRemainingByLineage());
        writeDoubleMap(p, "lineage.branchDivergence.", eco.lineagePopulationRollup().branchDivergenceByLineage());
        writeLongMap(p, "competitionPressure.", eco.competitionPressureDistribution());
        p.setProperty("snapshot.bifurcationCount", String.valueOf(eco.bifurcationCount()));
        writeList(p, "dynamicNiches.", eco.dynamicNiches());
        writeLongMap(p, "dynamicNichePopulation.", eco.dynamicNichePopulation());
        writeNestedLongMap(p, "lineage.nicheDistribution.", eco.lineagePopulationRollup().nicheDistributionByLineage());
        // escape() encodes ':', so it is free to separate the two names.
        snapshot.placements().forEach((seed, placement) -> p.setProperty(PLACEMENT_PREFIX + seed,
                escape(orEmpty(placement.niche())) + ":" + escape(orEmpty(placement.lineage()))));

        Path temporary = null;
        try {
            Files.createDirectories(snapshotPath.getParent());
            // Written beside the target and renamed over it, so a crash mid-write keeps the previous snapshot whole.
            temporary = Files.createTempFile(snapshotPath.getParent(), snapshotPath.getFileName().toString(), ".pending");
            try (var out = Files.newOutputStream(temporary, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                p.store(out, "telemetry rollup snapshot");
            }
            Files.move(temporary, snapshotPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist telemetry rollup snapshot", ex);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // A leftover .pending file is never read.
                }
            }
        }
    }

    /** Moves an unreadable snapshot aside so startup can continue; returns where it went, or empty if absent. */
    public synchronized Optional<Path> quarantine() {
        return TelemetryFiles.quarantine(snapshotPath);
    }

    public synchronized Optional<TelemetryRollupSnapshot> readLatest() {
        if (!Files.exists(snapshotPath)) {
            return Optional.empty();
        }
        Properties p = new Properties();
        try (var reader = Files.newBufferedReader(snapshotPath, StandardCharsets.UTF_8)) {
            p.load(reader);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read telemetry rollup snapshot", ex);
        }

        int version = parseIntProperty(p, "version", 0);
        // Telemetry is derived data: another version is ignored and state is rebuilt from the archive.
        if (version != TelemetryRollupSnapshot.CURRENT_VERSION) {
            return Optional.empty();
        }
        long createdAt = parseLongProperty(p, "createdAtMs", 0L);
        String mode = p.getProperty("initializationMode", "rehydrated_snapshot");
        long generatedAtMs = parseLongProperty(p, "snapshot.generatedAtMs", 0L);

        NichePopulationRollup niche = new NichePopulationRollup(
                generatedAtMs,
                readLongMap(p, "niche.population."),
                readLongMap(p, "niche.meaningful."),
                readDoubleMap(p, "niche.utilityDensity."),
                readDoubleMap(p, "niche.saturation."),
                readDoubleMap(p, "niche.opportunity."),
                readDoubleMap(p, "niche.specialization."),
                readLongMap(p, "niche.branchContribution."));
        LineagePopulationRollup lineage = new LineagePopulationRollup(
                generatedAtMs,
                readLongMap(p, "lineage.population."),
                readLongMap(p, "lineage.branchCount."),
                readDoubleMap(p, "lineage.utilityDensity."),
                readDoubleMap(p, "lineage.momentum."),
                readDoubleMap(p, "lineage.specializationTrajectory."),
                readNestedLongMap(p, "lineage.nicheDistribution."),
                readDoubleMap(p, "lineage.driftWindow."),
                readDoubleMap(p, "lineage.branchDivergence."));

        EcosystemSnapshot eco = new EcosystemSnapshot(
                generatedAtMs,
                parseEventCounts(readLongMap(p, "eventCounts.")),
                niche,
                lineage,
                parseLongProperty(p, "snapshot.activeArtifactCount", 0L),
                parseDoubleProperty(p, "snapshot.carryingCapacityUtilization", 0.0D),
                parseDoubleProperty(p, "snapshot.diversityIndex", 0.0D),
                parseDoubleProperty(p, "snapshot.turnoverRate", 0.0D),
                parseLongProperty(p, "snapshot.branchBirthCount", 0L),
                parseLongProperty(p, "snapshot.branchCollapseCount", 0L),
                readLongMap(p, "competitionPressure."),
                readList(p, "dynamicNiches."),
                parseLongProperty(p, "snapshot.bifurcationCount", 0L),
                readLongMap(p, "dynamicNichePopulation."));

        return Optional.of(new TelemetryRollupSnapshot(version, createdAt, mode, eco, readPlacements(p)));
    }

    private Map<Long, TelemetryRollupSnapshot.ArtifactPlacement> readPlacements(Properties p) {
        Map<Long, TelemetryRollupSnapshot.ArtifactPlacement> out = new java.util.HashMap<>();
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith(PLACEMENT_PREFIX)) {
                continue;
            }
            String[] names = p.getProperty(key).split(":", 2);
            try {
                out.put(Long.parseLong(key.substring(PLACEMENT_PREFIX.length())),
                        new TelemetryRollupSnapshot.ArtifactPlacement(emptyToNull(unescape(names[0])), emptyToNull(unescape(names[1]))));
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException ex) {
                throw new IllegalArgumentException("Bad persisted rollup state: artifact placement '" + key + "'", ex);
            }
        }
        return out;
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }

    private void writeLongMap(Properties p, String prefix, Map<String, Long> map) {
        map.forEach((k, v) -> p.setProperty(prefix + escape(k), String.valueOf(v)));
    }

    private void writeDoubleMap(Properties p, String prefix, Map<String, Double> map) {
        map.forEach((k, v) -> p.setProperty(prefix + escape(k), String.valueOf(v)));
    }


    private void writeList(Properties p, String prefix, java.util.List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            p.setProperty(prefix + i, escape(values.get(i)));
        }
    }

    private java.util.List<String> readList(Properties p, String prefix) {
        return p.stringPropertyNames().stream()
                .filter(k -> k.startsWith(prefix))
                .sorted(java.util.Comparator.comparingInt(k -> Integer.parseInt(k.substring(prefix.length()))))
                .map(k -> unescape(p.getProperty(k)))
                .toList();
    }

    private void writeNestedLongMap(Properties p, String prefix, Map<String, Map<String, Long>> nested) {
        nested.forEach((outer, inner) -> inner.forEach((innerKey, value) ->
                p.setProperty(prefix + escape(outer) + "::" + escape(innerKey), String.valueOf(value))));
    }

    private Map<String, Long> readLongMap(Properties p, String prefix) {
        Map<String, Long> out = new LinkedHashMap<>();
        p.stringPropertyNames().stream()
                .filter(k -> k.startsWith(prefix))
                .forEach(k -> out.put(unescape(k.substring(prefix.length())), parseLongProperty(p, k, 0L)));
        return Map.copyOf(out);
    }

    private Map<String, Double> readDoubleMap(Properties p, String prefix) {
        Map<String, Double> out = new LinkedHashMap<>();
        p.stringPropertyNames().stream()
                .filter(k -> k.startsWith(prefix))
                .forEach(k -> out.put(unescape(k.substring(prefix.length())), parseDoubleProperty(p, k, 0.0D)));
        return Map.copyOf(out);
    }

    private Map<String, Map<String, Long>> readNestedLongMap(Properties p, String prefix) {
        Map<String, Map<String, Long>> out = new LinkedHashMap<>();
        p.stringPropertyNames().stream()
                .filter(k -> k.startsWith(prefix))
                .forEach(k -> {
                    String key = k.substring(prefix.length());
                    String[] parts = key.split("::", 2);
                    if (parts.length < 2) {
                        return;
                    }
                    String outer = unescape(parts[0]);
                    String inner = unescape(parts[1]);
                    out.computeIfAbsent(outer, ignored -> new LinkedHashMap<>()).put(inner, parseLongProperty(p, k, 0L));
                });
        Map<String, Map<String, Long>> copy = new LinkedHashMap<>();
        out.forEach((k, v) -> copy.put(k, Map.copyOf(v)));
        return Map.copyOf(copy);
    }

    private Map<String, Long> stringifyEventCounts(Map<EcosystemTelemetryEventType, Long> eventCounts) {
        Map<String, Long> out = new LinkedHashMap<>();
        eventCounts.forEach((k, v) -> out.put(k.name(), v));
        return out;
    }

    private Map<EcosystemTelemetryEventType, Long> parseEventCounts(Map<String, Long> raw) {
        Map<EcosystemTelemetryEventType, Long> out = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            try {
                out.put(EcosystemTelemetryEventType.valueOf(k), v);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Bad persisted rollup state: unknown telemetry event type '" + k + "'", ex);
            }
        });
        return Map.copyOf(out);
    }

    private int parseIntProperty(Properties p, String key, int defaultValue) {
        String raw = p.getProperty(key, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Bad persisted rollup state: property '" + key + "' is not an integer: " + raw, ex);
        }
    }

    private long parseLongProperty(Properties p, String key, long defaultValue) {
        String raw = p.getProperty(key, String.valueOf(defaultValue));
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Bad persisted rollup state: property '" + key + "' is not a long: " + raw, ex);
        }
    }

    private double parseDoubleProperty(Properties p, String key, double defaultValue) {
        String raw = p.getProperty(key, String.valueOf(defaultValue));
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Bad persisted rollup state: property '" + key + "' is not a double: " + raw, ex);
        }
    }

    private String escape(String value) {
        return value.replace("%", "%25").replace(".", "%2E").replace(":", "%3A");
    }

    private String unescape(String value) {
        return value.replace("%3A", ":").replace("%2E", ".").replace("%25", "%");
    }
}
