package com.sit.campusevents.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String DEFAULT_HOST = "localhost";
    private static final String DEFAULT_PORT = "3306";
    private static final String DEFAULT_DB_NAME = "campus_event_registration";

    public static Connection getConnection() throws SQLException {
        String host = getEnvOrDefault("DB_HOST", DEFAULT_HOST);
        String port = getEnvOrDefault("DB_PORT", DEFAULT_PORT);
        String dbName = getEnvOrDefault("DB_NAME", DEFAULT_DB_NAME);

        String user = getFirstEnv("DB_USER", "CAMPUS_DB_USER");
        String password = getFirstEnv("DB_PASSWORD", "CAMPUS_DB_PASSWORD");

        if (user == null || user.isBlank() || password == null) {
            throw new IllegalStateException(
                    "Database credentials are not configured. Set DB_USER/DB_PASSWORD or CAMPUS_DB_USER/CAMPUS_DB_PASSWORD."
            );
        }

        String url = "jdbc:mysql://" + host + ":" + port + "/" + dbName
                + "?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=SERVER";

        return DriverManager.getConnection(url, user, password);
    }

    private static String getEnvOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val.trim() : fallback;
    }

    private static String getFirstEnv(String primary, String secondary) {
        String val = System.getenv(primary);
        if (val != null && !val.isBlank()) {
            return val;
        }
        val = System.getenv(secondary);
        return (val != null && !val.isBlank()) ? val : null;
    }
}
