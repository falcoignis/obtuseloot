package obtuseloot.persistence;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactArchetypeValidator;
import obtuseloot.artifacts.ArtifactSeedFactory;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.memory.ArtifactMemoryEvent;
import obtuseloot.names.ArtifactNameResolver;
import obtuseloot.names.ArtifactNaming;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.species.ArtifactSpecies;
import obtuseloot.species.SpeciesRegistrySnapshot;
import org.bukkit.plugin.Plugin;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * State in a database. Saving encodes on the calling thread and hands the record to the store's writer thread, which
 * stores it over a connection of its own; see {@link StorageThreads} for how reads stay correct meanwhile and
 * docs/threading.md for the whole of it.
 */
public class JdbcPlayerStateStore implements PlayerStateStore {
    public enum Dialect { SQLITE, MYSQL }
    private static final String ARTIFACT_COLUMNS = "player_uuid,artifact_seed,owner_uuid,persistence_origin_timestamp,identity_birth_timestamp,generated_name,naming_seed,true_name,root_form,naming_archetype,tone_profile,discovery_state,identity_tags_json,affinity_lexemes_json,epithet_seed,title_seed,item_category,archetype,evolution_path,drift_alignment,awakening_path,convergence_path,ability_branch_path,mutation_history,memory_influence,regulatory_profile,open_regulatory_gates,gate_candidate_pool,trigger_profile,mechanic_profile,utility_history,convergence_variant_id,convergence_identity_shape,convergence_lineage_trace,convergence_lore_trace,convergence_continuity_trace,convergence_expression_trace,convergence_memory_signature,awakening_variant_id,awakening_identity_shape,awakening_lineage_trace,awakening_lore_trace,awakening_continuity_trace,awakening_expression_trace,awakening_memory_signature,drift_level,total_drifts,last_drift_timestamp,latent_lineage,species_id,parent_species_id,species_compatibility_distance,instability_state,instability_expiry,seed_affinities_json,drift_bias_json,awakening_bias_json,awakening_gain_json,drift_history_json,lore_history_json,notable_events_json,awakening_traits_json";
    private static final List<String> ARTIFACT_COLUMN_NAMES = List.of(ARTIFACT_COLUMNS.split(","));
    private static final List<String> REPUTATION_COLUMN_NAMES = List.of("player_uuid", "precision_score", "brutality", "survival",
            "mobility", "chaos", "consistency", "kills", "boss_kills", "recent_kill_chain", "last_kill_timestamp",
            "last_combat_timestamp", "survival_streak", "utility_experience");
    private static final RecordKey SPECIES = new RecordKey(RecordKey.Kind.SPECIES, "registry");
    private final DatabaseManager database;
    private final ArtifactSeedFactory seedFactory = new ArtifactSeedFactory();
    private final Dialect dialect;
    private final StorageThreads threads;
    /** Item births whose commit failed without saying whether it took effect; see {@link #storePayload}. */
    private final Map<RecordKey, String> unconfirmedBirths = new ConcurrentHashMap<>();
    /** For tests: runs on the writing thread inside each transaction, after its statements and before its commit. */
    volatile Runnable beforeCommit = () -> { };

    public JdbcPlayerStateStore(DatabaseManager database, Plugin plugin, Dialect dialect) {
        this.database = database;
        this.dialect = dialect;
        this.threads = new StorageThreads(new DatabaseSink(), plugin == null ? Logger.getLogger("ObtuseLoot") : plugin.getLogger());
    }

    /** For tests of the writer through a real store. */
    StorageThreads threads() { return threads; }

    /** One row as it is stored: column name to value. Immutable, so it can wait for the writer and be decoded later. */
    record StoredRow(Map<String, Object> columns) {
        String getString(String column) {
            Object value = columns.get(column);
            return value == null ? null : value.toString();
        }

        long getLong(String column) {
            Object value = columns.get(column);
            if (value instanceof Number number) return number.longValue();
            if (value instanceof String text) {
                try { return Long.parseLong(text.trim()); }
                catch (NumberFormatException notWhole) { return (long) getDouble(column); }
            }
            return 0L; // as a driver reads NULL
        }

        int getInt(String column) { return (int) getLong(column); }

        double getDouble(String column) {
            Object value = columns.get(column);
            if (value instanceof Number number) return number.doubleValue();
            if (value instanceof String text) {
                try { return Double.parseDouble(text.trim()); }
                catch (NumberFormatException notANumber) { return 0.0D; }
            }
            return 0.0D;
        }
    }

    /** A player's artifact as its rows: the artifact row and how often each memory event was counted. */
    record ArtifactRecord(StoredRow row, Map<String, Integer> memories) { }

    /** Collects what {@link #bindArtifact} binds, in the order of {@link #ARTIFACT_COLUMNS}. */
    private static final class Values {
        private final Object[] at = new Object[ARTIFACT_COLUMN_NAMES.size()];
        void setString(int index, String value) { at[index - 1] = value; }
        void setLong(int index, long value) { at[index - 1] = value; }
        void setInt(int index, int value) { at[index - 1] = value; }
        void setDouble(int index, double value) { at[index - 1] = value; }
    }

    private static StoredRow row(List<String> names, Object[] values) {
        Map<String, Object> columns = new HashMap<>();
        for (int index = 0; index < names.size(); index++) columns.put(names.get(index), values[index]);
        return new StoredRow(Collections.unmodifiableMap(columns));
    }

    private static StoredRow row(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        Map<String, Object> columns = new HashMap<>();
        for (int index = 1; index <= meta.getColumnCount(); index++) {
            columns.put(meta.getColumnLabel(index).toLowerCase(Locale.ROOT), rs.getObject(index));
        }
        return new StoredRow(Collections.unmodifiableMap(columns));
    }

    private static void bind(PreparedStatement ps, List<String> names, StoredRow row) throws SQLException {
        for (int index = 0; index < names.size(); index++) {
            Object value = row.columns().get(names.get(index));
            if (value instanceof Long whole) ps.setLong(index + 1, whole);
            else if (value instanceof Integer whole) ps.setInt(index + 1, whole);
            else if (value instanceof Double real) ps.setDouble(index + 1, real);
            else ps.setString(index + 1, (String) value);
        }
    }

