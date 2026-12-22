package obtuseloot.telemetry;

import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Line-per-event telemetry history.
 *
 * <p>With a size limit, a full file becomes {@code <name>.1}, older files shift up, and the oldest is deleted.
 * {@link #readAll()} includes whatever older files are present.
 */
public class EcosystemHistoryArchive {
    private static final int TAIL_CHUNK_BYTES = 64 * 1024;

    private final Path archivePath;
    private final long maxBytes;
    private final int oldFilesKept;
    private boolean checkedForPartialLine;

    /** An archive that is never rotated, for offline runs that need their complete history. */
    public EcosystemHistoryArchive(Path archivePath) {
        this(archivePath, Long.MAX_VALUE, 0);
    }

    public EcosystemHistoryArchive(Path archivePath, long maxBytes, int oldFilesKept) {
        this.archivePath = archivePath;
        this.maxBytes = maxBytes;
        this.oldFilesKept = oldFilesKept;
    }

    public synchronized void append(List<EcosystemTelemetryEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(archivePath.getParent());
            if (!checkedForPartialLine) {
                dropPartialLastLine();
                checkedForPartialLine = true;
            }
            rotateIfFull();
            try (Writer writer = Files.newBufferedWriter(archivePath, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
                for (int i = 0; i < events.size(); i++) {
                    EcosystemTelemetryEvent event = events.get(i);
                    try {
                        TelemetryFieldContract.validateEvent(event);
                    } catch (RuntimeException ex) {
                        throw new IllegalArgumentException("Bad telemetry event input at batch index " + i + ": " + ex.getMessage(), ex);
                    }
                    writer.write(encode(event));
                    writer.write('\n');
                }
            }
        } catch (IOException ex) {
            // A full disk can stop in the middle of a line, just as a crash can.
            checkedForPartialLine = false;
            throw new IllegalStateException("Unable to append ecosystem telemetry", ex);
        }
    }

    /** Moves an unreadable archive aside so startup can continue; returns where it went, or empty if absent. */
    public synchronized java.util.Optional<Path> quarantine() {
        return TelemetryFiles.quarantine(archivePath);
    }

    /** Every kept event, oldest first. */
    public synchronized List<EcosystemTelemetryEvent> readAll() {
        List<EcosystemTelemetryEvent> events = new ArrayList<>();
        int oldest = 0;
        while (Files.exists(oldFile(oldest + 1))) {
            oldest++;
        }
        for (int age = oldest; age >= 0; age--) {
            Path file = age == 0 ? archivePath : oldFile(age);
            if (!Files.exists(file)) {
                continue;
            }
            try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                int lineNumber = 0;
                String line;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    if (!line.isBlank()) {
                        events.add(decode(line, "line " + lineNumber + " of " + file.getFileName()));
                    }
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Unable to read ecosystem telemetry", ex);
            }
        }
        return List.copyOf(events);
    }

    /**
     * The last {@code maxEvents} events, oldest first. Reads backwards from the end, so cost follows the number of
     * events asked for, not the size of the archive. The previous file fills in when the current one is short.
     */
    public synchronized List<EcosystemTelemetryEvent> readRecent(int maxEvents) {
        if (maxEvents <= 0) {
            return List.of();
        }
        ArrayDeque<EcosystemTelemetryEvent> events = new ArrayDeque<>();
        try {
            prependTail(archivePath, maxEvents, events);
            if (events.size() < maxEvents) {
                try {
                    prependTail(oldFile(1), maxEvents, events);
                } catch (IllegalArgumentException ex) {
                    // An unreadable older file only shortens the result; the current file is still good.
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read recent ecosystem telemetry", ex);
        }
        return List.copyOf(events);
    }

    private void prependTail(Path file, int maxEvents, ArrayDeque<EcosystemTelemetryEvent> events) throws IOException {
        if (!Files.exists(file)) {
            return;
        }
        String[] lines = tail(file, maxEvents - events.size()).split("\n");
        for (int i = lines.length - 1; i >= 0 && events.size() < maxEvents; i--) {
            if (!lines[i].isBlank()) {
                events.addFirst(decode(lines[i], "line " + (lines.length - i) + " from the end of " + file.getFileName()));
            }
        }
    }

    /** At least the last {@code lineCount} complete lines of the file, or all of it when it is shorter. */
    private static String tail(Path file, int lineCount) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            long start = channel.size();
            ArrayDeque<byte[]> chunks = new ArrayDeque<>();
            int newlines = 0;
            // One more newline than lines: the last line ends with one, and the first must begin after one.
            while (start > 0 && newlines <= lineCount) {
                int length = (int) Math.min(TAIL_CHUNK_BYTES, start);
                start -= length;
                ByteBuffer chunk = ByteBuffer.allocate(length);
                while (chunk.hasRemaining() && channel.read(chunk, start + chunk.position()) >= 0) { }
                chunks.addFirst(chunk.array());
                for (byte value : chunk.array()) {
                    if (value == '\n') {
                        newlines++;
                    }
                }
            }
            var bytes = new java.io.ByteArrayOutputStream();
            for (byte[] chunk : chunks) {
                bytes.writeBytes(chunk);
            }
            String text = bytes.toString(StandardCharsets.UTF_8);
            return start == 0 ? text : text.substring(text.indexOf('\n') + 1);
        }
    }

    private Path oldFile(int age) {
        return archivePath.resolveSibling(archivePath.getFileName() + "." + age);
    }

    private void rotateIfFull() throws IOException {
        if (!Files.exists(archivePath) || Files.size(archivePath) < maxBytes) {
            return;
        }
        Files.deleteIfExists(oldFile(oldFilesKept));
        for (int age = oldFilesKept - 1; age >= 1; age--) {
            if (Files.exists(oldFile(age))) {
                Files.move(oldFile(age), oldFile(age + 1), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        if (oldFilesKept > 0) {
            Files.move(archivePath, oldFile(1), StandardCopyOption.REPLACE_EXISTING);
        } else {
            Files.delete(archivePath);
        }
    }

    /** A crash or a failed write can leave half an event at the end. Appending to it would corrupt the next event as well. */
    private void dropPartialLastLine() throws IOException {
        if (!Files.exists(archivePath)) {
            return;
        }
        try (FileChannel channel = FileChannel.open(archivePath, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            long end = channel.size();
            ByteBuffer one = ByteBuffer.allocate(1);
            while (end > 0) {
                one.clear();
                channel.read(one, end - 1);
                if (one.get(0) == '\n') {
                    break;
                }
                end--;
            }
            channel.truncate(end);
        }
    }

    public synchronized void copyTo(Path outputPath) {
        try {
            Files.createDirectories(outputPath.getParent());
            Path normalizedArchive = archivePath.toAbsolutePath().normalize();
            Path normalizedOutput = outputPath.toAbsolutePath().normalize();
            if (normalizedArchive.equals(normalizedOutput)) {
                if (!Files.exists(archivePath)) {
                    Files.writeString(archivePath, "", StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                }
                return;
            }
            if (!Files.exists(archivePath)) {
                Files.writeString(outputPath, "", StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                return;
            }
            Files.copy(archivePath, outputPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to copy ecosystem telemetry archive", ex);
        }
    }

    private String encode(EcosystemTelemetryEvent event) {
        StringBuilder payload = new StringBuilder();
        event.attributes().forEach((key, value) -> {
            if (!payload.isEmpty()) {
                payload.append(';');
            }
            payload.append(escape(key)).append('=').append(escape(value));
        });
        return event.timestampMs() + "|" + event.type().name() + "|" + event.artifactSeed() + "|"
                + escape(event.lineageId() == null ? "" : event.lineageId()) + "|"
                + escape(event.niche() == null ? "" : event.niche()) + "|" + payload;
    }

    private EcosystemTelemetryEvent decode(String line, String where) {
        String[] parts = line.split("\\|", 6);
        if (parts.length < 6) {
            throw new IllegalArgumentException("Bad persisted telemetry event at " + where
                    + ": expected 6 pipe-delimited fields");
        }
        Map<String, String> attributes = new LinkedHashMap<>();
        if (!parts[5].isBlank()) {
            for (String pair : parts[5].split(";")) {
                if (pair.isBlank()) {
                    continue;
                }
                String[] kv = pair.split("=", 2);
                String key = unescape(kv[0]);
                String value = kv.length > 1 ? unescape(kv[1]) : "";
                attributes.put(key, value);
            }
        }
        try {
            EcosystemTelemetryEventType type = EcosystemTelemetryEventType.valueOf(parts[1]);
            Map<String, String> normalized = TelemetryFieldContract.normalize(type, attributes);
            EcosystemTelemetryEvent event = new EcosystemTelemetryEvent(
                    Long.parseLong(parts[0]),
                    type,
                    Long.parseLong(parts[2]),
                    unescape(parts[3]),
                    unescape(parts[4]),
                    normalized
            );
            TelemetryFieldContract.validateEvent(event);
            return event;
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Bad persisted telemetry event at " + where + ": " + ex.getMessage(), ex);
        }
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("|", "\\p").replace(";", "\\s").replace("=", "\\e");
    }

    private String unescape(String value) {
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        for (char c : value.toCharArray()) {
            if (escaped) {
                out.append(switch (c) {
                    case 'p' -> '|';
                    case 's' -> ';';
                    case 'e' -> '=';
                    case '\\' -> '\\';
                    default -> c;
                });
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
