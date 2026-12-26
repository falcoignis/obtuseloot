package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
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
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * State as files. Saving encodes on the calling thread and hands the text to the store's writer thread, which writes
 * the file; see {@link StorageThreads} for how reads stay correct meanwhile and docs/threading.md for the whole of it.
 */
public class YamlPlayerStateStore implements PlayerStateStore {
    static final int CACHED_PLAYERS = 256;
    private static final String ECOLOGY = "ecology-state.yml";
    private static final String MARKS = "marks.txt";
    private static final String NICHES = "niche-state.yml";
    private static final String SPECIES = "species-registry.yml";
    private final File playerDataDir;
    private final Logger logger;
    private final StorageThreads threads;
    /** Player files as last read or saved, parsed. Used by the server thread only; the writer gets text. */
    private final ConcurrentHashMap<UUID, CachedPlayerState> cache = new ConcurrentHashMap<>();

    public YamlPlayerStateStore(Plugin plugin) {
        this.playerDataDir = new File(plugin.getDataFolder(), "playerdata");
        this.logger = plugin.getLogger();
        if (!playerDataDir.exists()) {
            playerDataDir.mkdirs();
        }
        this.threads = new StorageThreads(new FileSink(), logger);
    }

    /** For tests of the writer through a real store. */
    StorageThreads threads() { return threads; }

    private static RecordKey profileKey(String storageKey) { return new RecordKey(RecordKey.Kind.ITEM_PROFILE, storageKey); }
    private static RecordKey stateKey(String fileName) { return new RecordKey(RecordKey.Kind.STATE, fileName); }
    private static RecordKey lineageKey(String lineageId) { return new RecordKey(RecordKey.Kind.LINEAGE, lineageId); }
    private static RecordKey playerKey(UUID playerId) { return new RecordKey(RecordKey.Kind.PLAYER_FILE, playerId.toString()); }

    private Path pathOf(RecordKey key) {
        File dataFolder = playerDataDir.getParentFile();
        return switch (key.kind()) {
            case ITEM_PROFILE -> new File(dataFolder, "artifacts/" + ArtifactStorageKeys.itemId(key.id()) + ".yml").toPath();
            case STATE -> new File(dataFolder, key.id()).toPath();
            case LINEAGE -> lineageFile(key.id());
            case PLAYER_FILE -> new File(playerDataDir, key.id() + ".yml").toPath();
            default -> throw new IllegalStateException("Not a file record: " + key);
        };
    }

    /** Where the writer thread puts records. It gets text and a path, and nothing of the server's. */
    private final class FileSink implements WriteBehind.Sink {
        /** New items whose file the writer may or may not have put in place before it was given up. */
        private final Map<RecordKey, String> unconfirmedBirths = new ConcurrentHashMap<>();

        @Override public boolean transactional() { return false; }

        @Override public void mayBeStored(WriteBehind.Write write) {
            if (write.payload() instanceof String payload) unconfirmedBirths.put(write.key(), payload);
        }

        @Override public void storeTogether(List<WriteBehind.Write> writes) {
            for (WriteBehind.Write write : writes) store(write);
        }

        @Override public boolean store(WriteBehind.Write write) {
            Path path = pathOf(write.key());
            if (write.deletes()) {
                try {
                    threads.writer().commit(() -> Files.deleteIfExists(path));
                } catch (Exception exception) {
                    throw new IllegalStateException("Failed removing state file " + path.getFileName(), exception);
                }
                return true;
            }
            String payload = (String) write.payload();
            if (write.mode() == WriteBehind.Mode.ENSURE && Files.exists(path)) return false;
            if (write.mode() == WriteBehind.Mode.CREATE && Files.exists(path)) {
                String existing = readStrictly(path);
                if (payload.equals(existing)) return false; // written before, and the answer was lost
                if (existing == null || !existing.equals(unconfirmedBirths.get(write.key()))) {
                    throw new IllegalStateException("Artifact identity already exists: " + write.key().id());
                }
            }
            writeAtomically(path, payload);
            return true;
        }
    }

    @Override
    public void saveArtifactProfile(Artifact artifact) {
        String key = artifact.getArtifactStorageKey();
        ArtifactStorageKeys.itemId(key);
        // Unchanged since it was stored: nothing to write, unless the file has disappeared, which the writer checks.
        threads.saveProfile(profileKey(key), ArtifactProfileCodec.encode(artifact), true);
    }

