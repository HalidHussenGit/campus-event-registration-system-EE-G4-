
package com.sit.campusevents;

import com.sit.campusevents.controllers.LoginController;
import com.sit.campusevents.utils.AppNavigator;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {

        AppNavigator.setPrimaryStage(primaryStage);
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

        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
