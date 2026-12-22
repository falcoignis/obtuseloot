package obtuseloot.persistence;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Hands out connections and keeps one open between uses, so an ordinary save does not connect and log in again.
 * Closing a borrowed connection returns it; uncommitted work is rolled back first. A second borrower at the same
 * time gets a connection of its own.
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
    private Connection idle;
    private long idleSince;
    private boolean closed;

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
        Connection reusable;
        long since;
        synchronized (this) {
            reusable = idle;
            since = idleSince;
            idle = null;
        }
        if (reusable != null && !usable(reusable, since)) {
            discard(reusable);
            reusable = null;
        }
        return borrowed(reusable != null ? reusable : connect());
    }

    /**
     * An autosave writes many items. If the database does not answer, waiting for the time limit once per item would
     * stop the server just the same, so after one such wait the rest fail at once and are kept for the next save.
     */
    private Connection connect() throws SQLException {
        long start = nanoClock.getAsLong();
        synchronized (this) {
            if (paused && start - pausedSince < PAUSE_NANOS) {
                throw new SQLException("The database did not answer a moment ago; not waiting for it again yet");
            }
            paused = false;
        }
        try {
            return open();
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

    private Connection open() throws SQLException {
        if (username == null) {
            return DriverManager.getConnection(jdbcUrl);
        }
        return DriverManager.getConnection(jdbcUrl, username, password);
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

    private Connection borrowed(Connection physical) {
        boolean[] returned = {false};
        return (Connection) Proxy.newProxyInstance(DatabaseManager.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("close")) {
                        if (!returned[0]) { returned[0] = true; giveBack(physical); }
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

    private void giveBack(Connection physical) {
        try {
            if (physical.isClosed()) return; // the driver closes a connection that lost its server
            if (!physical.getAutoCommit()) {
                physical.rollback();
                physical.setAutoCommit(true);
            }
            synchronized (this) {
                if (!closed && idle == null) {
                    idle = physical;
                    idleSince = System.nanoTime();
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

    /** Closes the idle connection. Later borrowers still work, but their connection is not kept. */
    @Override
    public void close() {
        Connection last;
        synchronized (this) {
            closed = true;
            last = idle;
            idle = null;
        }
        if (last != null) discard(last);
    }

    public String jdbcUrl() {
        return jdbcUrl;
    }
}
