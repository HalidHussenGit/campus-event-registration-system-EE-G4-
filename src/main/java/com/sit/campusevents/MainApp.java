package com.sit.campusevents;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {

        Label message = new Label("Campus Event Registration System");

        message.setStyle(
            "-fx-font-size: 24px;" +
            "-fx-font-weight: bold;"
        );

        StackPane root = new StackPane(message);

        Scene scene = new Scene(root, 900, 600);

        primaryStage.setTitle("Campus Event Registration System");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}