    private static RecordKey profileKey(String storageKey) { return new RecordKey(RecordKey.Kind.ITEM_PROFILE, storageKey); }
    private static RecordKey stateKey(String name) { return new RecordKey(RecordKey.Kind.STATE, name); }
    private static RecordKey lineageKey(String lineageId) { return new RecordKey(RecordKey.Kind.LINEAGE, lineageId); }
    private static RecordKey artifactKey(UUID playerId) { return new RecordKey(RecordKey.Kind.PLAYER_ARTIFACT, playerId.toString()); }
    private static RecordKey reputationKey(UUID playerId) { return new RecordKey(RecordKey.Kind.PLAYER_REPUTATION, playerId.toString()); }

    private static String tableOf(RecordKey key) {
        return switch (key.kind()) {
            case ITEM_PROFILE -> "artifact_profiles";
            case STATE -> "ecology_state";
            case LINEAGE -> "lineage_state";
            default -> throw new IllegalStateException("Not a payload record: " + key);
        };
    }

    private static String keyColumnOf(RecordKey key) {
        return switch (key.kind()) {
            case ITEM_PROFILE -> "storage_key";
            case STATE -> "state_key";
            case LINEAGE -> "lineage_id";
            default -> throw new IllegalStateException("Not a payload record: " + key);
        };
    }

    /** A read that failed, carried out of a place that cannot throw SQLException. */
    private static final class ReadFailed extends RuntimeException {
        ReadFailed(SQLException cause) { super(cause.getMessage(), cause); }
    }

    /** Where the writer thread puts records. Every call is one transaction on the writer's own connection. */
    private final class DatabaseSink implements WriteBehind.Sink {
        @Override public boolean transactional() { return true; }

        @Override public void storeTogether(List<WriteBehind.Write> writes) {
            try {
                inTransaction(writes);
            } catch (SQLException exception) {
                throw new IllegalStateException("Failed saving records together", exception);
            }
        }

        @Override public boolean store(WriteBehind.Write write) {
            try {
                inTransaction(List.of(write));
                return true;
            } catch (SQLException exception) {
                throw failure(write.key(), exception);
            }
        }

        @Override public void mayBeStored(WriteBehind.Write write) {
            if (write.payload() instanceof String payload) unconfirmedBirths.put(write.key(), payload);
        }
    }

    private void inTransaction(List<WriteBehind.Write> writes) throws SQLException {
        Connection opened;
        try {
            opened = database.openWriterConnection();
        } catch (SQLException unreachable) {
            throw new WriteBehind.Unavailable("The database cannot be reached: " + unreachable.getMessage(), unreachable);
        }
        try (Connection connection = opened) {
            connection.setAutoCommit(false);
            for (WriteBehind.Write write : writes) apply(connection, write);
            beforeCommit.run();
            try {
                threads.writer().commit(connection::commit);
            } catch (SQLException unconfirmed) {
                for (WriteBehind.Write write : writes) {
                    if (write.mode() == WriteBehind.Mode.CREATE && !write.deletes()) unconfirmedBirths.put(write.key(), (String) write.payload());
                }
                throw unconfirmed;
            } catch (RuntimeException refused) {
                throw refused;
            } catch (Exception other) {
                throw new IllegalStateException(other.getMessage(), other);
            }
            for (WriteBehind.Write write : writes) if (write.mode() == WriteBehind.Mode.CREATE) unconfirmedBirths.remove(write.key());
        }
    }

    private void apply(Connection connection, WriteBehind.Write write) throws SQLException {
        RecordKey key = write.key();
        switch (key.kind()) {
            case ITEM_PROFILE, STATE, LINEAGE -> storePayload(connection, write);
            case PLAYER_ARTIFACT -> storeArtifact(connection, UUID.fromString(key.id()), (ArtifactRecord) write.payload());
            case PLAYER_REPUTATION -> storeReputation(connection, UUID.fromString(key.id()), (StoredRow) write.payload());
            case SPECIES -> storeSpecies(connection, (SpeciesRegistrySnapshot) write.payload());
            default -> throw new IllegalStateException("Not a database record: " + key);
        }
    }

    private RuntimeException failure(RecordKey key, SQLException exception) {
        return switch (key.kind()) {
            case PLAYER_ARTIFACT -> new PlayerStateSaveException(UUID.fromString(key.id()),
                    "SQL saveArtifact failed for " + key.id() + ": " + exception.getMessage(), exception);
            case PLAYER_REPUTATION -> new PlayerStateSaveException(UUID.fromString(key.id()),
                    "SQL saveReputation failed for " + key.id() + ": " + exception.getMessage(), exception);
            // The transaction never committed, so the stored registry is unchanged; the in-memory one is retained.
            case SPECIES -> new IllegalStateException("SQL saveSpeciesSnapshot failed: " + exception.getMessage(), exception);
            default -> new IllegalStateException("Failed saving " + tableOf(key) + " record " + key.id(), exception);
        };
    }

    @Override
    public void saveArtifactProfile(Artifact artifact) {
        String key = artifact.getArtifactStorageKey();
        ArtifactStorageKeys.itemId(key);
        threads.saveProfile(profileKey(key), ArtifactProfileCodec.encode(artifact), false);
    }

    @Override
    public void createArtifactProfile(Artifact artifact) {
        String key = artifact.getArtifactStorageKey();
        ArtifactStorageKeys.itemId(key);
        threads.save(new WriteBehind.Write(profileKey(key), ArtifactProfileCodec.encode(artifact), WriteBehind.Mode.CREATE));
    }

    /**
     * Whatever is saved inside {@code writes} goes to the writer as one batch, which it stores as one transaction.
     * True means handed over. If the transaction cannot be kept, the writer stores its records one by one, so that a
     * record that cannot be written holds up only itself, and keeps that one for another attempt. If {@code writes}
     * throws, nothing of it was handed over.
     */
    @Override
    public boolean inOneTransaction(Runnable writes) {
        threads.asOneTransaction(writes);
        return true;
    }

    @Override
    public Artifact loadArtifactProfile(String storageKey) {
        ArtifactStorageKeys.itemId(storageKey);
        String payload = loadPayload(profileKey(storageKey), "item-profile");
        return payload == null ? null : ArtifactProfileCodec.decode(storageKey, payload);
    }

    @Override public void saveEcologyState(String state) { threads.save(WriteBehind.Write.put(stateKey("local-inheritance"), state)); }
    @Override public String loadEcologyState() { return loadPayload(stateKey("local-inheritance"), "ecology-state"); }

