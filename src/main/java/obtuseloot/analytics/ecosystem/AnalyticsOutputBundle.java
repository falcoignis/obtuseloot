package obtuseloot.analytics.ecosystem;

import java.nio.file.Path;
import java.util.Map;

public record AnalyticsOutputBundle(
        String jobId,
        EcosystemAnalyticsReport report,
        Path reportPath,
        Path jobRecordPath,
        Path runMetadataPath,
        Path outputManifestPath,
        Map<String, String> scenarioMetadata
) {
}
