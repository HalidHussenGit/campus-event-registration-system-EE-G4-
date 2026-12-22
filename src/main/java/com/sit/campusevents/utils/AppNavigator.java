package com.sit.campusevents.utils;

import com.sit.campusevents.controllers.LoginController;
import com.sit.campusevents.services.SessionManager;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Central scene-root navigator keeping the primary Stage and window dimensions intact.
 */
public final class AppNavigator {

    private static Stage primaryStage;

    private AppNavigator() {
    }

    public static void setPrimaryStage(Stage stage) {
        primaryStage = stage;
    }

    public static boolean hasPrimaryStage() {
        return primaryStage != null;
    }

    public static void navigateTo(Parent view) {
        if (primaryStage == null || view == null) {
            return;
        }
        Scene scene = primaryStage.getScene();
        if (scene == null) {
            primaryStage.setScene(new Scene(view, 1200, 780));
        } else {
            scene.setRoot(view);
        }
    }

    public static void logoutToLogin() {
        SessionManager.clearSession();
        if (primaryStage != null) {
            LoginController loginController = new LoginController();
            navigateTo(loginController.getView());
        }
    }
}