    @Override public void saveMarks(String state) { threads.save(WriteBehind.Write.put(stateKey("marks"), state)); }
    @Override public String loadMarks() { return loadPayload(stateKey("marks"), "marks"); }
    @Override public void saveNicheState(String state) { threads.save(WriteBehind.Write.put(stateKey("niches"), state)); }
    @Override public String loadNicheState() { return loadPayload(stateKey("niches"), "niche-state"); }
    @Override public void saveLineageState(String lineageId, String state) { threads.save(WriteBehind.Write.put(lineageKey(lineageId), state)); }
    @Override public String loadLineageState(String lineageId) { return loadPayload(lineageKey(lineageId), "lineage"); }

    @Override public void flushPendingWrites() { threads.close(); }
    /** A record that could not be stored is kept by the writer; this has it tried again now. */
    @Override public void retryFailedWrites() { threads.writer().retryFailed(); }
    @Override public boolean awaitWrites(long millis) { return threads.awaitWrites(millis); }
    @Override public void drain() { threads.drain(); }
    @Override public boolean writesFailing() { return threads.writer().failing() || threads.writer().stuck(); }
    @Override public String writeTrouble() { return threads.writer().trouble(); }
    @Override public void handOverTogether(Runnable saves) { threads.asOneBatch(saves); }
    @Override public void countStorageOn(Thread serverThread) { threads.counters().countOn(serverThread); }
    @Override public StorageCounters.Snapshot storageCounters() { return threads.snapshot(); }

    /** The player's artifact and reputation rows, as stored. They are decoded by whoever first uses them. */
    @Override
    public void prefetchPlayer(UUID playerId) {
        threads.fetchHere(artifactKey(playerId), key -> readArtifactRecord(playerId, true));
        threads.fetchHere(reputationKey(playerId), key -> readRow("SELECT * FROM reputation WHERE player_uuid=?", playerId.toString(), true));
    }

    @Override
    public CompletableFuture<Void> prefetchItems(Collection<String> storageKeys) {
        List<RecordKey> keys = new ArrayList<>();
        for (String storageKey : storageKeys) if (ArtifactStorageKeys.isItem(storageKey)) keys.add(profileKey(storageKey));
        return threads.fetch(keys, key -> {
            String payload = readPayload(key, true);
            // An item's abilities are built from what its lineage has learned, at its first use.
            String lineage = payload == null ? null : ArtifactProfileCodec.lineageOf(payload);
            if (lineage != null) threads.fetchHere(lineageKey(lineage), lineageRecord -> readPayload(lineageRecord, true));
            return payload;
        });
    }

    /** The server thread reads over the connection kept for readers; reading ahead has a connection of its own. */
    private Connection openForReading(boolean ahead) throws SQLException {
        return ahead ? database.openLoaderConnection() : database.openConnection();
    }

