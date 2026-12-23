package com.cafe.desktop.navigation;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class LoginView extends StackPane {
    public LoginView(ApiClient api) {
        TextField server = new TextField(api.baseUrl());
        TextField username = new TextField();
        username.setPromptText("Nom d'utilisateur");
        PasswordField password = new PasswordField();
        password.setPromptText("Mot de passe");
        Button submit = new Button("Se connecter");
        submit.getStyleClass().add("primary");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(e -> {
            api.baseUrl(server.getText());
            submit.setDisable(true);
            String name = username.getText();
            String secret = password.getText();
            Ui.<Exception>async(() -> {
                try {
                    api.login(name, secret);
                    return null;
                } catch (RuntimeException failure) {
                    return failure;
                }
            }, failure -> {
                submit.setDisable(false);
                if (failure == null) {
                    getScene().setRoot(new MainView(api));
                } else {
                    Ui.error(failure);
                }
            });
        });
        VBox card = new VBox(12, Ui.label("Café Manager", "title"), username, password, submit,
                Ui.label("Adresse du serveur", "muted"), server);
        card.getStyleClass().add("card");
        card.setMaxSize(360, VBox.USE_PREF_SIZE);
        card.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(card);
    }
}
