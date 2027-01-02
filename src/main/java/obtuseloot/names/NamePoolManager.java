package obtuseloot.names;

import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Owns persisted name pools under the plugin data folder.
 *
 * <p>On startup, missing files are created from bundled defaults so operators can tune
 * naming without recompiling. Loaded lists are kept as immutable snapshots. A file that
 * cannot be read is never written to: its pool keeps the list in use until the file is fixed.
 */
public final class NamePoolManager {
    public static final String POOL_PREFIXES = "prefixes";
    public static final String POOL_SUFFIXES = "suffixes";
    private static volatile List<String> prefixes = List.copyOf(Prefixes.get());
    private static volatile List<String> suffixes = List.copyOf(Suffixes.get());
    private static volatile Path namesDirectory;

    private NamePoolManager() {
    }

    public static void initialize(Plugin plugin) {
        namesDirectory = plugin.getDataFolder().toPath().resolve("names");
        for (String pool : allPoolNames()) {
            try {
                updateInMemoryPool(pool, loadOrCreate(pool, POOL_PREFIXES.equals(pool) ? Prefixes.get() : Suffixes.get()));
            } catch (IOException exception) {
                plugin.getLogger().warning("The " + pool + " in use stay the same. Cause: " + exception.getMessage());
            }
        }
        plugin.getLogger().info("Name pools in use: " + prefixes.size() + " prefixes, " + suffixes.size() + " suffixes.");
    }

    public static List<String> prefixes() {
        return prefixes;
    }

    public static List<String> suffixes() {
        return suffixes;
    }


    public static List<String> allPoolNames() {
        return List.of(POOL_PREFIXES, POOL_SUFFIXES);
    }

    public static List<String> getPool(String pool) {
        return switch (normalizePool(pool)) {
            case POOL_PREFIXES -> prefixes;
            case POOL_SUFFIXES -> suffixes;
            default -> List.of();
        };
    }

    public static boolean addName(String pool, String value) throws IOException {
        if (value == null || value.isBlank()) {
            return false;
        }

        String normalizedPool = normalizePool(pool);
        if (normalizedPool == null) {
            return false;
        }

        List<String> updated = new ArrayList<>(loadOrCreate(normalizedPool, getPool(normalizedPool)));
        if (updated.stream().anyMatch(value.trim()::equalsIgnoreCase)) {
            return false;
        }
        updated.add(value.trim());
        persistPool(normalizedPool, updated);
        updateInMemoryPool(normalizedPool, updated);
        return true;
    }

    public static boolean removeName(String pool, String value) throws IOException {
        if (value == null || value.isBlank()) {
            return false;
        }

        String normalizedPool = normalizePool(pool);
        if (normalizedPool == null) {
            return false;
        }

        List<String> current = new ArrayList<>(loadOrCreate(normalizedPool, getPool(normalizedPool)));
        String normalizedValue = value.trim();
        String matched = null;
        for (String candidate : current) {
            if (candidate.equalsIgnoreCase(normalizedValue)) {
                matched = candidate;
                break;
            }
        }

        if (matched == null || current.size() <= 1) {
            return false;
        }

        current.remove(matched);
        persistPool(normalizedPool, current);
        updateInMemoryPool(normalizedPool, current);
        return true;
    }

    public static String normalizePool(String pool) {
        if (pool == null) {
            return null;
        }

        String normalized = pool.trim().toLowerCase(java.util.Locale.ROOT);
        if (POOL_PREFIXES.equals(normalized) || POOL_SUFFIXES.equals(normalized)) {
            return normalized;
        }

        return null;
    }

    /** Written beside the file and renamed over it, so a crash mid-write leaves the operator's list whole. */
    private static void persistPool(String pool, List<String> values) throws IOException {
        Path file = namesDirectory.resolve(pool + ".txt");
        Path pending = namesDirectory.resolve(pool + ".txt.pending");
        Files.write(pending, values, StandardCharsets.UTF_8);
        try (FileChannel channel = FileChannel.open(pending, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
        Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void updateInMemoryPool(String pool, List<String> values) {
        List<String> immutable = List.copyOf(values);
        switch (pool) {
            case POOL_PREFIXES -> prefixes = immutable;
            case POOL_SUFFIXES -> suffixes = immutable;
            default -> {
            }
        }
    }

    /** The names in the pool's file. A file that is missing or holds no names is written with {@code defaults}. */
    private static List<String> loadOrCreate(String pool, List<String> defaults) throws IOException {
        if (namesDirectory == null) {
            throw new IOException("Name pool directory has not been initialized yet.");
        }

        Files.createDirectories(namesDirectory);
        Path file = namesDirectory.resolve(pool + ".txt");
        if (Files.notExists(file)) {
            persistPool(pool, defaults);
            return List.copyOf(defaults);
        }

        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IOException("names/" + pool + ".txt could not be read, so it was left unchanged (" + exception
                    + "). Make sure it is readable UTF-8 text, then run /ol reload.", exception);
        }
        List<String> cleaned = new ArrayList<>(lines.size());
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                cleaned.add(trimmed);
            }
        }

        if (cleaned.isEmpty()) {
            persistPool(pool, defaults);
            return List.copyOf(defaults);
        }

        return List.copyOf(cleaned);
    }
}
