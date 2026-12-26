package obtuseloot.persistence;

import org.bukkit.plugin.Plugin;

import java.sql.Connection;

public class MySqlPersistenceProvider implements PersistenceProvider {
    private final DatabaseManager db;
    private final MySqlPlayerStateStore store;

    public MySqlPersistenceProvider(Plugin plugin, PersistenceConfig.MySqlConfig config) {
        DatabaseManager.requireDriver("com.mysql.cj.jdbc.Driver");
        this.db = new DatabaseManager(jdbcUrl(config), config.username(), config.password());
        this.store = new MySqlPlayerStateStore(db, plugin);
        try (Connection connection = db.openConnection()) {
            new MySqlSchemaManager().ensureSchema(connection);
        } catch (Exception ex) {
            throw new IllegalStateException("MySQL schema initialization failed", ex);
        }
    }

    /**
     * Saves run on the store's writer thread, but the first use of an item that was not read ahead still reads on the
     * server's main thread. The driver waits without limit by default, and a database that stops answering would
     * then hold the server until its watchdog stops it. The limits also bound how long shutdown waits for the writer.
     */
    static String jdbcUrl(PersistenceConfig.MySqlConfig config) {
        return "jdbc:mysql://" + config.host() + ":" + config.port() + "/" + config.database()
                + "?useSSL=" + config.useSsl() + "&allowPublicKeyRetrieval=true&serverTimezone=UTC"
                + "&connectTimeout=5000&socketTimeout=10000";
    }

    @Override
    public String backendName() { return "mysql"; }
    @Override
    public PlayerStateStore playerStateStore() { return store; }
    @Override
    public boolean isHealthy() { return true; }
    @Override
    public String statusMessage() { return "MySQL connected: " + db.jdbcUrl(); }
    @Override
    public void close() {
        store.flushPendingWrites();
        db.close();
    }
}
