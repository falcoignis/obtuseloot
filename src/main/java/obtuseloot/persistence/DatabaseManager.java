package obtuseloot.persistence;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Hands out connections and keeps one open between uses, so an ordinary save does not connect and log in again.
 * Closing a borrowed connection returns it; uncommitted work is rolled back first. A second borrower at the same
 * time gets a connection of its own.
 *
 * <p>The store's writer thread and its loader thread each have a connection apart from that one
 * ({@link #openWriterConnection}, {@link #openLoaderConnection}), so a read on the server thread never has to
 * connect because another thread is using the one that is kept.
 */
public class DatabaseManager implements AutoCloseable {
    private static final long TRUSTED_IDLE_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final int VALIDATION_TIMEOUT_SECONDS = 2;
    /** A refused connection fails at once and may be tried again at once; only one that kept us waiting is paused. */
    private static final long SLOW_CONNECT_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final long PAUSE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final LongSupplier nanoClock;
    private boolean paused;
    private long pausedSince;
    /** A connection kept between uses. Guarded by the manager. */
    private static final class Kept {
        private Connection idle;
        private long idleSince;
    }
    private final Kept forReaders = new Kept();
    private final Kept forWriter = new Kept();
    private final Kept forLoader = new Kept();
    private boolean closed;
    private volatile String journalMode;

    public DatabaseManager(String jdbcUrl, String username, String password) {
        this(jdbcUrl, username, password, System::nanoTime);
    }

    DatabaseManager(String jdbcUrl, String username, String password, LongSupplier nanoClock) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        this.nanoClock = nanoClock;
    }

    /**
     * Loads a driver the server supplies. DriverManager only finds drivers visible to whichever plugin used it first,
     * so relying on that would make storage depend on what else is installed.
     */
    static void requireDriver(String className) {
        try {
            Class.forName(className);
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException("This server does not supply the database driver " + className
                    + ". Purpur 26.2 includes it; use the yaml backend on a server without it.", missing);
        }
    }

    public Connection openConnection() throws SQLException {
        return open(forReaders);
    }

    /** The connection of the store's writer thread, kept apart from the one {@link #openConnection} hands out. */
    public Connection openWriterConnection() throws SQLException {
        return open(forWriter);
    }

    /** The connection of the thread that reads records ahead of their use, so that it never takes the readers' one. */
    public Connection openLoaderConnection() throws SQLException {
        return open(forLoader);
    }

    private Connection open(Kept kept) throws SQLException {
        Connection reusable;
        long since;
        synchronized (this) {
            reusable = kept.idle;
            since = kept.idleSince;
            kept.idle = null;
        }
        if (reusable != null && !usable(reusable, since)) {
            discard(reusable);
            reusable = null;
        }
        return borrowed(reusable != null ? reusable : connect(kept == forWriter), kept);
    }

    /**
     * An autosave writes many items. If the database does not answer, waiting for the time limit once per item would
     * stop the server just the same, so after one such wait the rest fail at once and are kept for the next save.
     */
    private Connection connect(boolean forWriting) throws SQLException {
        long start = nanoClock.getAsLong();
        synchronized (this) {
            if (paused && start - pausedSince < PAUSE_NANOS) {
                throw new SQLException("The database did not answer a moment ago; not waiting for it again yet");
            }
            paused = false;
        }
        try {
            return open(forWriting);
        } catch (SQLException failure) {
            long now = nanoClock.getAsLong();
            if (now - start >= SLOW_CONNECT_NANOS) {
                synchronized (this) {
                    paused = true;
                    pausedSince = now;
                }
            }
            throw failure;
        }
    }

    private Connection open(boolean forWriting) throws SQLException {
        boolean sqlite = jdbcUrl.startsWith("jdbc:sqlite:");
        Connection connection;
        if (sqlite && forWriting) {
            // The writer's transactions take SQLite's write lock when they begin, not at their first write. A
            // transaction that read first and wrote later is refused at once, without waiting, if anything else
            // committed in between; one that holds the lock from the start waits its turn and is never refused so.
            java.util.Properties immediate = new java.util.Properties();
            immediate.setProperty("transaction_mode", "IMMEDIATE");
            connection = DriverManager.getConnection(jdbcUrl, immediate);
        } else {
            connection = username == null
                    ? DriverManager.getConnection(jdbcUrl)
                    : DriverManager.getConnection(jdbcUrl, username, password);
        }
        if (sqlite) writeAheadLog(connection);
        return connection;
    }

    /**
     * With SQLite's default journal a commit locks the whole file, and a read on the server thread would wait for
     * the writer thread's disk. With a write-ahead log a reader goes on reading what was last committed. The mode is
     * kept in the database file, so asking for it again changes nothing; it is asked on every new connection because
     * the first one may have found the file locked. Commits still wait for the disk (synchronous stays at its
     * default), so nothing that was committed is lost with the power.
     *
     * <p>While the server runs, the newest data is in the {@code -wal} file next to the database; a copy of the
     * database made then must include it.
     */
    private void writeAheadLog(Connection connection) {
        try (Statement statement = connection.createStatement();
             ResultSet mode = statement.executeQuery("PRAGMA journal_mode=WAL")) {
            journalMode = mode.next() ? mode.getString(1) : "unknown";
        } catch (SQLException refused) {
            // Still correct, only slower: reads wait while the writer commits.
            journalMode = "unchanged: " + refused.getMessage();
        }
    }

    /** The journal mode SQLite reported for the newest connection; null for another database or before the first. */
    public String journalMode() {
        return journalMode;
    }

    /** A database server drops connections that sit idle or when it restarts, so an older one is checked first. */
    private static boolean usable(Connection connection, long since) {
        try {
            return !connection.isClosed()
                    && (System.nanoTime() - since < TRUSTED_IDLE_NANOS || connection.isValid(VALIDATION_TIMEOUT_SECONDS));
        } catch (SQLException unusable) {
            return false;
        }
    }

    private Connection borrowed(Connection physical, Kept kept) {
        boolean[] returned = {false};
        return (Connection) Proxy.newProxyInstance(DatabaseManager.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("close")) {
                        if (!returned[0]) { returned[0] = true; giveBack(physical, kept); }
                        return null;
                    }
                    if (returned[0]) {
                        if (method.getName().equals("isClosed")) return true;
                        if (method.getDeclaringClass() == Connection.class) throw new SQLException("Connection was already closed");
                    }
                    try {
                        return method.invoke(physical, args);
                    } catch (InvocationTargetException failure) {
                        throw failure.getCause();
                    }
                });
    }

    private void giveBack(Connection physical, Kept kept) {
        try {
            if (physical.isClosed()) return; // the driver closes a connection that lost its server
            if (!physical.getAutoCommit()) {
                physical.rollback();
                physical.setAutoCommit(true);
            }
            synchronized (this) {
                if (!closed && kept.idle == null) {
                    kept.idle = physical;
                    kept.idleSince = System.nanoTime();
                    return;
                }
            }
        } catch (SQLException unusable) {
            // The caller's own statements already succeeded or threw; only this connection is given up.
        }
        discard(physical);
    }

    private static void discard(Connection connection) {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // Nothing is pending on it.
        }
    }

    /** Closes the idle connections. Later borrowers still work, but their connection is not kept. */
    @Override
    public void close() {
        java.util.List<Connection> last = new java.util.ArrayList<>();
        synchronized (this) {
            closed = true;
            for (Kept kept : new Kept[]{forReaders, forWriter, forLoader}) {
                if (kept.idle != null) last.add(kept.idle);
                kept.idle = null;
            }
        }
        last.forEach(DatabaseManager::discard);
    }

    public String jdbcUrl() {
        return jdbcUrl;
    }
}
