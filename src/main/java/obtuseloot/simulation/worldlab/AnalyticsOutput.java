package obtuseloot.simulation.worldlab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where the offline simulation tools write their generated reports: {@code analytics/} in the working directory, or the
 * folder named by {@code -Dobtuseloot.analytics.dir}. Test runs point it below {@code target/}.
 */
public final class AnalyticsOutput {
    private AnalyticsOutput() {
    }

    public static Path root() {
        return Path.of(System.getProperty("obtuseloot.analytics.dir", "analytics"));
    }

    public static Path path(String first, String... more) {
        return root().resolve(Path.of(first, more));
    }

    /** Creates the folders the reports are written to, so a run works in a checkout that has never produced any. */
    static void createDirectories() throws IOException {
        for (String folder : new String[]{"visualizations", "dashboard", "world-lab/open-endedness"}) {
            Files.createDirectories(path(folder));
        }
    }
}
