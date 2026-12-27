
package com.sit.campusevents.controllers;

import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import com.sit.campusevents.utils.ValidationUtil;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.SQLException;

public class LoginController {

    private static final String ORANGE = "#E65B35";
    private static final String DARK_ORANGE = "#C74726";
    private static final String TEXT = "#292929";
    private static final String MUTED = "#777777";
    private static final String BORDER = "#E3E3E3";
    private static final String LIGHT_ORANGE = "#FFF5F0";

    private final StackPane root = new StackPane();
    private final AuthService authService = new AuthService();

    public LoginController() {
        root.setStyle("-fx-background-color: white;");
        showLogin(false);
    }

    public Parent getView() {
        return root;
    }

    // Creates the common page layout

private HBox createPage(VBox form) {

    HBox page = new HBox();
    page.setAlignment(Pos.CENTER);
    page.setStyle("-fx-background-color: #EEEEEE;");

    VBox panel = new VBox(18);
    panel.setAlignment(Pos.CENTER_LEFT);
    panel.setPrefWidth(470);
    panel.setMaxWidth(470);
    panel.setPadding(new Insets(30));

    panel.setStyle(
            "-fx-background-color: white;" +
            "-fx-border-color: #C9C9C9;" +
            "-fx-border-width: 1;"
    );

    Label logo = new Label("SIT EVENTS");
    logo.setStyle(
            "-fx-font-size: 23px;" +
            "-fx-font-weight: bold;" +
            "-fx-text-fill: #E65B35;"
    );

    Label institution = new Label(
            "SHAGGAR INSTITUTE OF TECHNOLOGY"
    );

    institution.setStyle(
            "-fx-font-size: 11px;" +
            "-fx-text-fill: #666666;"
    );

    Region separator = new Region();
    separator.setPrefHeight(2);
    separator.setMaxHeight(2);
    separator.setStyle("-fx-background-color: #E65B35;");

    panel.getChildren().addAll(
            logo,
            institution,
            separator,
            form
    );

    page.getChildren().add(panel);

    return page;
}

    // LOGIN SCREEN
    private void showLogin(boolean adminMode) {

        VBox form = new VBox(16);
        form.setMaxWidth(410);

        Label eyebrow = new Label("ACCOUNT ACCESS");
        eyebrow.setStyle(
                "-fx-text-fill: " + ORANGE + ";" +
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;"
        );

        Label heading = new Label(
                adminMode ? "Administrator Login" : "Welcome back"
        );
        heading.setStyle(
                "-fx-font-size: 28px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        Label subtitle = new Label(
                adminMode
                        ? "Sign in to manage SIT campus events."
                        : "Enter your details to access your account."
        );
        subtitle.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-text-fill: " + MUTED + ";"
        );

        Button userTab = new Button("User");
        Button adminTab = new Button("Administrator");

        userTab.setMaxWidth(Double.MAX_VALUE);
        adminTab.setMaxWidth(Double.MAX_VALUE);

        userTab.setStyle(tabStyle(!adminMode));
        adminTab.setStyle(tabStyle(adminMode));

        userTab.setOnAction(e -> showLogin(false));
        adminTab.setOnAction(e -> showLogin(true));

        HBox tabs = new HBox(8, userTab, adminTab);
        HBox.setHgrow(userTab, Priority.ALWAYS);
        HBox.setHgrow(adminTab, Priority.ALWAYS);

        TextField emailField = new TextField();
        emailField.setPromptText("Enter your email address");
        styleInput(emailField);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Enter your password");
        styleInput(passwordField);

        Label loginBanner = UiHelper.createFeedbackBanner();
        Button loginButton = createPrimaryButton("Sign in");

        Runnable doLogin = () -> {
            UiHelper.clearBanner(loginBanner);
            String enteredEmail = emailField.getText();
            String enteredPass = passwordField.getText();
            try {
                String cleanEmail = ValidationUtil.validateEmail(enteredEmail, "Email address", true);
                if (enteredPass == null || enteredPass.isEmpty()) {
                    throw new IllegalArgumentException("Password is required.");
                }
                passwordField.clear();
                authenticate(cleanEmail, enteredPass, adminMode, loginBanner);
            } catch (IllegalArgumentException ex) {
                passwordField.clear();
                UiHelper.showErrorBanner(loginBanner, ex.getMessage());
            }
        };

        loginButton.setOnAction(e -> doLogin.run());
        emailField.setOnAction(e -> passwordField.requestFocus());
        passwordField.setOnAction(e -> doLogin.run());

        Button registerButton = new Button("Create an account");
        registerButton.setStyle(linkStyle());
        registerButton.setOnAction(e -> showRegistration());

        form.getChildren().addAll(
                eyebrow,
                heading,
                subtitle,
                tabs,
                loginBanner,
                createField("Email address", emailField),
                createField("Password", passwordField),
                loginButton
        );

