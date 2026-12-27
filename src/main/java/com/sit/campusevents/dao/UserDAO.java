
package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.Organizer;
import com.sit.campusevents.models.UserRole;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    public boolean hasSplitNameColumns() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return hasSplitNameColumns(connection);
        }
    }

    private boolean hasSplitNameColumns(Connection connection) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'users'
                  AND COLUMN_NAME IN ('first_name', 'last_name')
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() && rs.getInt(1) == 2;
        }
    }

    // Check whether an email is already registered
    public boolean emailExists(String email) throws SQLException {

        String sql = "SELECT 1 FROM users WHERE email = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    // Register a new ordinary user
    public void saveUser(Student student) throws SQLException {

        String insertLegacySql = """
                INSERT INTO users
                (full_name, email, password_hash, role,
                 institutional_id, department)
                VALUES (?, ?, ?, 'USER', ?, ?)
                """;

        String insertSplitSql = """
                INSERT INTO users
                (full_name, first_name, last_name, email, password_hash, role,
                 institutional_id, department)
                VALUES (?, ?, ?, ?, ?, 'USER', ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasSplit = hasSplitNameColumns(connection);
            String sql = hasSplit ? insertSplitSql : insertLegacySql;

            try (PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {

                int idx = 1;
                String computedFull = student.getFullName();
                statement.setString(idx++, computedFull);
                if (hasSplit) {
                    if (student.getFirstName() == null) {
                        statement.setNull(idx++, Types.VARCHAR);
                    } else {
                        statement.setString(idx++, student.getFirstName());
                    }
                    if (student.getLastName() == null) {
                        statement.setNull(idx++, Types.VARCHAR);
                    } else {
                        statement.setString(idx++, student.getLastName());
                    }
                }
                statement.setString(idx++, student.getEmail());
                statement.setString(idx++, student.getPasswordHash());
                statement.setString(idx++, student.getInstitutionalId());
                statement.setString(idx, student.getDepartment());

                try {
                    statement.executeUpdate();
                } catch (SQLException ex) {
                    if ("23000".equals(ex.getSQLState())) {
                        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
                        if (msg.contains("institutional_id")) {
                            throw new IllegalArgumentException("This institutional ID is already registered.");
                        }
                        throw new IllegalArgumentException("An account with this email already exists.");
                    }
                    throw ex;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        student.setUserId(keys.getLong(1));
                    }
                }

                student.setRole(UserRole.USER);
                student.setAccountStatus("ACTIVE");
            }
        }
    }
public void saveAdmin(Organizer organizer) throws SQLException {

    String checkSql =
            "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'";

    try (Connection connection = DatabaseConnection.getConnection()) {
        boolean hasSplit = hasSplitNameColumns(connection);
        String insertSql = hasSplit
                ? """
                INSERT INTO users
                (full_name, first_name, last_name, email, password_hash, role)
                VALUES (?, ?, ?, ?, ?, 'ADMIN')
                """
                : """
                INSERT INTO users
                (full_name, email, password_hash, role)
                VALUES (?, ?, ?, 'ADMIN')
                """;

        try (PreparedStatement check =
                     connection.prepareStatement(checkSql);
             ResultSet result = check.executeQuery()) {

            result.next();

            if (result.getInt(1) > 0) {
                throw new SQLException(
                        "An administrator account already exists."
                );
            }
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             insertSql,
                             Statement.RETURN_GENERATED_KEYS
                     )) {

            int idx = 1;
            statement.setString(idx++, organizer.getFullName());
            if (hasSplit) {
                if (organizer.getFirstName() == null) {
                    statement.setNull(idx++, Types.VARCHAR);
                } else {
                    statement.setString(idx++, organizer.getFirstName());
                }
                if (organizer.getLastName() == null) {
                    statement.setNull(idx++, Types.VARCHAR);
                } else {
                    statement.setString(idx++, organizer.getLastName());
                }
            }
            statement.setString(idx++, organizer.getEmail());
            statement.setString(idx, organizer.getPasswordHash());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    organizer.setUserId(keys.getLong(1));
                }
            }
        }

        organizer.setRole(UserRole.ADMIN);
        organizer.setAccountStatus("ACTIVE");
    }
}
    // Find an active account using its email
    public Person findByEmail(String email) throws SQLException {
        Person person = findByEmailIncludingStatus(email);
        if (person == null || !"ACTIVE".equalsIgnoreCase(person.getAccountStatus())) {
            return null;
        }
        return person;
    }

    // Find an account using its email regardless of status (for explicit inactive rejection)
    public Person findByEmailIncludingStatus(String email) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasSplit = hasSplitNameColumns(connection);
            String sql = hasSplit
                    ? """
                    SELECT user_id, full_name, first_name, last_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    WHERE email = ?
                    """
                    : """
                    SELECT user_id, full_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    WHERE email = ?
                    """;

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, email);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return mapPerson(result, hasSplit);
                }
            }
        }
    }

    public Person findById(long userId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasSplit = hasSplitNameColumns(connection);
            String sql = hasSplit
                    ? """
                    SELECT user_id, full_name, first_name, last_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    WHERE user_id = ?
                    """
                    : """
                    SELECT user_id, full_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    WHERE user_id = ?
                    """;

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return mapPerson(result, hasSplit);
                }
            }
        }
    }

    private Person mapPerson(ResultSet result, boolean hasSplit) throws SQLException {
        UserRole role = UserRole.valueOf(result.getString("role"));

        Person person;

        if (role == UserRole.USER || role == UserRole.STUDENT) {
            person = new Student();
        } else {
            person = new Organizer();
        }

        person.setUserId(result.getLong("user_id"));
        String dbFullName = result.getString("full_name");
        if (hasSplit) {
            person.setNameParts(result.getString("first_name"), result.getString("last_name"));
        } else if (dbFullName != null && !dbFullName.isBlank()) {
            String trimmed = dbFullName.trim();
            int spaceIdx = trimmed.indexOf(' ');
            if (spaceIdx > 0) {
                person.setNameParts(trimmed.substring(0, spaceIdx), trimmed.substring(spaceIdx + 1).trim());
            } else {
                person.setNameParts(trimmed, null);
            }
        }
        // Always preserve exact full_name column value for backward compatibility
        person.setFullName(dbFullName);
        person.setEmail(result.getString("email"));
        person.setPasswordHash(result.getString("password_hash"));
        person.setRole(role);
        person.setInstitutionalId(result.getString("institutional_id"));
        person.setDepartment(result.getString("department"));
        person.setAccountStatus(result.getString("account_status"));

        return person;
    }

    public boolean updateProfile(long userId, String firstName, String lastName, String department)
            throws SQLException {
        String combined = Person.combineNames(firstName, lastName);
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasSplit = hasSplitNameColumns(connection);
            if (hasSplit) {
                String sql = "UPDATE users SET full_name = ?, first_name = ?, last_name = ?, department = ? WHERE user_id = ?";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, combined);
                    if (firstName == null || firstName.isBlank()) {
                        statement.setNull(2, Types.VARCHAR);
                    } else {
                        statement.setString(2, firstName.trim());
                    }
                    if (lastName == null || lastName.isBlank()) {
                        statement.setNull(3, Types.VARCHAR);
                    } else {
                        statement.setString(3, lastName.trim());
                    }
                    statement.setString(4, department);
                    statement.setLong(5, userId);
                    return statement.executeUpdate() > 0;
                }
            }
            String sql = "UPDATE users SET full_name = ?, department = ? WHERE user_id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, combined);
                statement.setString(2, department);
                statement.setLong(3, userId);
                return statement.executeUpdate() > 0;
            }
        }
    }

    public boolean updateProfile(long userId, String fullName, String department) throws SQLException {
        String trimmed = fullName == null ? null : fullName.trim();
        String first = null;
        String last = null;
        if (trimmed != null && !trimmed.isBlank()) {
            int idx = trimmed.indexOf(' ');
            if (idx > 0) {
                first = trimmed.substring(0, idx);
                last = trimmed.substring(idx + 1).trim();
            } else {
                first = trimmed;
            }
        }
        return updateProfile(userId, first, last, department);
    }

    public boolean updateAccountStatus(long userId, String accountStatus) throws SQLException {
        String sql = "UPDATE users SET account_status = ? WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountStatus);
            statement.setLong(2, userId);
            return statement.executeUpdate() > 0;
        }
    }

    public List<Person> listAllUsers() throws SQLException {
        List<Person> users = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasSplit = hasSplitNameColumns(connection);
            String sql = hasSplit
                    ? """
                    SELECT user_id, full_name, first_name, last_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    ORDER BY user_id ASC
                    """
                    : """
                    SELECT user_id, full_name, email, password_hash,
                           role, institutional_id, department, account_status
                    FROM users
                    ORDER BY user_id ASC
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    users.add(mapPerson(result, hasSplit));
                }
            }
        }
        return users;
    }
}
