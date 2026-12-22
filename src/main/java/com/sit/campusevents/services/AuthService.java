
package com.sit.campusevents.services;
import com.sit.campusevents.models.Organizer;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.utils.PasswordUtil;

import java.sql.SQLException;
import java.util.Arrays;

public class AuthService {

    private final UserDAO userDAO = new UserDAO();

    // Register a new ordinary user
    public Student registerUser(
            String fullName,
            String email,
            String password
    ) throws SQLException {

        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (fullName.trim().length() > 100) {
            throw new IllegalArgumentException("Full name cannot exceed 100 characters.");
        }

        if (email == null || !email.trim().matches(
                "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (email.trim().length() > 150) {
            throw new IllegalArgumentException("Email address cannot exceed 150 characters.");
        }

        if (password == null || password.isBlank() || password.length() < 6) {
            throw new IllegalArgumentException(
                    "Password must contain at least 6 non-blank characters."
            );
        }
        if (password.length() > 128) {
            throw new IllegalArgumentException("Password cannot exceed 128 characters.");
        }

        String cleanEmail = email.trim().toLowerCase();

        if (userDAO.emailExists(cleanEmail)) {
            throw new IllegalArgumentException(
                    "An account with this email already exists."
            );
        }

        char[] passwordCharacters = password.toCharArray();

        String passwordHash;

        try {
            passwordHash = PasswordUtil.hashPassword(passwordCharacters);
        } finally {
            Arrays.fill(passwordCharacters, '\0');
        }

        Student student = new Student();

        student.setFullName(fullName.trim());
        student.setEmail(cleanEmail);
        student.setPasswordHash(passwordHash);
        student.setRole(UserRole.USER);
        student.setAccountStatus("ACTIVE");

        userDAO.saveUser(student);

        return student;
    }
    // Create the first and only administrator
public Organizer createAdmin(
        String fullName,
        String email,
        String password
) throws SQLException {

    if (fullName == null || fullName.trim().isEmpty()) {
        throw new IllegalArgumentException("Full name is required.");
    }
    if (fullName.trim().length() > 100) {
        throw new IllegalArgumentException("Full name cannot exceed 100 characters.");
    }

    if (email == null || !email.trim().matches(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
        throw new IllegalArgumentException("Enter a valid email address.");
    }
    if (email.trim().length() > 150) {
        throw new IllegalArgumentException("Email address cannot exceed 150 characters.");
    }

    if (password == null || password.isBlank() || password.length() < 6) {
        throw new IllegalArgumentException(
                "Password must contain at least 6 non-blank characters."
        );
    }
    if (password.length() > 128) {
        throw new IllegalArgumentException("Password cannot exceed 128 characters.");
    }

    String cleanEmail = email.trim().toLowerCase();

    if (userDAO.emailExists(cleanEmail)) {
        throw new IllegalArgumentException(
                "This email is already registered."
        );
    }

    char[] passwordCharacters = password.toCharArray();

    String passwordHash;

    try {
        passwordHash = PasswordUtil.hashPassword(passwordCharacters);
    } finally {
        Arrays.fill(passwordCharacters, '\0');
    }

    Organizer admin = new Organizer();

    admin.setFullName(fullName.trim());
    admin.setEmail(cleanEmail);
    admin.setPasswordHash(passwordHash);

    userDAO.saveAdmin(admin);

    return admin;
}

    // Log in an existing user or administrator
    public Person loginUser(
            String email,
            String password
    ) throws SQLException {

        if (email == null || password == null
                || email.trim().isEmpty() || password.isEmpty()) {
            return null;
        }

        Person person = userDAO.findByEmailIncludingStatus(
                email.trim().toLowerCase()
        );

        if (person == null) {
            return null;
        }

        char[] passwordCharacters = password.toCharArray();

        try {
            boolean valid = PasswordUtil.verifyPassword(
                    passwordCharacters,
                    person.getPasswordHash()
            );

            if (!valid) {
                return null;
            }

            if (!"ACTIVE".equalsIgnoreCase(person.getAccountStatus())) {
                throw new IllegalStateException(
                        "Your account is inactive. Please contact an administrator."
                );
            }

            SessionManager.setCurrentUser(person);
            return person;

        } finally {
            Arrays.fill(passwordCharacters, '\0');
        }
    }

    public void logout() {
        SessionManager.clearSession();
    }
}
