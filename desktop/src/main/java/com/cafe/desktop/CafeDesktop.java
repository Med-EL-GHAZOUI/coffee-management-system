package com.cafe.desktop;

import com.cafe.desktop.navigation.LoginView;
import com.cafe.desktop.services.ApiClient;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class CafeDesktop extends Application {
    @Override
    public void start(Stage stage) {
        ApiClient api = new ApiClient();
        Scene scene = new Scene(new LoginView(api), 1280, 800);
        scene.getStylesheets().add(CafeDesktop.class.getResource("/theme.css").toExternalForm());
        stage.setTitle("Café Manager");
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
