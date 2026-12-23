package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.species.ArtifactSpecies;
import obtuseloot.species.SpeciesRegistrySnapshot;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

public class YamlPlayerStateStore implements PlayerStateStore {
    static final int CACHED_PLAYERS = 256;
    private final File playerDataDir;
    private final Logger logger;

    private final ExecutorService writeExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "ObtuseLoot-Persistence");
        thread.setDaemon(true);
        return thread;
    });
    private final ConcurrentHashMap<UUID, CachedPlayerState> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> latestRequestedRevision = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> latestWrittenRevision = new ConcurrentHashMap<>();
    private final WrittenPayloads writtenProfiles = new WrittenPayloads();
    private final AtomicLong revisionCounter = new AtomicLong();
    private final java.util.Set<UUID> failedWrites = ConcurrentHashMap.newKeySet();

    public YamlPlayerStateStore(Plugin plugin) {
        this.playerDataDir = new File(plugin.getDataFolder(), "playerdata");
        this.logger = plugin.getLogger();
        if (!playerDataDir.exists()) {
            playerDataDir.mkdirs();
        }
    }

    @Override
    public void saveArtifactProfile(Artifact artifact) {
        var id = obtuseloot.artifacts.ArtifactStorageKeys.itemId(artifact.getArtifactStorageKey());
        var path = new File(playerDataDir.getParentFile(), "artifacts/" + id + ".yml").toPath();
        String payload = ArtifactProfileCodec.encode(artifact);
        if (!Files.exists(path)) writtenProfiles.forget(artifact.getArtifactStorageKey());
        writtenProfiles.write(artifact.getArtifactStorageKey(), payload, () -> writeAtomically(path, payload));
    }

    @Override
    public Artifact loadArtifactProfile(String storageKey) {
        var id = obtuseloot.artifacts.ArtifactStorageKeys.itemId(storageKey);
        String payload = readStrictly(new File(playerDataDir.getParentFile(), "artifacts/" + id + ".yml").toPath());
        return payload == null ? null : ArtifactProfileCodec.decode(storageKey, payload);
    }

    @Override public void saveEcologyState(String state) {
        writeAtomically(new File(playerDataDir.getParentFile(), "ecology-state.yml").toPath(), state);
    }
    @Override public String loadEcologyState() {
        return readStrictly(new File(playerDataDir.getParentFile(), "ecology-state.yml").toPath());
    }

    @Override public void saveMarks(String state) {
        writeAtomically(new File(playerDataDir.getParentFile(), "marks.txt").toPath(), state);
    }
    @Override public String loadMarks() {
        return readStrictly(new File(playerDataDir.getParentFile(), "marks.txt").toPath());
    }

    @Override public void saveNicheState(String state) {
        writeAtomically(new File(playerDataDir.getParentFile(), "niche-state.yml").toPath(), state);
    }
    @Override public String loadNicheState() {
        return readStrictly(new File(playerDataDir.getParentFile(), "niche-state.yml").toPath());
    }
    @Override public void saveLineageState(String lineageId, String state) { writeAtomically(lineageFile(lineageId), state); }
    @Override public String loadLineageState(String lineageId) { return readStrictly(lineageFile(lineageId)); }

    /** Lineage ids are free text, so the file is named after a digest; the id itself is inside. */
    private java.nio.file.Path lineageFile(String lineageId) {
        UUID name = UUID.nameUUIDFromBytes(lineageId.getBytes(StandardCharsets.UTF_8));
        return new File(playerDataDir.getParentFile(), "lineages/" + name + ".yml").toPath();
    }

    private String readStrictly(java.nio.file.Path path) {
        if (!Files.exists(path)) return null;
        try { return Files.readString(path, StandardCharsets.UTF_8); }
        catch (IOException exception) { throw new IllegalStateException("Unreadable state file " + path.getFileName(), exception); }
    }

    private void writeAtomically(java.nio.file.Path path, String payload) {
        java.nio.file.Path temporary = null;
        try {
            Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".pending");
            Files.writeString(temporary, payload, StandardCharsets.UTF_8);
            // Without this a power loss can keep the rename but not the data, and leave an empty file in its place.
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            Files.move(temporary, path, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed writing state file " + path.getFileName(), exception);
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); }
            catch (IOException exception) { logger.warning("Unable to remove pending state file " + temporary.getFileName()); }
        }
    }

    @Override
    public void saveArtifact(UUID playerId, Artifact artifact) {
        artifact.refreshNamingProjection();
        CachedPlayerState state = stateFor(playerId);
        String yamlText;
        long revision;

        synchronized (state) {
            writeArtifactSection(state.yaml, artifact);
            state.yaml.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
            revision = revisionCounter.incrementAndGet();
            state.lastRevision = revision;
            yamlText = state.yaml.saveToString();
        }

        enqueueWrite(playerId, revision, yamlText, "artifact");
    }

    @Override
    public Artifact loadArtifact(UUID playerId) {
        CachedPlayerState state = stateFor(playerId);
        YamlConfiguration yaml;
        synchronized (state) {
            yaml = state.yaml;
            if (!yaml.isConfigurationSection("artifact")) {
                return null;
            }
        }

        return ArtifactProfileCodec.readArtifact(playerId, yaml);
    }

    @Override
    public void saveReputation(UUID playerId, ArtifactReputation reputation) {
        CachedPlayerState state = stateFor(playerId);
        String yamlText;
        long revision;

        synchronized (state) {
            writeReputationSection(state.yaml, reputation);
            state.yaml.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
            revision = revisionCounter.incrementAndGet();
            state.lastRevision = revision;
            yamlText = state.yaml.saveToString();
        }

        enqueueWrite(playerId, revision, yamlText, "reputation");
    }

    @Override
    public ArtifactReputation loadReputation(UUID playerId) {
        CachedPlayerState state = stateFor(playerId);
        YamlConfiguration yaml;
        synchronized (state) {
            yaml = state.yaml;
            if (!yaml.isConfigurationSection("reputation")) {
                return null;
            }
        }

        return ArtifactProfileCodec.readReputation(yaml);
    }

    @Override
    public void saveAll(Map<UUID, Artifact> artifacts, Map<UUID, ArtifactReputation> reputations) {
        artifacts.forEach(this::saveArtifact);
        reputations.forEach(this::saveReputation);
    }

    @Override
    public void flushPendingWrites() {
        retryFailedWrites();
        writeExecutor.shutdown();
        try {
            if (!writeExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("[Persistence] Timed out while flushing writes on shutdown.");
                writeExecutor.shutdownNow();
            } else {
                logger.info("[Persistence] Pending writes flushed successfully.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            logger.warning("[Persistence] Interrupted while flushing writes; forcing shutdown.");
            writeExecutor.shutdownNow();
        }
    }

    private void enqueueWrite(UUID playerId, long revision, String yamlText, String reason) {
        latestRequestedRevision.put(playerId, revision);
        writeExecutor.submit(() -> {
            long latest = latestRequestedRevision.getOrDefault(playerId, -1L);
            if (revision < latest) {
                logger.fine("[Persistence] Skipped stale " + reason + " snapshot for " + playerId + " rev=" + revision + " latest=" + latest);
                return;
            }

            try {
                // Temp file + atomic rename, so a crash mid-write leaves the previous complete file in place.
                writeAtomically(fileFor(playerId).toPath(), yamlText);
                latestWrittenRevision.put(playerId, revision);
                logger.fine("[Persistence] Wrote " + reason + " snapshot for " + playerId + " rev=" + revision);
            } catch (IllegalStateException ex) {
                failedWrites.add(playerId);
                Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                logger.severe("[Persistence] Failed writing player data for " + playerId + " rev=" + revision
                        + "; will retry on next save: " + cause.getMessage());
                return;
            }
            failedWrites.remove(playerId);
        });
    }

    @Override
    public void retryFailedWrites() {
        for (UUID playerId : List.copyOf(failedWrites)) {
            CachedPlayerState state = cache.get(playerId);
            if (state == null) {
                continue;
            }
            String yamlText;
            long revision;
            synchronized (state) {
                revision = revisionCounter.incrementAndGet();
                state.lastRevision = revision;
                yamlText = state.yaml.saveToString();
            }
            enqueueWrite(playerId, revision, yamlText, "retry");
        }
    }

    /** A memory bound only: a player whose newest state is not on disk yet is always kept. */
    private void trimCache(UUID requested) {
        if (cache.size() <= CACHED_PLAYERS) return;
        cache.keySet().removeIf(id -> !id.equals(requested) && !failedWrites.contains(id)
                && java.util.Objects.equals(latestRequestedRevision.get(id), latestWrittenRevision.get(id)));
    }

    int cachedPlayers() { return cache.size(); }

    private CachedPlayerState stateFor(UUID playerId) {
        trimCache(playerId);
        return cache.computeIfAbsent(playerId, id -> {
            if (!fileFor(id).exists()) {
                // No record: start at the current format in memory. Reading must never write a file; one is
                // written only when state for this player is actually saved.
                YamlConfiguration fresh = new YamlConfiguration();
                fresh.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
                return new CachedPlayerState(fresh);
            }
            YamlConfiguration yaml = loadYaml(id);
            String refusal = PlayerDataFormat.refusalReason(yaml);
            if (refusal != null) {
                throw new PlayerStateLoadException(id, "[Persistence] Refusing to load " + fileFor(id).getName()
                        + " because " + refusal + ".", null);
            }
            return new CachedPlayerState(yaml);
        });
    }


    @Override
    public void saveSpeciesSnapshot(SpeciesRegistrySnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        File file = new File(playerDataDir.getParentFile(), "species-registry.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        snapshot.speciesById().forEach((id, species) -> {
            String base = "species." + id + ".";
            yaml.set(base + "parent-species-id", species.parentSpeciesId());
            yaml.set(base + "origin-lineage-id", species.originLineageId());
            yaml.set(base + "created-at", species.createdAtEpochMs());
            yaml.set(base + "created-generation", species.createdGeneration());
            yaml.set(base + "divergence-snapshot", species.divergenceSnapshot());
            yaml.set(base + "tendency-profile", species.tendencyProfile());
        });
        yaml.set("lineage-roots", snapshot.lineageRoots());
        writeAtomically(file.toPath(), yaml.saveToString()); // throws on failure; the in-memory registry is retained
    }

    @Override
    public SpeciesRegistrySnapshot loadSpeciesSnapshot() {
        File file = new File(playerDataDir.getParentFile(), "species-registry.yml");
        if (!file.exists()) {
            return null;
        }
        // Strict parse: loadConfiguration() would turn an unreadable file into an empty registry that the next save
        // writes over the real one.
        YamlConfiguration yaml = new YamlConfiguration();
        String stored = readStrictly(file.toPath());
        if (stored.isBlank()) { // even a registry without species is saved with its section names
            throw new IllegalStateException("Empty species registry " + file.getName()
                    + "; restore it from a backup, or delete it to start a new registry");
        }
        try {
            yaml.loadFromString(stored);
        } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IllegalStateException("Unreadable species registry " + file.getName(), ex);
        }
        java.util.Map<String, ArtifactSpecies> species = new java.util.LinkedHashMap<>();
        if (yaml.getConfigurationSection("species") != null) {
            for (String id : yaml.getConfigurationSection("species").getKeys(false)) {
                String base = "species." + id + ".";
                java.util.Map<String, Double> divergence = mapFromObject(yaml.getConfigurationSection(base + "divergence-snapshot") != null ? yaml.getConfigurationSection(base + "divergence-snapshot").getValues(false) : java.util.Map.of());
                java.util.Map<String, Double> tendencies = mapFromObject(yaml.getConfigurationSection(base + "tendency-profile") != null ? yaml.getConfigurationSection(base + "tendency-profile").getValues(false) : java.util.Map.of());
                species.put(id, new ArtifactSpecies(
                        id,
                        yaml.getString(base + "parent-species-id", "none"),
                        yaml.getString(base + "origin-lineage-id", "unknown"),
                        yaml.getLong(base + "created-at", 0L),
                        yaml.getInt(base + "created-generation", 0),
                        divergence,
                        tendencies
                ));
            }
        }
        java.util.Map<String, String> lineageRoots = new java.util.LinkedHashMap<>();
        if (yaml.getConfigurationSection("lineage-roots") != null) {
            for (String key : yaml.getConfigurationSection("lineage-roots").getKeys(false)) {
                lineageRoots.put(key, yaml.getString("lineage-roots." + key, ""));
            }
        }
        return new SpeciesRegistrySnapshot(species, lineageRoots);
    }


    private void writeArtifactSection(YamlConfiguration yaml, Artifact artifact) {
        ArtifactProfileCodec.writeArtifact(yaml, artifact);
    }
    private void writeReputationSection(YamlConfiguration yaml, ArtifactReputation reputation) {
        ArtifactProfileCodec.writeReputation(yaml, reputation);
    }

    private Map<String, Double> mapFromObject(Map<String, Object> raw) {
        Map<String, Double> out = new java.util.LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (v instanceof Number n) {
                out.put(k, n.doubleValue());
            }
        });
        return out;
    }

    private YamlConfiguration loadYaml(UUID playerId) {
        File file = fileFor(playerId);
        YamlConfiguration yaml = new YamlConfiguration();
        if (!file.exists()) {
            return yaml;
        }
        // YamlConfiguration.loadConfiguration swallows parse/IO errors and returns an empty config,
        // which would read as "no record" and later overwrite the unreadable file.
        try {
            yaml.load(file);
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new PlayerStateLoadException(playerId, "Unreadable player data file " + file.getName() + ": " + ex.getMessage(), ex);
        }
        return yaml;
    }

    private File fileFor(UUID playerId) {
        return new File(playerDataDir, playerId + ".yml");
    }

    private static final class CachedPlayerState {
        private final YamlConfiguration yaml;
        private long lastRevision;

        private CachedPlayerState(YamlConfiguration yaml) {
            this.yaml = yaml;
        }
    }
}