    @Override
    public void createArtifactProfile(Artifact artifact) {
        String key = artifact.getArtifactStorageKey();
        ArtifactStorageKeys.itemId(key);
        threads.save(new WriteBehind.Write(profileKey(key), ArtifactProfileCodec.encode(artifact), WriteBehind.Mode.CREATE));
    }

    @Override
    public Artifact loadArtifactProfile(String storageKey) {
        ArtifactStorageKeys.itemId(storageKey);
        String payload = read(profileKey(storageKey), "item-profile");
        return payload == null ? null : ArtifactProfileCodec.decode(storageKey, payload);
    }

    @Override public void saveEcologyState(String state) { threads.save(WriteBehind.Write.put(stateKey(ECOLOGY), state)); }
    @Override public String loadEcologyState() { return read(stateKey(ECOLOGY), "ecology-state"); }

    @Override public void saveMarks(String state) { threads.save(WriteBehind.Write.put(stateKey(MARKS), state)); }
    @Override public String loadMarks() { return read(stateKey(MARKS), "marks"); }

    @Override public void saveNicheState(String state) { threads.save(WriteBehind.Write.put(stateKey(NICHES), state)); }
    @Override public String loadNicheState() { return read(stateKey(NICHES), "niche-state"); }

    @Override public void saveLineageState(String lineageId, String state) { threads.save(WriteBehind.Write.put(lineageKey(lineageId), state)); }
    @Override public String loadLineageState(String lineageId) { return read(lineageKey(lineageId), "lineage"); }

    private String read(RecordKey key, String kind) {
        return (String) threads.read(key, kind, this::readFile);
    }

    private Object readFile(RecordKey key) {
        return readStrictly(pathOf(key));
    }

    /** Lineage ids are free text, so the file is named after a digest; the id itself is inside. */
    private Path lineageFile(String lineageId) {
        UUID name = UUID.nameUUIDFromBytes(lineageId.getBytes(StandardCharsets.UTF_8));
        return new File(playerDataDir.getParentFile(), "lineages/" + name + ".yml").toPath();
    }

    private String readStrictly(Path path) {
        if (!Files.exists(path)) return null;
        try { return Files.readString(path, StandardCharsets.UTF_8); }
        catch (IOException exception) { throw new IllegalStateException("Unreadable state file " + path.getFileName(), exception); }
    }

    private void writeAtomically(Path path, String payload) {
        Path temporary = null;
        try {
            Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".pending");
            Files.writeString(temporary, payload, StandardCharsets.UTF_8);
            // Without this a power loss can keep the rename but not the data, and leave an empty file in its place.
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            Path complete = temporary;
            // Temp file + atomic rename, so a crash mid-write leaves the previous complete file in place.
            threads.writer().commit(() -> Files.move(complete, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING));
        } catch (IOException exception) {
            throw new IllegalStateException("Failed writing state file " + path.getFileName(), exception);
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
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
        synchronized (state) {
            writeArtifactSection(state.yaml, artifact);
            state.yaml.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
            yamlText = state.yaml.saveToString();
        }
        threads.save(WriteBehind.Write.put(playerKey(playerId), yamlText));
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
        synchronized (state) {
            writeReputationSection(state.yaml, reputation);
            state.yaml.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
            yamlText = state.yaml.saveToString();
        }
        threads.save(WriteBehind.Write.put(playerKey(playerId), yamlText));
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
        threads.close();
    }

    /** A file that could not be written is kept by the writer; this has it tried again now. */
    @Override
    public void retryFailedWrites() {
        threads.writer().retryFailed();
    }

    @Override public boolean awaitWrites(long millis) { return threads.awaitWrites(millis); }
    @Override public void drain() { threads.drain(); }
    @Override public boolean writesFailing() { return threads.writer().failing() || threads.writer().stuck(); }
    @Override public String writeTrouble() { return threads.writer().trouble(); }
    @Override public void handOverTogether(Runnable saves) { threads.asOneBatch(saves); }
    @Override public void countStorageOn(Thread serverThread) { threads.counters().countOn(serverThread); }
    @Override public StorageCounters.Snapshot storageCounters() { return threads.snapshot(); }

