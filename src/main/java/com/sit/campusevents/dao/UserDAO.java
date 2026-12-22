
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
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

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

        String sql = """
                INSERT INTO users
                (full_name, email, password_hash, role,
                 institutional_id, department)
                VALUES (?, ?, ?, 'USER', ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, student.getFullName());
            statement.setString(2, student.getEmail());
            statement.setString(3, student.getPasswordHash());
            statement.setString(4, student.getInstitutionalId());
            statement.setString(5, student.getDepartment());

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
public void saveAdmin(Organizer organizer) throws SQLException {

    String checkSql =
            "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'";

    String insertSql = """
            INSERT INTO users
            (full_name, email, password_hash, role)
            VALUES (?, ?, ?, 'ADMIN')
            """;

    try (Connection connection = DatabaseConnection.getConnection()) {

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

            statement.setString(1, organizer.getFullName());
            statement.setString(2, organizer.getEmail());
            statement.setString(3, organizer.getPasswordHash());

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

        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, institutional_id, department, account_status
                FROM users
                WHERE email = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return mapPerson(result);
            }
        }
    }

    public Person findById(long userId) throws SQLException {

        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, institutional_id, department, account_status
                FROM users
                WHERE user_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return mapPerson(result);
            }
        }
    }

    private Person mapPerson(ResultSet result) throws SQLException {
        UserRole role = UserRole.valueOf(result.getString("role"));

        Person person;

        if (role == UserRole.USER || role == UserRole.STUDENT) {
            person = new Student();
        } else {
            person = new Organizer();
        }

        person.setUserId(result.getLong("user_id"));
        person.setFullName(result.getString("full_name"));
        person.setEmail(result.getString("email"));
        person.setPasswordHash(result.getString("password_hash"));
        person.setRole(role);
        person.setInstitutionalId(result.getString("institutional_id"));
        person.setDepartment(result.getString("department"));
        person.setAccountStatus(result.getString("account_status"));

        return person;
    }

    public boolean updateProfile(long userId, String fullName, String department) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, department = ? WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, fullName);
            statement.setString(2, department);
            statement.setLong(3, userId);
            return statement.executeUpdate() > 0;
        }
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
        String sql = """
                SELECT user_id, full_name, email, password_hash,
                       role, institutional_id, department, account_status
                FROM users
                ORDER BY user_id ASC
                """;
        List<Person> users = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                users.add(mapPerson(result));
            }
        }
        return users;
    }
}
