package obtuseloot.persistence;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SqlSchemaManager {
    private static final Logger LOGGER = Logger.getLogger("ObtuseLoot");
    public void ensureSchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS artifact_profiles (storage_key VARCHAR(64) PRIMARY KEY, payload MEDIUMTEXT NOT NULL)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS ecology_state (state_key VARCHAR(32) PRIMARY KEY, payload MEDIUMTEXT NOT NULL)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS lineage_state (lineage_id VARCHAR(128) PRIMARY KEY, payload MEDIUMTEXT NOT NULL)");
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS players (
                    player_uuid VARCHAR(36) PRIMARY KEY,
                    updated_at BIGINT NOT NULL
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS artifacts (
                    player_uuid VARCHAR(36) PRIMARY KEY,
                    artifact_seed BIGINT NOT NULL,
                    owner_uuid VARCHAR(36) NOT NULL,
                    persistence_origin_timestamp BIGINT,
                    identity_birth_timestamp BIGINT,
                    generated_name TEXT,
                    naming_seed BIGINT,
                    true_name TEXT,
                    root_form VARCHAR(64),
                    naming_archetype VARCHAR(64),
                    tone_profile VARCHAR(64),
                    discovery_state VARCHAR(64),
                    identity_tags_json TEXT,
                    affinity_lexemes_json TEXT,
                    epithet_seed INT,
                    title_seed INT,
                    item_category VARCHAR(64),
                    archetype VARCHAR(64),
                    evolution_path VARCHAR(128),
                    drift_alignment VARCHAR(64),
                    awakening_path VARCHAR(128),
                    convergence_path VARCHAR(128),
                    ability_branch_path TEXT,
                    mutation_history TEXT,
                    memory_influence TEXT,
                    regulatory_profile TEXT,
                    open_regulatory_gates TEXT,
                    gate_candidate_pool TEXT,
                    trigger_profile TEXT,
                    mechanic_profile TEXT,
                    utility_history TEXT,
                    convergence_variant_id TEXT,
                    convergence_identity_shape TEXT,
                    convergence_lineage_trace TEXT,
                    convergence_lore_trace TEXT,
                    convergence_continuity_trace TEXT,
                    convergence_expression_trace TEXT,
                    convergence_memory_signature TEXT,
                    awakening_variant_id TEXT,
                    awakening_identity_shape TEXT,
                    awakening_lineage_trace TEXT,
                    awakening_lore_trace TEXT,
                    awakening_continuity_trace TEXT,
                    awakening_expression_trace TEXT,
                    awakening_memory_signature TEXT,
                    drift_level INT,
                    total_drifts INT,
                    last_drift_timestamp BIGINT,
                    latent_lineage VARCHAR(128),
                    species_id VARCHAR(128),
                    parent_species_id VARCHAR(128),
                    species_compatibility_distance DOUBLE,
                    instability_state VARCHAR(64),
                    instability_expiry BIGINT,
                    seed_affinities_json TEXT,
                    drift_bias_json TEXT,
                    awakening_bias_json TEXT,
                    awakening_gain_json TEXT,
                    drift_history_json TEXT,
                    lore_history_json TEXT,
                    notable_events_json TEXT,
                    awakening_traits_json TEXT,
                    FOREIGN KEY (player_uuid) REFERENCES players(player_uuid)
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS species_registry (
                    species_id VARCHAR(128) PRIMARY KEY,
                    parent_species_id VARCHAR(128),
                    origin_lineage_id VARCHAR(128) NOT NULL,
                    created_at BIGINT NOT NULL,
                    created_generation INT NOT NULL,
                    divergence_snapshot TEXT,
                    tendency_profile TEXT
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS lineage_species_roots (
                    lineage_id VARCHAR(128) PRIMARY KEY,
                    root_species_id VARCHAR(128) NOT NULL
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS artifact_memories (
                    player_uuid VARCHAR(36) NOT NULL,
                    event_key VARCHAR(64) NOT NULL,
                    event_count INT NOT NULL,
                    PRIMARY KEY (player_uuid, event_key)
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS artifact_mutations (
                    player_uuid VARCHAR(36) PRIMARY KEY,
                    mutation_history TEXT
                )
                """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS reputation (
                    player_uuid VARCHAR(36) PRIMARY KEY,
                    precision_score INT,
                    brutality INT,
                    survival INT,
                    mobility INT,
                    chaos INT,
                    consistency INT,
                    kills INT,
                    boss_kills INT,
                    recent_kill_chain INT,
                    last_kill_timestamp BIGINT,
                    last_combat_timestamp BIGINT,
                    survival_streak INT,
                    utility_experience TEXT,
                    FOREIGN KEY (player_uuid) REFERENCES players(player_uuid)
                )
                """);
            // MySQL 8 has no CREATE INDEX IF NOT EXISTS, so create plainly and accept "already exists".
            createIndex(statement, "CREATE INDEX idx_artifact_seed ON artifacts(artifact_seed)");
            createIndex(statement, "CREATE INDEX idx_artifact_owner ON artifacts(owner_uuid)");
            createIndex(statement, "CREATE INDEX idx_artifact_archetype ON artifacts(archetype)");
            createIndex(statement, "CREATE INDEX idx_artifact_evolution ON artifacts(evolution_path)");
            createIndex(statement, "CREATE INDEX idx_artifact_drift_alignment ON artifacts(drift_alignment)");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN naming_seed BIGINT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN persistence_origin_timestamp BIGINT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN identity_birth_timestamp BIGINT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN true_name TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN root_form VARCHAR(64)");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN naming_archetype VARCHAR(64)");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN tone_profile VARCHAR(64)");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN discovery_state VARCHAR(64)");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN identity_tags_json TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN affinity_lexemes_json TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN epithet_seed INT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN title_seed INT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN utility_history TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_variant_id TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_identity_shape TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_lineage_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_lore_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_continuity_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_expression_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN convergence_memory_signature TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_variant_id TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_identity_shape TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_lineage_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_lore_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_continuity_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_expression_trace TEXT");
            tryAddColumn(statement, "ALTER TABLE artifacts ADD COLUMN awakening_memory_signature TEXT");
        }
    }

    private void createIndex(Statement statement, String ddl) throws SQLException {
        try {
            statement.executeUpdate(ddl);
        } catch (SQLException exception) {
            if (!isDuplicateIndex(exception)) {
                throw exception;
            }
        }
    }

    static boolean isDuplicateIndex(SQLException exception) {
        // MySQL/MariaDB report error 1061 (duplicate key name); SQLite reports "index ... already exists".
        if (exception.getErrorCode() == 1061) {
            return true;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains("already exists");
    }

    private void tryAddColumn(Statement statement, String ddl) {
        try {
            statement.executeUpdate(ddl);
        } catch (SQLException exception) {
            if (isDuplicateColumn(exception)) {
                return; // Column already exists on upgraded installs.
            }
            LOGGER.log(Level.WARNING, "Schema column addition failed: " + ddl, exception);
        }
    }

    static boolean isDuplicateColumn(SQLException exception) {
        // MySQL/MariaDB report error 1060; SQLite reports "duplicate column name".
        if (exception.getErrorCode() == 1060) {
            return true;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains("duplicate column");
    }
}
