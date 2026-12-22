
package com.sit.campusevents;

import com.sit.campusevents.controllers.LoginController;
import com.sit.campusevents.services.SessionManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {

        LoginController loginController = new LoginController();

        Scene scene = new Scene(
                loginController.getView(),
                1200,
                780
        );

        primaryStage.setTitle(
                "SIT Events | Shaggar Institute of Technology"
        );

        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(680);

        primaryStage.setOnCloseRequest(e -> SessionManager.clearSession());
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
