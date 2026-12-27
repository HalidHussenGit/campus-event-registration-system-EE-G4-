
package com.sit.campusevents.services;
import com.sit.campusevents.models.Organizer;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.utils.PasswordUtil;
import com.sit.campusevents.utils.ValidationUtil;

import java.sql.SQLException;
import java.util.Arrays;

public class AuthService {

    private final UserDAO userDAO = new UserDAO();

    // Register a new ordinary user with explicit first and last name
    public Student registerUser(
            String firstName,
            String lastName,
            String email,
            String password
    ) throws SQLException {
        String cleanFirst = ValidationUtil.validatePersonName(firstName, "First name");
        String cleanLast = ValidationUtil.validatePersonName(lastName, "Last name");
        String cleanEmail = ValidationUtil.validateEmail(email, "Email address", true);
        ValidationUtil.validatePassword(password, true);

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
        student.setNameParts(cleanFirst, cleanLast);
        student.setEmail(cleanEmail);
        student.setPasswordHash(passwordHash);
        student.setRole(UserRole.USER);
        student.setAccountStatus("ACTIVE");

        userDAO.saveUser(student);
        return student;
    }

    // Register a new ordinary user (full-name compatibility overload)
    public Student registerUser(
            String fullName,
            String email,
            String password
    ) throws SQLException {

        String cleanName = ValidationUtil.validatePersonName(fullName, "Full name");
        String cleanEmail = ValidationUtil.validateEmail(email, "Email address", true);
        ValidationUtil.validatePassword(password, true);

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

        int spaceIdx = cleanName.indexOf(' ');
        if (spaceIdx > 0) {
            student.setNameParts(cleanName.substring(0, spaceIdx), cleanName.substring(spaceIdx + 1).trim());
        } else {
            student.setNameParts(cleanName, null);
        }
        student.setFullName(cleanName);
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

    String cleanName = ValidationUtil.validatePersonName(fullName, "Full name");
    String cleanEmail = ValidationUtil.validateEmail(email, "Email address", true);
    ValidationUtil.validatePassword(password, true);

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

    int spaceIdx = cleanName.indexOf(' ');
    if (spaceIdx > 0) {
        admin.setNameParts(cleanName.substring(0, spaceIdx), cleanName.substring(spaceIdx + 1).trim());
    } else {
        admin.setNameParts(cleanName, null);
    }
    admin.setFullName(cleanName);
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
