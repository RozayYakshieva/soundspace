package com.soundspace.playlist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlaylistTestDatabaseTest {
    @Test
    void explicitIntegrationRunRequiresTestCredentials() {
        assertThatThrownBy(() -> new PlaylistTestDatabase().dataSource(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SOUNDSPACE_TEST_DB_PASSWORD is required");
    }

    @ParameterizedTest
    @CsvSource({"soundspace, soundspace_test, on", "soundspace_test, soundspace, on",
            "soundspace_test, soundspace_test,", "soundspace_test, soundspace_test, off"})
    void rejectsUnverifiedDatabaseEvenIfSomeIdentityFieldsMatch(String database, String role, String marker)
            throws SQLException {
        DataSource source = dataSourceReporting(database, role, marker);
        assertThatThrownBy(() -> PlaylistTestDatabase.verifyIdentity(source))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Refusing to use an unverified PostgreSQL instance");
    }

    @Test
    void acceptsVerifiedDatabase() throws SQLException {
        DataSource source = dataSourceReporting("soundspace_test", "soundspace_test", "on");
        assertThatCode(() -> PlaylistTestDatabase.verifyIdentity(source)).doesNotThrowAnyException();
    }

    private DataSource dataSourceReporting(String database, String role, String marker) throws SQLException {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(Statement.class);
        var result = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getString("database_name")).thenReturn(database);
        when(result.getString("role_name")).thenReturn(role);
        when(result.getString("test_marker")).thenReturn(marker);
        return source;
    }
}