        if (!adminMode) {
            Label accountText = new Label("Don't have an account?");
            accountText.setStyle("-fx-text-fill: " + MUTED + ";");

            HBox registerRow = new HBox(
                    5,
                    accountText,
                    registerButton
            );
            registerRow.setAlignment(Pos.CENTER);

            Button guestButton = new Button("Continue as Guest");
            guestButton.setMaxWidth(Double.MAX_VALUE);
            guestButton.setPrefHeight(42);
            guestButton.setStyle(secondaryButtonStyle());
            guestButton.setOnAction(e -> showGuestNotice());

            form.getChildren().addAll(registerRow, guestButton);
        }

        root.getChildren().setAll(createPage(form));
    }

    // REGISTRATION SCREEN
    private void showRegistration() {

        VBox form = new VBox(11);
        form.setMaxWidth(410);

        Label eyebrow = new Label("NEW ACCOUNT");
        eyebrow.setStyle(
                "-fx-text-fill: " + ORANGE + ";" +
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;"
        );

        Label heading = new Label("Create your account");
        heading.setStyle(
                "-fx-font-size: 26px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        Label subtitle = new Label(
                "Join the SIT campus events community."
        );
        subtitle.setStyle("-fx-text-fill: " + MUTED + ";");

        Label regBanner = UiHelper.createFeedbackBanner();

        TextField firstNameField = new TextField();
        firstNameField.setPromptText("First name");
        styleInput(firstNameField);
        Label firstNameError = UiHelper.createFieldErrorLabel();

        TextField lastNameField = new TextField();
        lastNameField.setPromptText("Last name");
        styleInput(lastNameField);
        Label lastNameError = UiHelper.createFieldErrorLabel();

        HBox nameRow = new HBox(12,
                UiHelper.createField("First name", firstNameField, firstNameError),
                UiHelper.createField("Last name", lastNameField, lastNameError));
        HBox.setHgrow(nameRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(nameRow.getChildren().get(1), Priority.ALWAYS);

        TextField emailField = new TextField();
        emailField.setPromptText("Enter your email (e.g., name@example.com)");
        styleInput(emailField);
        Label emailError = UiHelper.createFieldErrorLabel();

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("At least 6 characters");
        styleInput(passwordField);
        Label passwordError = UiHelper.createFieldErrorLabel();

        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("Confirm your password");
        styleInput(confirmField);
        Label confirmError = UiHelper.createFieldErrorLabel();

        Button createButton = createPrimaryButton("Create account");

        Runnable doRegister = () -> {
            UiHelper.clearBanner(regBanner);
            UiHelper.setFieldError(firstNameError, null);
            UiHelper.setFieldError(lastNameError, null);
            UiHelper.setFieldError(emailError, null);
            UiHelper.setFieldError(passwordError, null);
            UiHelper.setFieldError(confirmError, null);

            boolean valid = true;
            String cleanFirst = null;
            String cleanLast = null;
            String cleanEmail = null;

            try {
                cleanFirst = ValidationUtil.validatePersonName(firstNameField.getText(), "First name");
            } catch (IllegalArgumentException ex) {
                UiHelper.setFieldError(firstNameError, ex.getMessage());
                valid = false;
            }

            try {
                cleanLast = ValidationUtil.validatePersonName(lastNameField.getText(), "Last name");
            } catch (IllegalArgumentException ex) {
                UiHelper.setFieldError(lastNameError, ex.getMessage());
                valid = false;
            }

            try {
                cleanEmail = ValidationUtil.validateEmail(emailField.getText(), "Email address", true);
            } catch (IllegalArgumentException ex) {
                UiHelper.setFieldError(emailError, ex.getMessage());
                valid = false;
            }

            String pass = passwordField.getText() == null ? "" : passwordField.getText();
            try {
                ValidationUtil.validatePassword(pass, true);
            } catch (IllegalArgumentException ex) {
                UiHelper.setFieldError(passwordError, ex.getMessage());
                valid = false;
            }

            String confirm = confirmField.getText() == null ? "" : confirmField.getText();
            if (!pass.equals(confirm)) {
                UiHelper.setFieldError(confirmError, "Passwords do not match.");
                valid = false;
            }

            if (!valid) {
                UiHelper.showErrorBanner(regBanner, "Please fix the highlighted fields before continuing.");
                return;
            }

            try {
                authService.registerUser(cleanFirst, cleanLast, cleanEmail, pass);
                showAlert(
                        Alert.AlertType.INFORMATION,
                        "Account created successfully. You can now sign in."
                );
                showLogin(false);
            } catch (IllegalArgumentException ex) {
                String msg = ex.getMessage();
                if (msg != null && msg.toLowerCase().contains("email")) {
                    UiHelper.setFieldError(emailError, msg);
                }
                UiHelper.showErrorBanner(regBanner, msg);
            } catch (SQLException ex) {
                UiHelper.showErrorBanner(regBanner, ErrorHandler.toUserMessage(ex, "Account creation"));
            }
        };

        createButton.setOnAction(e -> doRegister.run());
        confirmField.setOnAction(e -> doRegister.run());

        Button backButton = new Button("Back to login");
        backButton.setStyle(linkStyle());
        backButton.setOnAction(e -> showLogin(false));

        form.getChildren().addAll(
                eyebrow,
                heading,
                subtitle,
                regBanner,
                nameRow,
                UiHelper.createField("Email address", emailField, emailError),
                UiHelper.createField("Password", passwordField, passwordError),
                UiHelper.createField("Confirm password", confirmField, confirmError),
                createButton,
                backButton
        );

        root.getChildren().setAll(createPage(form));
    }

    // LOGIN AUTHENTICATION
    private void authenticate(
            String email,
            String password,
            boolean adminMode,
            Label loginBanner
    ) {
        try {
            Person person = authService.loginUser(email, password);

            if (person == null) {
                UiHelper.showErrorBanner(loginBanner, "Incorrect email or password.");
                return;
            }

            boolean isAdmin = person.getRole() == UserRole.ADMIN
                    || person.getRole() == UserRole.ORGANIZER;

            if (isAdmin != adminMode) {
                authService.logout();
                UiHelper.showErrorBanner(
                        loginBanner,
                        adminMode
                                ? "This account is not an administrator."
                                : "Please use Administrator login for admin accounts."
                );
                return;
            }

            if (isAdmin) {
                DashboardController dashboard = new DashboardController(
                        person.getUserId(),
                        () -> {
                            authService.logout();
                            showLogin(false);
                        }
                );
                root.getChildren().setAll(dashboard.getView());
            } else {
                StudentPortalController studentPortal = new StudentPortalController(
                        person,
                        () -> {
                            authService.logout();
                            showLogin(false);
                        }
                );
                root.getChildren().setAll(studentPortal.getView());
            }

        } catch (IllegalStateException | SQLException ex) {
            UiHelper.showErrorBanner(loginBanner, ErrorHandler.toUserMessage(ex, "Sign in"));
        }
    }

    private void showGuestNotice() {
        Person current = SessionManager.getCurrentUser();
        if (current != null && current.getRole() != null && current.getRole().isOrganizerRole()) {
            showAlert(Alert.AlertType.WARNING, "Administrators cannot enter the guest portal while signed in.");
            return;
        }
        authService.logout();
        StudentPortalController guestPortal = new StudentPortalController(
                null,
                () -> showLogin(false)
        );
        root.getChildren().setAll(guestPortal.getView());
    }

    // UI HELPERS
    private VBox createField(String title, Control input) {

        Label label = new Label(title);
        label.setStyle(
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        VBox field = new VBox(7, label, input);
        return field;
    }


private void styleInput(Control input) {

    input.setStyle(
            "-fx-background-color: white;" +
            "-fx-border-color: #BBBBBB;" +
            "-fx-border-radius: 0;" +
            "-fx-background-radius: 0;" +
            "-fx-padding: 8;" +
            "-fx-font-size: 13px;"
    );

    input.setPrefHeight(38);
    input.setMaxWidth(Double.MAX_VALUE);
}




private Button createPrimaryButton(String text) {

    Button button = new Button(text);

    button.setMaxWidth(Double.MAX_VALUE);
    button.setPrefHeight(38);

    button.setStyle(
            "-fx-background-color: #E65B35;" +
            "-fx-text-fill: white;" +
            "-fx-font-size: 13px;" +
            "-fx-font-weight: bold;" +
            "-fx-background-radius: 0;" +
            "-fx-cursor: hand;"
    );

    return button;
}

    private String tabStyle(boolean active) {
        return active
                ? "-fx-background-color: " + ORANGE + ";" +
                  "-fx-text-fill: white;" +
                  "-fx-background-radius: 5;" +
                  "-fx-padding: 10 15;"
                : "-fx-background-color: #F3F3F3;" +
                  "-fx-text-fill: " + TEXT + ";" +
                  "-fx-background-radius: 5;" +
                  "-fx-padding: 10 15;";
    }

    private String secondaryButtonStyle() {
        return "-fx-background-color: white;" +
                "-fx-text-fill: " + ORANGE + ";" +
                "-fx-border-color: " + ORANGE + ";" +
                "-fx-border-radius: 5;" +
                "-fx-background-radius: 5;" +
                "-fx-cursor: hand;";
    }

    private String linkStyle() {
        return "-fx-background-color: transparent;" +
                "-fx-text-fill: " + ORANGE + ";" +
                "-fx-underline: true;" +
                "-fx-cursor: hand;";
    }

    private void showAlert(
            Alert.AlertType type,
            String message
    ) {
        Alert alert = new Alert(type);
        alert.setTitle("SIT Events");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
