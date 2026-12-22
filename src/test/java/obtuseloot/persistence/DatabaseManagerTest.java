package obtuseloot.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {
    @TempDir Path temp;

    private DatabaseManager database() {
        return new DatabaseManager("jdbc:sqlite:" + temp.resolve("reuse.db"), null, null);
    }

    private static Connection physical(Connection borrowed) throws SQLException {
        return borrowed.unwrap(org.sqlite.SQLiteConnection.class);
    }

    @Test void aClosedConnectionIsReusedAndASecondBorrowerGetsItsOwn() throws Exception {
        try (var database = database()) {
            Connection first = database.openConnection();
            Connection underlying = physical(first);
            Connection second = database.openConnection();
            assertNotSame(underlying, physical(second));
            first.close();
            assertTrue(first.isClosed());
            assertThrows(SQLException.class, first::createStatement);
            first.close(); // closing twice must not hand the same connection to two borrowers
            try (var again = database.openConnection()) { assertSame(underlying, physical(again)); }
            Connection secondUnderlying = physical(second);
            second.close();
            assertTrue(secondUnderlying.isClosed(), "only one idle connection is kept");
        }
    }

    @Test void uncommittedWorkIsRolledBackAndTheNextBorrowerCommitsNormally() throws Exception {
        try (var database = database()) {
            try (var c = database.openConnection(); var s = c.createStatement()) { s.executeUpdate("CREATE TABLE t(v INTEGER)"); }
            try (var c = database.openConnection()) {
                c.setAutoCommit(false);
                try (var s = c.createStatement()) { s.executeUpdate("INSERT INTO t VALUES (1)"); }
            }
            try (var c = database.openConnection(); var s = c.createStatement()) {
                assertTrue(c.getAutoCommit());
                try (var rows = s.executeQuery("SELECT COUNT(*) FROM t")) { assertEquals(0, rows.getInt(1)); }
                s.executeUpdate("INSERT INTO t VALUES (2)");
            }
            try (var other = database(); var c = other.openConnection(); var s = c.createStatement();
                 var rows = s.executeQuery("SELECT SUM(v) FROM t")) { assertEquals(2, rows.getInt(1)); }
        }
    }

    @Test void aMissingDriverIsNamedInsteadOfFailingLater() {
        DatabaseManager.requireDriver("org.sqlite.JDBC");
        DatabaseManager.requireDriver("com.mysql.cj.jdbc.Driver");
        var failure = assertThrows(IllegalStateException.class, () -> DatabaseManager.requireDriver("example.NoDriver"));
        assertTrue(failure.getMessage().contains("example.NoDriver"));
    }

    /** The driver's own default is to wait without limit, on the server's main thread. */
    @Test void mysqlNeverWaitsWithoutLimit() {
        String url = MySqlPersistenceProvider.jdbcUrl(new PersistenceConfig.MySqlConfig("db", 3306, "loot", "u", "p", false));
        assertTrue(url.startsWith("jdbc:mysql://db:3306/loot?"), url);
        assertTrue(url.contains("connectTimeout=5000") && url.contains("socketTimeout=10000"), url);
    }

    @Test void oneLongWaitIsNotRepeatedForEveryItemOfASave() throws Exception {
        var clock = new java.util.concurrent.atomic.AtomicLong();
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        var waitSeconds = new java.util.concurrent.atomic.AtomicLong(5);
        var driver = (java.sql.Driver) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{java.sql.Driver.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "connect" -> {
                        if (!((String) args[0]).startsWith("jdbc:silent:")) yield null;
                        attempts.incrementAndGet();
                        clock.addAndGet(java.util.concurrent.TimeUnit.SECONDS.toNanos(waitSeconds.get()));
                        throw new SQLException("no answer");
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "silent";
                    default -> throw new AssertionError("Unexpected driver call " + method.getName());
                });
        java.sql.DriverManager.registerDriver(driver);
        try (var database = new DatabaseManager("jdbc:silent:db", null, null, clock::get)) {
            for (int item = 0; item < 100; item++) assertThrows(SQLException.class, database::openConnection);
            assertEquals(1, attempts.get());
            clock.addAndGet(java.util.concurrent.TimeUnit.SECONDS.toNanos(10));
            assertThrows(SQLException.class, database::openConnection);
            assertEquals(2, attempts.get(), "tried again after the pause");

            clock.addAndGet(java.util.concurrent.TimeUnit.SECONDS.toNanos(10));
            waitSeconds.set(0);
            for (int item = 0; item < 3; item++) assertThrows(SQLException.class, database::openConnection);
            assertEquals(5, attempts.get(), "a refusal costs no time, so it is not paused");
        } finally {
            java.sql.DriverManager.deregisterDriver(driver);
        }
    }

    @Test void aLostConnectionIsReplacedAndShutdownClosesTheIdleOne() throws Exception {
        var database = database();
        Connection borrowed = database.openConnection();
        Connection lost = physical(borrowed);
        borrowed.close();
        lost.close(); // what the driver does when the server goes away
        Connection replacement = database.openConnection();
        Connection underlying = physical(replacement);
        assertNotSame(lost, underlying);
        replacement.close();
        assertFalse(underlying.isClosed());
        database.close();
        assertTrue(underlying.isClosed());
    }
}
