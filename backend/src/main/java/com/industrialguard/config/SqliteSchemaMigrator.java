package com.industrialguard.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SqliteSchemaMigrator implements ApplicationRunner {
    private static final Logger logger = LoggerFactory.getLogger(SqliteSchemaMigrator.class);
    private static final Pattern SENSOR_TYPE_CHECK = Pattern.compile(
            "check\\s*\\(\\s*sensor_type\\s+in\\s*\\(([^)]*)\\)\\s*\\)",
            Pattern.CASE_INSENSITIVE);
    private final DataSource dataSource;

    public SqliteSchemaMigrator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("sqlite")) {
                return;
            }

            String tableSql = tableDefinition(connection);
            if (tableSql == null || !needsMq2Migration(tableSql)) {
                return;
            }

            migrateSensorReadings(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not migrate the local SQLite sensor_readings schema", exception);
        }
    }

    private String tableDefinition(Connection connection) throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'sensor_readings'");
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getString(1) : null;
        }
    }

    private boolean needsMq2Migration(String tableSql) {
        Matcher check = SENSOR_TYPE_CHECK.matcher(tableSql);
        return check.find() && !check.group(1).toLowerCase(Locale.ROOT).contains("'mq2'");
    }

    private void migrateSensorReadings(Connection connection) throws SQLException {
        boolean originalAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        String temporaryTable = "sensor_readings_migration_" + UUID.randomUUID().toString().replace("-", "");
        try {
            List<String> dependentSql = dependentDefinitions(connection);
            long originalRowCount = rowCount(connection, "sensor_readings");
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE %s (
                            id varchar(255) not null,
                            recorded_at timestamp not null,
                            site_id varchar(255) not null,
                            sensor_type varchar(255) not null
                                check (sensor_type in ('temperature','humidity','gas','smoke','mq2')),
                            unit varchar(255) not null,
                            reading_value float not null,
                            zone varchar(255) not null,
                            data_source varchar(16) not null default 'LIVE'
                                check (data_source in ('LIVE','DEMO')),
                            primary key (id)
                        )
                        """.formatted(temporaryTable));
                statement.executeUpdate("""
                        INSERT INTO %s (
                            id, recorded_at, site_id, sensor_type, unit, reading_value, zone, data_source
                        )
                        SELECT id, recorded_at, site_id, sensor_type, unit, reading_value, zone, data_source
                        FROM sensor_readings
                        """.formatted(temporaryTable));
                if (rowCount(connection, temporaryTable) != originalRowCount) {
                    throw new SQLException("SQLite sensor_readings migration did not preserve all existing rows");
                }
                statement.execute("DROP TABLE sensor_readings");
                statement.execute("ALTER TABLE " + temporaryTable + " RENAME TO sensor_readings");
                for (String sql : dependentSql) {
                    statement.execute(sql);
                }
            }
            connection.commit();
            logger.info("Migrated SQLite sensor_readings to accept MQ-2 while preserving {} existing rows",
                    originalRowCount);
        } catch (SQLException | RuntimeException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(originalAutoCommit);
        }
    }

    private List<String> dependentDefinitions(Connection connection) throws SQLException {
        List<String> definitions = new ArrayList<>();
        try (var statement = connection.prepareStatement("""
                SELECT sql FROM sqlite_master
                WHERE tbl_name = 'sensor_readings'
                  AND type IN ('index', 'trigger')
                  AND sql IS NOT NULL
                """);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                definitions.add(result.getString(1));
            }
        }
        return definitions;
    }

    private long rowCount(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            if (!result.next()) throw new SQLException("Could not count rows in " + table);
            return result.getLong(1);
        }
    }
}