    /** The player's file as text. It is parsed by whoever first uses it, on the server thread. */
    @Override
    public void prefetchPlayer(UUID playerId) {
        threads.fetchHere(playerKey(playerId), key -> readPlayerText(playerId));
    }

    @Override
    public CompletableFuture<Void> prefetchItems(Collection<String> storageKeys) {
        List<RecordKey> keys = new ArrayList<>();
        for (String storageKey : storageKeys) if (ArtifactStorageKeys.isItem(storageKey)) keys.add(profileKey(storageKey));
        return threads.fetch(keys, key -> {
            Object payload = readFile(key);
            // An item's abilities are built from what its lineage has learned, at its first use.
            String lineage = payload == null ? null : ArtifactProfileCodec.lineageOf((String) payload);
            if (lineage != null) threads.fetchHere(lineageKey(lineage), this::readFile);
            return payload;
        });
    }

    /** A memory bound only: a player whose newest state is not on disk yet is always kept. */
    private void trimCache(UUID requested) {
        if (cache.size() <= CACHED_PLAYERS) return;
        cache.keySet().removeIf(id -> !id.equals(requested) && !threads.writer().waiting(playerKey(id)));
    }

    int cachedPlayers() { return cache.size(); }

    private CachedPlayerState stateFor(UUID playerId) {
        trimCache(playerId);
        return cache.computeIfAbsent(playerId, id -> {
            String stored = (String) threads.read(playerKey(id), "player-file", key -> readPlayerText(id));
            if (stored == null) {
                // No record: start at the current format in memory. Reading must never write a file; one is
                // written only when state for this player is actually saved.
                YamlConfiguration fresh = new YamlConfiguration();
                fresh.set("dataVersion", PlayerDataFormat.CURRENT_DATA_VERSION);
                return new CachedPlayerState(fresh);
            }
            YamlConfiguration yaml = parsePlayer(id, stored);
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
        // Should it not be written, the writer keeps this text and tries again; the in-memory registry is retained.
        threads.save(WriteBehind.Write.put(stateKey(SPECIES), yaml.saveToString()));
    }

    @Override
    public SpeciesRegistrySnapshot loadSpeciesSnapshot() {
        File file = new File(playerDataDir.getParentFile(), SPECIES);
        String stored = read(stateKey(SPECIES), "species-registry");
        if (stored == null) {
            return null;
        }
        // Strict parse: loadConfiguration() would turn an unreadable file into an empty registry that the next save
        // writes over the real one.
        YamlConfiguration yaml = new YamlConfiguration();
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

    /** The player's file as it is stored, or null when there is none. Reads the disk; used by whoever needs it first. */
    private String readPlayerText(UUID playerId) {
        File file = fileFor(playerId);
        if (!file.exists()) {
            // Only a file that is known not to be there is absent. One that cannot be looked for, because its folder
            // cannot be read just now, must not be taken for a new player: the next save would replace the real file.
            if (Files.notExists(file.toPath())) return null;
            throw new PlayerStateLoadException(playerId, "Cannot tell whether player data file " + file.getName() + " exists", null);
        }
        try {
            // Decoded as the configuration loader always did: bytes that are not text become replacement characters.
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new PlayerStateLoadException(playerId, "Unreadable player data file " + file.getName() + ": " + ex.getMessage(), ex);
        }
    }

    private YamlConfiguration parsePlayer(UUID playerId, String stored) {
        YamlConfiguration yaml = new YamlConfiguration();
        // YamlConfiguration.loadConfiguration swallows parse errors and returns an empty config,
        // which would read as "no record" and later overwrite the unreadable file.
        try {
            yaml.loadFromString(stored);
        } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new PlayerStateLoadException(playerId, "Unreadable player data file " + fileFor(playerId).getName() + ": " + ex.getMessage(), ex);
        }
        return yaml;
    }

    private File fileFor(UUID playerId) {
        return new File(playerDataDir, playerId + ".yml");
    }

    private static final class CachedPlayerState {
        private final YamlConfiguration yaml;

        private CachedPlayerState(YamlConfiguration yaml) {
            this.yaml = yaml;
        }
    }
}
