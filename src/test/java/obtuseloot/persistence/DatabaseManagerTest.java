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
