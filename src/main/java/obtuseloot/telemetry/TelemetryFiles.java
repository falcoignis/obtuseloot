package obtuseloot.telemetry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

final class TelemetryFiles {
    private TelemetryFiles() {
    }

    /** Renames {@code file} to {@code <name>.corrupt-<epochMs>} beside it, keeping the bytes for inspection. */
    static Optional<Path> quarantine(Path file) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        Path target = file.resolveSibling(file.getFileName() + ".corrupt-" + System.currentTimeMillis());
        try {
            return Optional.of(Files.move(file, target));
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to move unreadable telemetry file " + file + " aside", ex);
        }
    }
}
