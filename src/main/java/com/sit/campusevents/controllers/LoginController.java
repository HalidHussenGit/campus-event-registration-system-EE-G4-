
package com.sit.campusevents.controllers;

import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.services.AuthService;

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

        Button loginButton = createPrimaryButton("Sign in");

        Runnable doLogin = () -> {
            String enteredEmail = emailField.getText();
            String enteredPass = passwordField.getText();
            passwordField.clear();
            authenticate(enteredEmail, enteredPass, adminMode);
        };

        loginButton.setOnAction(e -> doLogin.run());
        emailField.setOnAction(e -> passwordField.requestFocus());
        passwordField.setOnAction(e -> doLogin.run());

        Button registerButton = new Button("Create an account");
        registerButton.setStyle(linkStyle());
        registerButton.setOnAction(e -> showRegistration());

        Button guestButton = new Button("Continue as Guest");
        guestButton.setMaxWidth(Double.MAX_VALUE);
        guestButton.setPrefHeight(42);
        guestButton.setStyle(secondaryButtonStyle());
        guestButton.setOnAction(e -> showGuestNotice());

        form.getChildren().addAll(
                eyebrow,
                heading,
                subtitle,
                new Label(""),
                tabs,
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

            form.getChildren().add(registerRow);
        }

        form.getChildren().add(guestButton);

        root.getChildren().setAll(createPage(form));
    }

    // REGISTRATION SCREEN
    private void showRegistration() {

        VBox form = new VBox(13);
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

        TextField nameField = new TextField();
        nameField.setPromptText("Enter your full name");
        styleInput(nameField);

        TextField emailField = new TextField();
        emailField.setPromptText("Enter your email");
        styleInput(emailField);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("At least 6 characters");
        styleInput(passwordField);

        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("Confirm your password");
        styleInput(confirmField);

        Button createButton = createPrimaryButton("Create account");

        Runnable doRegister = () -> {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            String mail = emailField.getText() == null ? "" : emailField.getText().trim();
            if (name.length() > 100) {
                showAlert(Alert.AlertType.ERROR, "Full name cannot exceed 100 characters.");
                return;
            }
            if (mail.length() > 150) {
                showAlert(Alert.AlertType.ERROR, "Email cannot exceed 150 characters.");
                return;
            }
            if (!passwordField.getText().equals(confirmField.getText())) {
                showAlert(
                        Alert.AlertType.ERROR,
                        "The passwords do not match."
                );
                return;
            }

            try {
                authService.registerUser(
                        name,
                        mail,
                        passwordField.getText()
                );

                showAlert(
                        Alert.AlertType.INFORMATION,
                        "Your account was created successfully."
                );

                showLogin(false);

            } catch (IllegalArgumentException | SQLException ex) {
                showAlert(Alert.AlertType.ERROR, ex.getMessage());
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
                createField("Full name", nameField),
                createField("Email address", emailField),
                createField("Password", passwordField),
                createField("Confirm password", confirmField),
                createButton,
                backButton
        );

        root.getChildren().setAll(createPage(form));
    }

    // LOGIN AUTHENTICATION
    private void authenticate(
            String email,
            String password,
            boolean adminMode
    ) {
        try {
            Person person = authService.loginUser(email, password);

            if (person == null) {
                showAlert(
                        Alert.AlertType.ERROR,
                        "Incorrect email or password."
                );
                return;
            }

            boolean isAdmin = person.getRole() == UserRole.ADMIN
                    || person.getRole() == UserRole.ORGANIZER;

            if (isAdmin != adminMode) {
                authService.logout();
                showAlert(
                        Alert.AlertType.ERROR,
                        adminMode
                                ? "This account is not an administrator."
                                : "Please use administrator login."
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

        } catch (IllegalStateException ex) {
            showAlert(
                    Alert.AlertType.ERROR,
                    ex.getMessage()
            );
        } catch (SQLException ex) {
            showAlert(
                    Alert.AlertType.ERROR,
                    "Database error: " + ex.getMessage()
            );
        }
    }

    private void showGuestNotice() {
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
