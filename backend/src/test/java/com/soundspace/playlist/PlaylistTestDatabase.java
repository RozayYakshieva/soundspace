package com.soundspace.playlist;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayDataSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.sql.SQLException;

@TestConfiguration(proxyBeanMethods = false)
class PlaylistTestDatabase {
    private static final String DATABASE = "soundspace_test";
    private static final String ROLE = "soundspace_test";
    private static final String URL = "jdbc:postgresql://test-db:5432/" + DATABASE + "?connectTimeout=5";
    private static final String RUN_HELP = "Run the backend-tests service from compose.test.yaml.";

    @Bean
    @FlywayDataSource
    DataSource dataSource(@Value("${SOUNDSPACE_TEST_DB_PASSWORD:}") String password) {
        if (password.isBlank()) {
            throw new IllegalStateException("SOUNDSPACE_TEST_DB_PASSWORD is required for integration tests. " + RUN_HELP);
        }

        // Supply the same verified data source to the application and Flyway.
        var dataSource = new DriverManagerDataSource(URL, ROLE, password);
        verifyIdentity(dataSource);
        return dataSource;
    }

    static void verifyIdentity(DataSource dataSource) {
        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var identity = statement.executeQuery("""
                     SELECT current_database() AS database_name, current_user AS role_name,
                            current_setting('soundspace.integration_database', true) AS test_marker
                     """)) {
            if (!identity.next()
                    || !DATABASE.equals(identity.getString("database_name"))
                    || !ROLE.equals(identity.getString("role_name"))
                    || !"on".equals(identity.getString("test_marker"))) {
                throw new IllegalStateException("Refusing to use an unverified PostgreSQL instance. " + RUN_HELP);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not verify the isolated test PostgreSQL. " + RUN_HELP, exception);
        }
    }
}
