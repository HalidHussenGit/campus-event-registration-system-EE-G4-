package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConnectionTest {

    @Test
    void connectsAndAlignsSessionTimeWithLocalClock() throws Exception {
        try (Connection conn = DatabaseConnection.getConnection()) {
            assertFalse(conn.isClosed());
            try (PreparedStatement stmt = conn.prepareStatement("SELECT NOW()");
                 ResultSet rs = stmt.executeQuery()) {
                assertTrue(rs.next());
                LocalDateTime dbNow = rs.getTimestamp(1).toLocalDateTime();
                long diffSeconds = Math.abs(Duration.between(dbNow, LocalDateTime.now()).getSeconds());
                assertTrue(diffSeconds < 120,
                        "Expected DB NOW() and Java LocalDateTime.now() within 120s, diff=" + diffSeconds);
            }
        }
    }
}
