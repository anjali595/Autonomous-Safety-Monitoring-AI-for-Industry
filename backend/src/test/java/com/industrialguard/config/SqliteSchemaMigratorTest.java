package com.industrialguard.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class SqliteSchemaMigratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void migratesLegacySensorCheckAndPreservesExistingRowsAndIndexes() throws Exception {
        Path databaseFile = temporaryDirectory.resolve("legacy.db");
        DriverManagerDataSource dataSource = new DriverManagerDataSource("jdbc:sqlite:" + databaseFile);
        createLegacySchema(dataSource);

        SqliteSchemaMigrator migrator = new SqliteSchemaMigrator(dataSource);
        migrator.run(null);
        migrator.run(null);

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
             Statement statement = connection.createStatement()) {
            try (ResultSet readings = statement.executeQuery(
                    "SELECT sensor_type, reading_value FROM sensor_readings WHERE id = 'legacy-reading'")) {
                assertTrue(readings.next());
                assertEquals("temperature", readings.getString("sensor_type"));
                assertEquals(27.0, readings.getDouble("reading_value"));
                assertTrue(!readings.next());
            }

            statement.executeUpdate("""
                    INSERT INTO sensor_readings (
                        id, recorded_at, site_id, sensor_type, unit, reading_value, zone, data_source
                    ) VALUES ('mq2-reading', CURRENT_TIMESTAMP, 'plant-a', 'mq2',
                        'ADC counts', 680, 'Zone C', 'DEMO')
                    """);

            try (ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM sensor_readings")) {
                assertTrue(count.next());
                assertEquals(2, count.getInt(1));
            }
            try (ResultSet indexes = statement.executeQuery(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'idx_sensor_type_time'")) {
                assertTrue(indexes.next());
                assertEquals(1, indexes.getInt(1));
            }
        }
    }

    private void createLegacySchema(DriverManagerDataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE sensor_readings (
                        id varchar(255) not null,
                        recorded_at timestamp not null,
                        site_id varchar(255) not null,
                        sensor_type varchar(255) not null
                            check (sensor_type in ('temperature','humidity','gas','smoke')),
                        unit varchar(255) not null,
                        reading_value float not null,
                        zone varchar(255) not null,
                        data_source varchar(16) not null default 'LIVE'
                            check (data_source in ('LIVE','DEMO')),
                        primary key (id)
                    )
                    """);
            statement.execute("CREATE INDEX idx_sensor_type_time ON sensor_readings(sensor_type, recorded_at)");
            statement.execute("""
                    INSERT INTO sensor_readings (
                        id, recorded_at, site_id, sensor_type, unit, reading_value, zone, data_source
                    ) VALUES ('legacy-reading', CURRENT_TIMESTAMP, 'plant-a', 'temperature',
                        '°C', 27, 'Zone A', 'DEMO')
                    """);
        }
    }
}
