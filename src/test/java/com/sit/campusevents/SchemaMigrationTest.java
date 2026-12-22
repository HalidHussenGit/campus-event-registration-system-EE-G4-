package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaMigrationTest {

    @Test
    void migrationSqlIsNonDestructiveAndLiveTablesExist() throws Exception {
        String migrationSql = Files.readString(
                Path.of("database", "migrations", "001_non_destructive_updates.sql"),
                StandardCharsets.UTF_8
        ).toUpperCase();

        assertFalse(migrationSql.contains("DROP TABLE"));
        assertFalse(migrationSql.contains("TRUNCATE "));
        assertFalse(migrationSql.contains("DELETE FROM "));
        assertTrue(migrationSql.contains("CREATE TABLE IF NOT EXISTS"));

        Set<String> tables = new HashSet<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SHOW TABLES");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                tables.add(rs.getString(1).toLowerCase());
            }
        }

        for (String expected : Set.of(
                "users", "events", "campus_locations", "event_locations",
                "ticket_types", "registrations", "guests", "attendance")) {
            assertTrue(tables.contains(expected), "Missing table: " + expected);
        }
    }
}