    private void storePayload(Connection connection, WriteBehind.Write write) throws SQLException {
        RecordKey key = write.key();
        String table = tableOf(key);
        String keyColumn = keyColumnOf(key);
        if (write.deletes()) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM " + table + " WHERE " + keyColumn + "=?")) {
                ps.setString(1, key.id()); ps.executeUpdate();
            }
            return;
        }
        String payload = (String) write.payload();
        if (write.mode() == WriteBehind.Mode.CREATE) {
            // A new item's record must never replace another one's. The same payload is this birth, stored by an
            // attempt whose answer was lost; so is the payload of a commit that failed without saying what it did.
            String existing = selectPayload(connection, table, keyColumn, key.id());
            if (existing != null) {
                if (existing.equals(payload)) return;
                if (!existing.equals(unconfirmedBirths.get(key))) {
                    throw new IllegalStateException("Artifact identity already exists: " + key.id());
                }
            }
        }
        String sql = "INSERT INTO " + table + "(" + keyColumn + ",payload) VALUES (?,?)" + (dialect == Dialect.MYSQL
                ? " ON DUPLICATE KEY UPDATE payload=VALUES(payload)"
                : " ON CONFLICT(" + keyColumn + ") DO UPDATE SET payload=excluded.payload");
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key.id()); ps.setString(2, payload); ps.executeUpdate();
        }
    }

    private static String selectPayload(Connection connection, String table, String keyColumn, String key) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT payload FROM " + table + " WHERE " + keyColumn + "=?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : null; }
        }
    }

    private String loadPayload(RecordKey key, String kind) {
        return (String) threads.read(key, kind, stored -> readPayload(stored, false));
    }

    private String readPayload(RecordKey key, boolean ahead) {
        try (Connection connection = openForReading(ahead)) {
            return selectPayload(connection, tableOf(key), keyColumnOf(key), key.id());
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed loading " + tableOf(key) + " record " + key.id(), exception);
        }
    }

    @Override
    public void saveArtifact(UUID playerId, Artifact artifact) {
        artifact.refreshNamingProjection();
        Values values = new Values();
        bindArtifact(values, playerId, artifact);
        Map<String, Integer> memories = new LinkedHashMap<>();
        for (Map.Entry<ArtifactMemoryEvent, Integer> entry : artifact.getMemory().snapshot().entrySet()) {
            memories.put(entry.getKey().name(), entry.getValue());
        }
        threads.save(WriteBehind.Write.put(artifactKey(playerId),
                new ArtifactRecord(row(ARTIFACT_COLUMN_NAMES, values.at), Collections.unmodifiableMap(memories))));
    }

    private void storeArtifact(Connection connection, UUID playerId, ArtifactRecord record) throws SQLException {
        if (record == null) {
            for (String table : List.of("artifact_memories", "artifact_mutations", "artifacts")) {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM " + table + " WHERE player_uuid=?")) {
                    ps.setString(1, playerId.toString()); ps.executeUpdate();
                }
            }
            return;
        }
        upsertPlayer(connection, playerId);
        try (PreparedStatement ps = connection.prepareStatement(artifactUpsertSql())) {
            bind(ps, ARTIFACT_COLUMN_NAMES, record.row());
            ps.executeUpdate();
        }
        try (PreparedStatement memDelete = connection.prepareStatement("DELETE FROM artifact_memories WHERE player_uuid=?")) {
            memDelete.setString(1, playerId.toString());
            memDelete.executeUpdate();
        }
        try (PreparedStatement memInsert = connection.prepareStatement("INSERT INTO artifact_memories(player_uuid,event_key,event_count) VALUES (?,?,?)")) {
            for (Map.Entry<String, Integer> entry : record.memories().entrySet()) {
                memInsert.setString(1, playerId.toString());
                memInsert.setString(2, entry.getKey());
                memInsert.setInt(3, entry.getValue());
                memInsert.addBatch();
            }
            memInsert.executeBatch();
        }
        try (PreparedStatement mut = connection.prepareStatement(mutationUpsertSql())) {
            mut.setString(1, playerId.toString());
            mut.setString(2, record.row().getString("mutation_history"));
            mut.executeUpdate();
        }
    }

    private ArtifactRecord readArtifactRecord(UUID playerId, boolean ahead) {
        try (Connection connection = openForReading(ahead);
             PreparedStatement ps = connection.prepareStatement("SELECT * FROM artifacts WHERE player_uuid=?")) {
            ps.setString(1, playerId.toString());
            StoredRow row;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                row = row(rs);
            }
            Map<String, Integer> memories = new LinkedHashMap<>();
            try (PreparedStatement memPs = connection.prepareStatement("SELECT event_key,event_count FROM artifact_memories WHERE player_uuid=?")) {
                memPs.setString(1, playerId.toString());
                try (ResultSet mem = memPs.executeQuery()) {
                    while (mem.next()) memories.put(mem.getString("event_key"), mem.getInt("event_count"));
                }
            }
            return new ArtifactRecord(row, Collections.unmodifiableMap(memories));
        } catch (SQLException exception) {
            throw new ReadFailed(exception);
        }
    }

    private StoredRow readRow(String sql, String key, boolean ahead) {
        try (Connection connection = openForReading(ahead); PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? row(rs) : null; }
        } catch (SQLException exception) {
            throw new ReadFailed(exception);
        }
    }

    private static Throwable causeOf(Exception failure) {
        return failure instanceof ReadFailed read ? read.getCause() : failure;
    }

    @Override
    public Artifact loadArtifact(UUID playerId) {
        try {
            ArtifactRecord record = (ArtifactRecord) threads.read(artifactKey(playerId), "player-artifact", key -> readArtifactRecord(playerId, false));
            if (record == null) return null;
            StoredRow rs = record.row();
            EquipmentArchetype archetype = requirePersistedItemCategory(rs.getString("item_category"), playerId);
            Artifact artifact = new Artifact(playerId, archetype);
            artifact.setOwnerId(UUID.fromString(rs.getString("owner_uuid")));
            artifact.setPersistenceOriginTimestamp(rs.getLong("persistence_origin_timestamp"));
            artifact.setIdentityBirthTimestamp(rs.getLong("identity_birth_timestamp"));
            artifact.setArtifactSeed(rs.getLong("artifact_seed"));
            seedFactory.applySeedProfile(artifact, artifact.getArtifactSeed());
            applyPersistedSeedAffinities(rs.getString("seed_affinities_json"), artifact);
            ArtifactNaming naming = ArtifactNameResolver.initialize(artifact);
            naming.setNamingSeed(rs.getLong("naming_seed") == 0L ? naming.getNamingSeed() : rs.getLong("naming_seed"));
            naming.setTrueName(rs.getString("true_name"));
            naming.setEpithetSeed(rs.getInt("epithet_seed") == 0 ? naming.getEpithetSeed() : rs.getInt("epithet_seed"));
            naming.setTitleSeed(rs.getInt("title_seed") == 0 ? naming.getTitleSeed() : rs.getInt("title_seed"));
            ArtifactNameResolver.refresh(artifact, naming);
            ArtifactNameResolver.restoreName(naming, rs.getString("generated_name"));
            artifact.setNaming(naming);
            artifact.setArchetypePath(nullToDefault(rs.getString("archetype"), "unformed"));
            artifact.setEvolutionPath(nullToDefault(rs.getString("evolution_path"), "base"));
            artifact.setDriftAlignment(nullToDefault(rs.getString("drift_alignment"), "stable"));
            artifact.setAwakeningPath(nullToDefault(rs.getString("awakening_path"), "dormant"));
            artifact.setConvergencePath(nullToDefault(rs.getString("convergence_path"), "none"));
            artifact.setLastAbilityBranchPath(nullToDefault(rs.getString("ability_branch_path"), "[]"));
            artifact.setLastMutationHistory(nullToDefault(rs.getString("mutation_history"), "[]"));
            artifact.setLastMemoryInfluence(nullToDefault(rs.getString("memory_influence"), "none"));
            artifact.setLastRegulatoryProfile(nullToDefault(rs.getString("regulatory_profile"), "[]"));
            artifact.setLastOpenRegulatoryGates(nullToDefault(rs.getString("open_regulatory_gates"), ""));
            artifact.setLastGateCandidatePool(nullToDefault(rs.getString("gate_candidate_pool"), "0->0"));
            artifact.setLastTriggerProfile(nullToDefault(rs.getString("trigger_profile"), ""));
            artifact.setLastMechanicProfile(nullToDefault(rs.getString("mechanic_profile"), ""));
            artifact.setLastUtilityHistory(nullToDefault(rs.getString("utility_history"), ""));
            artifact.setConvergenceVariantId(nullToDefault(rs.getString("convergence_variant_id"), "none"));
            artifact.setConvergenceIdentityShape(nullToDefault(rs.getString("convergence_identity_shape"), "none"));
            artifact.setConvergenceLineageTrace(nullToDefault(rs.getString("convergence_lineage_trace"), "none"));
            artifact.setConvergenceLoreTrace(nullToDefault(rs.getString("convergence_lore_trace"), "none"));
            artifact.setConvergenceContinuityTrace(nullToDefault(rs.getString("convergence_continuity_trace"), "none"));
            artifact.setConvergenceExpressionTrace(nullToDefault(rs.getString("convergence_expression_trace"), "none"));
            artifact.setConvergenceMemorySignature(nullToDefault(rs.getString("convergence_memory_signature"), "none"));
            artifact.setAwakeningVariantId(nullToDefault(rs.getString("awakening_variant_id"), "none"));
            artifact.setAwakeningIdentityShape(nullToDefault(rs.getString("awakening_identity_shape"), "none"));
            artifact.setAwakeningLineageTrace(nullToDefault(rs.getString("awakening_lineage_trace"), "none"));
            artifact.setAwakeningLoreTrace(nullToDefault(rs.getString("awakening_lore_trace"), "none"));
            artifact.setAwakeningContinuityTrace(nullToDefault(rs.getString("awakening_continuity_trace"), "none"));
            artifact.setAwakeningExpressionTrace(nullToDefault(rs.getString("awakening_expression_trace"), "none"));
            artifact.setAwakeningMemorySignature(nullToDefault(rs.getString("awakening_memory_signature"), "none"));
            artifact.setDriftLevel(rs.getInt("drift_level"));
            artifact.setTotalDrifts(rs.getInt("total_drifts"));
            artifact.setLastDriftTimestamp(rs.getLong("last_drift_timestamp"));
            artifact.setLatentLineage(nullToDefault(rs.getString("latent_lineage"), "unassigned"));
            artifact.setSpeciesId(nullToDefault(rs.getString("species_id"), "unspeciated"));
            artifact.setParentSpeciesId(nullToDefault(rs.getString("parent_species_id"), "none"));
            artifact.setLastSpeciesCompatibilityDistance(rs.getDouble("species_compatibility_distance"));
            artifact.setInstabilityState(nullToDefault(rs.getString("instability_state"), "none"), rs.getLong("instability_expiry"));
            decodeMap(rs.getString("drift_bias_json"), artifact.getDriftBiasAdjustments());
            decodeMap(rs.getString("awakening_bias_json"), artifact.getAwakeningBiasAdjustments());
            decodeMap(rs.getString("awakening_gain_json"), artifact.getAwakeningGainMultipliers());
            artifact.getDriftHistory().addAll(decodeList(rs.getString("drift_history_json")));
            artifact.getLoreHistory().addAll(decodeList(rs.getString("lore_history_json")));
            artifact.getNotableEvents().addAll(decodeList(rs.getString("notable_events_json")));
            artifact.getAwakeningTraits().addAll(decodeList(rs.getString("awakening_traits_json")));
            for (Map.Entry<String, Integer> memory : record.memories().entrySet()) {
                ArtifactMemoryEvent event = ArtifactMemoryEvent.valueOf(memory.getKey());
                for (int i = 0; i < memory.getValue(); i++) artifact.getMemory().record(event);
            }
            artifact.refreshNamingProjection();
            return artifact;
        } catch (Exception ex) {
            // Never report a failed read as "no record": the caller would regenerate and later overwrite the real row.
            throw new PlayerStateLoadException(playerId, "SQL loadArtifact failed for " + playerId + ": " + ex.getMessage(), causeOf(ex));
        }
    }

    @Override
    public void saveReputation(UUID playerId, ArtifactReputation rep) {
        Object[] values = {playerId.toString(), rep.getPrecision(), rep.getBrutality(), rep.getSurvival(),
                rep.getMobility(), rep.getChaos(), rep.getConsistency(), rep.getKills(), rep.getBossKills(), rep.getRecentKillChain(),
                rep.getLastKillTimestamp(), rep.getLastCombatTimestamp(), rep.getSurvivalStreak(), rep.encodeUtilityExperience()};
        threads.save(WriteBehind.Write.put(reputationKey(playerId), row(REPUTATION_COLUMN_NAMES, values)));
    }

    private void storeReputation(Connection connection, UUID playerId, StoredRow row) throws SQLException {
        if (row == null) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM reputation WHERE player_uuid=?")) {
                ps.setString(1, playerId.toString()); ps.executeUpdate();
            }
            return;
        }
        upsertPlayer(connection, playerId);
        try (PreparedStatement ps = connection.prepareStatement(reputationUpsertSql())) {
            bind(ps, REPUTATION_COLUMN_NAMES, row);
            ps.executeUpdate();
        }
    }

    @Override
    public ArtifactReputation loadReputation(UUID playerId) {
        try {
            StoredRow rs = (StoredRow) threads.read(reputationKey(playerId), "player-reputation",
                    key -> readRow("SELECT * FROM reputation WHERE player_uuid=?", playerId.toString(), false));
            if (rs == null) return null;
            ArtifactReputation rep = new ArtifactReputation();
            rep.setPrecision(rs.getInt("precision_score")); rep.setBrutality(rs.getInt("brutality")); rep.setSurvival(rs.getInt("survival"));
            rep.setMobility(rs.getInt("mobility")); rep.setChaos(rs.getInt("chaos")); rep.setConsistency(rs.getInt("consistency"));
            rep.setKills(rs.getInt("kills")); rep.setBossKills(rs.getInt("boss_kills")); rep.setRecentKillChain(rs.getInt("recent_kill_chain"));
            rep.setLastKillTimestamp(rs.getLong("last_kill_timestamp")); rep.setLastCombatTimestamp(rs.getLong("last_combat_timestamp")); rep.setSurvivalStreak(rs.getInt("survival_streak"));
            rep.restoreUtilityExperience(rs.getString("utility_experience"));
            return rep;
        } catch (Exception ex) {
            throw new PlayerStateLoadException(playerId, "SQL loadReputation failed for " + playerId + ": " + ex.getMessage(), causeOf(ex));
        }
    }

    private void upsertPlayer(Connection connection, UUID playerId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(playerUpsertSql())) {
            ps.setString(1, playerId.toString());
            ps.setLong(2, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    private EquipmentArchetype requirePersistedItemCategory(String rawCategory, UUID playerId) {
        if (rawCategory == null || rawCategory.isBlank()) {
            throw new IllegalStateException("[Persistence] Missing artifact item_category for " + playerId);
        }
        return ArtifactArchetypeValidator.requireValidArchetype(rawCategory, "[Persistence] artifact item_category for " + playerId);
    }

    private String playerUpsertSql() { return dialect == Dialect.MYSQL
            ? "INSERT INTO players(player_uuid,updated_at) VALUES (?,?) ON DUPLICATE KEY UPDATE updated_at=VALUES(updated_at)"
            : "INSERT INTO players(player_uuid,updated_at) VALUES (?,?) ON CONFLICT(player_uuid) DO UPDATE SET updated_at=excluded.updated_at"; }

    @Override
    public void saveSpeciesSnapshot(SpeciesRegistrySnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        // A copy of its own, so that nothing the server thread still changes is read by the writer.
        threads.save(WriteBehind.Write.put(SPECIES, new SpeciesRegistrySnapshot(snapshot.speciesById(), snapshot.lineageRoots())));
    }

    private void storeSpecies(Connection connection, SpeciesRegistrySnapshot snapshot) throws SQLException {
        try (PreparedStatement clearA = connection.prepareStatement("DELETE FROM species_registry");
             PreparedStatement clearB = connection.prepareStatement("DELETE FROM lineage_species_roots")) {
            clearA.executeUpdate();
            clearB.executeUpdate();
        }
        if (snapshot == null) return;
        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO species_registry(species_id,parent_species_id,origin_lineage_id,created_at,created_generation,divergence_snapshot,tendency_profile) VALUES (?,?,?,?,?,?,?)")) {
            for (ArtifactSpecies species : snapshot.speciesById().values()) {
                insert.setString(1, species.speciesId());
                insert.setString(2, species.parentSpeciesId());
                insert.setString(3, species.originLineageId());
                insert.setLong(4, species.createdAtEpochMs());
                insert.setInt(5, species.createdGeneration());
                insert.setString(6, encodeMap(species.divergenceSnapshot()));
                insert.setString(7, encodeMap(species.tendencyProfile()));
                insert.addBatch();
            }
            insert.executeBatch();
        }
        try (PreparedStatement insertRoot = connection.prepareStatement("INSERT INTO lineage_species_roots(lineage_id,root_species_id) VALUES (?,?)")) {
            for (Map.Entry<String, String> e : snapshot.lineageRoots().entrySet()) {
                insertRoot.setString(1, e.getKey());
                insertRoot.setString(2, e.getValue());
                insertRoot.addBatch();
            }
            insertRoot.executeBatch();
        }
    }

    @Override
    public SpeciesRegistrySnapshot loadSpeciesSnapshot() {
        SpeciesRegistrySnapshot stored = (SpeciesRegistrySnapshot) threads.read(SPECIES, "species-registry", key -> readSpecies());
        // Without one, its removal is what waits to be written: both tables will be empty.
        return stored == null ? new SpeciesRegistrySnapshot(Map.of(), Map.of())
                : new SpeciesRegistrySnapshot(stored.speciesById(), stored.lineageRoots());
    }

    private SpeciesRegistrySnapshot readSpecies() {
        Map<String, ArtifactSpecies> species = new java.util.LinkedHashMap<>();
        Map<String, String> roots = new java.util.LinkedHashMap<>();
        try (Connection connection = database.openConnection()) {
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM species_registry");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Double> divergence = new java.util.LinkedHashMap<>();
                    Map<String, Double> tendency = new java.util.LinkedHashMap<>();
                    decodeMap(rs.getString("divergence_snapshot"), divergence);
                    decodeMap(rs.getString("tendency_profile"), tendency);
                    String id = rs.getString("species_id");
                    species.put(id, new ArtifactSpecies(id,
                            nullToDefault(rs.getString("parent_species_id"), "none"),
                            nullToDefault(rs.getString("origin_lineage_id"), "unknown"),
                            rs.getLong("created_at"),
                            rs.getInt("created_generation"),
                            divergence,
                            tendency));
                }
            }
            try (PreparedStatement ps = connection.prepareStatement("SELECT lineage_id, root_species_id FROM lineage_species_roots");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roots.put(rs.getString("lineage_id"), rs.getString("root_species_id"));
                }
            }
        } catch (SQLException ex) {
            // Never report a failed read as "no registry": the next save would delete the real rows.
            throw new IllegalStateException("SQL loadSpeciesSnapshot failed: " + ex.getMessage(), ex);
        }
        return new SpeciesRegistrySnapshot(species, roots);
    }

    private String mutationUpsertSql() { return dialect == Dialect.MYSQL
            ? "INSERT INTO artifact_mutations(player_uuid,mutation_history) VALUES (?,?) ON DUPLICATE KEY UPDATE mutation_history=VALUES(mutation_history)"
            : "INSERT INTO artifact_mutations(player_uuid,mutation_history) VALUES (?,?) ON CONFLICT(player_uuid) DO UPDATE SET mutation_history=excluded.mutation_history"; }
    private String reputationUpsertSql() { return dialect == Dialect.MYSQL
            ? "INSERT INTO reputation(player_uuid,precision_score,brutality,survival,mobility,chaos,consistency,kills,boss_kills,recent_kill_chain,last_kill_timestamp,last_combat_timestamp,survival_streak,utility_experience) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE precision_score=VALUES(precision_score), brutality=VALUES(brutality), survival=VALUES(survival), mobility=VALUES(mobility), chaos=VALUES(chaos), consistency=VALUES(consistency), kills=VALUES(kills), boss_kills=VALUES(boss_kills), recent_kill_chain=VALUES(recent_kill_chain), last_kill_timestamp=VALUES(last_kill_timestamp), last_combat_timestamp=VALUES(last_combat_timestamp), survival_streak=VALUES(survival_streak), utility_experience=VALUES(utility_experience)"
            : "INSERT INTO reputation(player_uuid,precision_score,brutality,survival,mobility,chaos,consistency,kills,boss_kills,recent_kill_chain,last_kill_timestamp,last_combat_timestamp,survival_streak,utility_experience) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(player_uuid) DO UPDATE SET precision_score=excluded.precision_score, brutality=excluded.brutality, survival=excluded.survival, mobility=excluded.mobility, chaos=excluded.chaos, consistency=excluded.consistency, kills=excluded.kills, boss_kills=excluded.boss_kills, recent_kill_chain=excluded.recent_kill_chain, last_kill_timestamp=excluded.last_kill_timestamp, last_combat_timestamp=excluded.last_combat_timestamp, survival_streak=excluded.survival_streak, utility_experience=excluded.utility_experience"; }
    private String artifactUpsertSql() {
        String columns = ARTIFACT_COLUMNS;
        String placeholders = java.util.stream.IntStream.range(0, columns.split(",").length)
                .mapToObj(i -> "?")
                .collect(Collectors.joining(","));
        return dialect == Dialect.MYSQL
                ? "INSERT INTO artifacts(" + columns + ") VALUES (" + placeholders + ") ON DUPLICATE KEY UPDATE artifact_seed=VALUES(artifact_seed),owner_uuid=VALUES(owner_uuid),persistence_origin_timestamp=VALUES(persistence_origin_timestamp),identity_birth_timestamp=VALUES(identity_birth_timestamp),generated_name=VALUES(generated_name),naming_seed=VALUES(naming_seed),true_name=VALUES(true_name),root_form=VALUES(root_form),naming_archetype=VALUES(naming_archetype),tone_profile=VALUES(tone_profile),discovery_state=VALUES(discovery_state),identity_tags_json=VALUES(identity_tags_json),affinity_lexemes_json=VALUES(affinity_lexemes_json),epithet_seed=VALUES(epithet_seed),title_seed=VALUES(title_seed),item_category=VALUES(item_category),archetype=VALUES(archetype),evolution_path=VALUES(evolution_path),drift_alignment=VALUES(drift_alignment),awakening_path=VALUES(awakening_path),convergence_path=VALUES(convergence_path),ability_branch_path=VALUES(ability_branch_path),mutation_history=VALUES(mutation_history),memory_influence=VALUES(memory_influence),regulatory_profile=VALUES(regulatory_profile),open_regulatory_gates=VALUES(open_regulatory_gates),gate_candidate_pool=VALUES(gate_candidate_pool),trigger_profile=VALUES(trigger_profile),mechanic_profile=VALUES(mechanic_profile),utility_history=VALUES(utility_history),convergence_variant_id=VALUES(convergence_variant_id),convergence_identity_shape=VALUES(convergence_identity_shape),convergence_lineage_trace=VALUES(convergence_lineage_trace),convergence_lore_trace=VALUES(convergence_lore_trace),convergence_continuity_trace=VALUES(convergence_continuity_trace),convergence_expression_trace=VALUES(convergence_expression_trace),convergence_memory_signature=VALUES(convergence_memory_signature),awakening_variant_id=VALUES(awakening_variant_id),awakening_identity_shape=VALUES(awakening_identity_shape),awakening_lineage_trace=VALUES(awakening_lineage_trace),awakening_lore_trace=VALUES(awakening_lore_trace),awakening_continuity_trace=VALUES(awakening_continuity_trace),awakening_expression_trace=VALUES(awakening_expression_trace),awakening_memory_signature=VALUES(awakening_memory_signature),drift_level=VALUES(drift_level),total_drifts=VALUES(total_drifts),last_drift_timestamp=VALUES(last_drift_timestamp),latent_lineage=VALUES(latent_lineage),species_id=VALUES(species_id),parent_species_id=VALUES(parent_species_id),species_compatibility_distance=VALUES(species_compatibility_distance),instability_state=VALUES(instability_state),instability_expiry=VALUES(instability_expiry),seed_affinities_json=VALUES(seed_affinities_json),drift_bias_json=VALUES(drift_bias_json),awakening_bias_json=VALUES(awakening_bias_json),awakening_gain_json=VALUES(awakening_gain_json),drift_history_json=VALUES(drift_history_json),lore_history_json=VALUES(lore_history_json),notable_events_json=VALUES(notable_events_json),awakening_traits_json=VALUES(awakening_traits_json)"
                : "INSERT INTO artifacts(" + columns + ") VALUES (" + placeholders + ") ON CONFLICT(player_uuid) DO UPDATE SET artifact_seed=excluded.artifact_seed,owner_uuid=excluded.owner_uuid,persistence_origin_timestamp=excluded.persistence_origin_timestamp,identity_birth_timestamp=excluded.identity_birth_timestamp,generated_name=excluded.generated_name,naming_seed=excluded.naming_seed,true_name=excluded.true_name,root_form=excluded.root_form,naming_archetype=excluded.naming_archetype,tone_profile=excluded.tone_profile,discovery_state=excluded.discovery_state,identity_tags_json=excluded.identity_tags_json,affinity_lexemes_json=excluded.affinity_lexemes_json,epithet_seed=excluded.epithet_seed,title_seed=excluded.title_seed,item_category=excluded.item_category,archetype=excluded.archetype,evolution_path=excluded.evolution_path,drift_alignment=excluded.drift_alignment,awakening_path=excluded.awakening_path,convergence_path=excluded.convergence_path,ability_branch_path=excluded.ability_branch_path,mutation_history=excluded.mutation_history,memory_influence=excluded.memory_influence,regulatory_profile=excluded.regulatory_profile,open_regulatory_gates=excluded.open_regulatory_gates,gate_candidate_pool=excluded.gate_candidate_pool,trigger_profile=excluded.trigger_profile,mechanic_profile=excluded.mechanic_profile,utility_history=excluded.utility_history,convergence_variant_id=excluded.convergence_variant_id,convergence_identity_shape=excluded.convergence_identity_shape,convergence_lineage_trace=excluded.convergence_lineage_trace,convergence_lore_trace=excluded.convergence_lore_trace,convergence_continuity_trace=excluded.convergence_continuity_trace,convergence_expression_trace=excluded.convergence_expression_trace,convergence_memory_signature=excluded.convergence_memory_signature,awakening_variant_id=excluded.awakening_variant_id,awakening_identity_shape=excluded.awakening_identity_shape,awakening_lineage_trace=excluded.awakening_lineage_trace,awakening_lore_trace=excluded.awakening_lore_trace,awakening_continuity_trace=excluded.awakening_continuity_trace,awakening_expression_trace=excluded.awakening_expression_trace,awakening_memory_signature=excluded.awakening_memory_signature,drift_level=excluded.drift_level,total_drifts=excluded.total_drifts,last_drift_timestamp=excluded.last_drift_timestamp,latent_lineage=excluded.latent_lineage,species_id=excluded.species_id,parent_species_id=excluded.parent_species_id,species_compatibility_distance=excluded.species_compatibility_distance,instability_state=excluded.instability_state,instability_expiry=excluded.instability_expiry,seed_affinities_json=excluded.seed_affinities_json,drift_bias_json=excluded.drift_bias_json,awakening_bias_json=excluded.awakening_bias_json,awakening_gain_json=excluded.awakening_gain_json,drift_history_json=excluded.drift_history_json,lore_history_json=excluded.lore_history_json,notable_events_json=excluded.notable_events_json,awakening_traits_json=excluded.awakening_traits_json";
    }

    private void bindArtifact(Values ps, UUID playerId, Artifact artifact) {
        ps.setString(1, playerId.toString()); ps.setLong(2, artifact.getArtifactSeed()); ps.setString(3, artifact.getOwnerId().toString());
        ps.setLong(4, artifact.getPersistenceOriginTimestamp()); ps.setLong(5, artifact.getIdentityBirthTimestamp());
        ArtifactNaming naming = artifact.getNaming();
        ps.setString(6, artifact.getDisplayName()); ps.setLong(7, naming.getNamingSeed()); ps.setString(8, naming.getTrueName());
        ps.setString(9, naming.getRootForm()); ps.setString(10, naming.getNamingArchetype().name()); ps.setString(11, naming.getToneProfile().name());
        ps.setString(12, naming.getDiscoveryState().name()); ps.setString(13, encodeList(naming.getIdentityTags())); ps.setString(14, encodeList(naming.getAffinityLexemes()));
        ps.setInt(15, naming.getEpithetSeed()); ps.setInt(16, naming.getTitleSeed()); ps.setString(17, artifact.getItemCategory()); ps.setString(18, artifact.getArchetypePath());
        ps.setString(19, artifact.getEvolutionPath()); ps.setString(20, artifact.getDriftAlignment()); ps.setString(21, artifact.getAwakeningPath());
        ps.setString(22, artifact.getConvergencePath()); ps.setString(23, artifact.getLastAbilityBranchPath()); ps.setString(24, artifact.getLastMutationHistory());
        ps.setString(25, artifact.getLastMemoryInfluence()); ps.setString(26, artifact.getLastRegulatoryProfile()); ps.setString(27, artifact.getLastOpenRegulatoryGates());
        ps.setString(28, artifact.getLastGateCandidatePool()); ps.setString(29, artifact.getLastTriggerProfile()); ps.setString(30, artifact.getLastMechanicProfile());
        ps.setString(31, artifact.getLastUtilityHistory());
        ps.setString(32, artifact.getConvergenceVariantId()); ps.setString(33, artifact.getConvergenceIdentityShape());
        ps.setString(34, artifact.getConvergenceLineageTrace()); ps.setString(35, artifact.getConvergenceLoreTrace());
        ps.setString(36, artifact.getConvergenceContinuityTrace()); ps.setString(37, artifact.getConvergenceExpressionTrace());
        ps.setString(38, artifact.getConvergenceMemorySignature());
        ps.setString(39, artifact.getAwakeningVariantId()); ps.setString(40, artifact.getAwakeningIdentityShape());
        ps.setString(41, artifact.getAwakeningLineageTrace()); ps.setString(42, artifact.getAwakeningLoreTrace());
        ps.setString(43, artifact.getAwakeningContinuityTrace()); ps.setString(44, artifact.getAwakeningExpressionTrace());
        ps.setString(45, artifact.getAwakeningMemorySignature());
        ps.setInt(46, artifact.getDriftLevel()); ps.setInt(47, artifact.getTotalDrifts()); ps.setLong(48, artifact.getLastDriftTimestamp());
        ps.setString(49, artifact.getLatentLineage()); ps.setString(50, artifact.getSpeciesId()); ps.setString(51, artifact.getParentSpeciesId());
        ps.setDouble(52, artifact.getLastSpeciesCompatibilityDistance()); ps.setString(53, artifact.getCurrentInstabilityState()); ps.setLong(54, artifact.getInstabilityExpiryTimestamp());
        ps.setString(55, encodeMap(Map.of("precision", artifact.getSeedPrecisionAffinity(), "brutality", artifact.getSeedBrutalityAffinity(), "survival", artifact.getSeedSurvivalAffinity(), "mobility", artifact.getSeedMobilityAffinity(), "chaos", artifact.getSeedChaosAffinity(), "consistency", artifact.getSeedConsistencyAffinity())));
        ps.setString(56, encodeMap(artifact.getDriftBiasAdjustments())); ps.setString(57, encodeMap(artifact.getAwakeningBiasAdjustments()));
        ps.setString(58, encodeMap(artifact.getAwakeningGainMultipliers())); ps.setString(59, encodeList(artifact.getDriftHistory()));
        ps.setString(60, encodeList(artifact.getLoreHistory())); ps.setString(61, encodeList(artifact.getNotableEvents()));
        ps.setString(62, encodeList(new ArrayList<>(artifact.getAwakeningTraits())));
    }
    private void applyPersistedSeedAffinities(String encoded, Artifact artifact) {
        if (encoded == null || encoded.isBlank()) {
            return;
        }
        Map<String, Double> affinities = new java.util.LinkedHashMap<>();
        decodeMap(encoded, affinities);
        artifact.setSeedPrecisionAffinity(affinities.getOrDefault("precision", artifact.getSeedPrecisionAffinity()));
        artifact.setSeedBrutalityAffinity(affinities.getOrDefault("brutality", artifact.getSeedBrutalityAffinity()));
        artifact.setSeedSurvivalAffinity(affinities.getOrDefault("survival", artifact.getSeedSurvivalAffinity()));
        artifact.setSeedMobilityAffinity(affinities.getOrDefault("mobility", artifact.getSeedMobilityAffinity()));
        artifact.setSeedChaosAffinity(affinities.getOrDefault("chaos", artifact.getSeedChaosAffinity()));
        artifact.setSeedConsistencyAffinity(affinities.getOrDefault("consistency", artifact.getSeedConsistencyAffinity()));
    }
    private String encodeMap(Map<String, Double> map) { return map.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining("|")); }
    private void decodeMap(String encoded, Map<String, Double> out) { out.clear(); if (encoded == null || encoded.isBlank()) return; for (String part : encoded.split("\\|")) { String[] kv = part.split(":", 2); if (kv.length == 2) try { out.put(kv[0], Double.parseDouble(kv[1])); } catch (NumberFormatException ignored) {} } }
    private String encodeList(List<String> list) { return list.stream().map(v -> Base64.getEncoder().encodeToString(v.getBytes(StandardCharsets.UTF_8))).collect(Collectors.joining(",")); }
    private List<String> decodeList(String encoded) { if (encoded == null || encoded.isBlank()) return List.of(); List<String> out = new ArrayList<>(); for (String p : encoded.split(",")) out.add(new String(Base64.getDecoder().decode(p), StandardCharsets.UTF_8)); return out; }
    private String nullToDefault(String value, String fallback) { return value == null ? fallback : value; }
}
