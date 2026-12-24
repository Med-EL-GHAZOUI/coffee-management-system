package com.cafe.desktop.navigation;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

/** Écran de connexion : formulaire à gauche, présentation de l'application à droite. */
public class LoginView extends HBox {
    private static final double FORM_WIDTH = 408;

    public LoginView(ApiClient api) {
        Region form = form(api);
        Region presentation = presentation();
        // Les deux panneaux se partagent la largeur à parts égales.
        for (Region side : new Region[]{form, presentation}) {
            side.setMinWidth(0);
            side.setPrefWidth(0);
            HBox.setHgrow(side, Priority.ALWAYS);
        }
        getChildren().addAll(form, presentation);
    }

    private Region form(ApiClient api) {
        TextField username = new TextField();
        username.setPromptText("Nom d'utilisateur");
        PasswordField password = new PasswordField();
        password.setPromptText("Mot de passe");
        TextField visiblePassword = new TextField();
        visiblePassword.setPromptText("Mot de passe");
        visiblePassword.textProperty().bindBidirectional(password.textProperty());
        visiblePassword.setVisible(false);
        TextField server = new TextField(api.baseUrl());

        Button reveal = new Button("Afficher");
        reveal.getStyleClass().add("login-link");
        reveal.setOnAction(e -> {
            boolean show = !visiblePassword.isVisible();
            visiblePassword.setVisible(show);
            password.setVisible(!show);
            reveal.setText(show ? "Masquer" : "Afficher");
        });

        BooleanProperty loading = new SimpleBooleanProperty();
        Button submit = new Button("Se connecter");
        submit.getStyleClass().addAll("primary", "login-submit");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.disableProperty().bind(loading
                .or(username.textProperty().isEmpty())
                .or(password.textProperty().isEmpty()));
        submit.setOnAction(e -> {
            api.baseUrl(server.getText());
            loading.set(true);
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
                loading.set(false);
                if (failure == null) {
                    getScene().setRoot(new MainView(api));
                } else {
                    // Une adresse erronée est la cause la plus courante : on la rend visible.
                    show(server.getParent(), true);
                    Ui.error(failure);
                }
            });
        });

        Button quit = new Button("Quitter");
        quit.getStyleClass().add("login-link");
        quit.setOnAction(e -> Platform.exit());

        HBox passwordHeader = Ui.row(fieldName("Mot de passe"), Ui.spacer(), reveal);
        VBox serverBox = new VBox(8, fieldName("Adresse du serveur"), server);
        show(serverBox, false);
        Button settings = new Button("Serveur");
        settings.getStyleClass().add("login-link");
        settings.setOnAction(e -> show(serverBox, !serverBox.isVisible()));

        VBox content = new VBox(8,
                Ui.label("Connexion", "login-title"),
                Ui.label("Entrez vos identifiants pour ouvrir la caisse", "login-subtitle"),
                gap(20),
                fieldName("Utilisateur"), username,
                gap(8),
                passwordHeader, new StackPane(password, visiblePassword),
                gap(20),
                submit,
                serverBox,
                gap(8),
                Ui.row(settings, Ui.spacer(), quit));
        content.getStyleClass().add("login-card");
        content.setMaxSize(FORM_WIDTH, VBox.USE_PREF_SIZE);

        StackPane panel = new StackPane(content);
        panel.getStyleClass().add("login-form");
        Platform.runLater(username::requestFocus);
        return panel;
    }

    private Region presentation() {
        VBox features = new VBox(10,
                feature("Encaissement rapide, même hors ligne"),
                feature("Suivi des tables et des commandes"),
                feature("Stock et rapports de ventes"));
        features.setAlignment(Pos.CENTER);
        VBox content = new VBox(16,
                logo(),
                gap(8),
                Ui.label("Votre caisse, simple et fiable.", "login-slogan"),
                gap(8),
                features);
        content.setAlignment(Pos.CENTER);
        content.setMaxSize(FORM_WIDTH, VBox.USE_PREF_SIZE);

        Circle top = new Circle(190);
        top.getStyleClass().add("login-bubble");
        Circle bottom = new Circle(170);
        bottom.getStyleClass().add("login-bubble");
        Pane decoration = new Pane(top, bottom);
        top.centerXProperty().bind(decoration.widthProperty().multiply(0.8));
        top.setCenterY(60);
        bottom.setCenterX(40);
        bottom.centerYProperty().bind(decoration.heightProperty().subtract(30));

        StackPane panel = new StackPane(decoration, content);
        panel.getStyleClass().add("login-presentation");
        // Empêche les cercles de déborder sur le formulaire.
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(panel.widthProperty());
        clip.heightProperty().bind(panel.heightProperty());
        panel.setClip(clip);
        return panel;
    }

    private static Node logo() {
        ImageView image = new ImageView(Ui.logo(512));
        image.setFitWidth(300);
        image.setFitHeight(300);
        image.setSmooth(true);
        StackPane badge = new StackPane(image);
        badge.getStyleClass().add("login-logo");
        badge.setMaxSize(StackPane.USE_PREF_SIZE, StackPane.USE_PREF_SIZE);
        return badge;
    }

    private static Label fieldName(String text) {
        return Ui.label(text, "login-field-name");
    }

    private static Node feature(String text) {
        return Ui.label(text, "login-feature");
    }

    /** Masque un bloc sans lui réserver de place. */
    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private static Region gap(double height) {
        Region region = new Region();
        region.setMinHeight(height);
        return region;
    }
}
