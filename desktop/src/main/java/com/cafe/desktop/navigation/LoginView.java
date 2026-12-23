package com.cafe.desktop.navigation;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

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
                    Ui.error(failure);
                }
            });
        });

        Button quit = new Button("Quitter");
        quit.getStyleClass().add("login-link");
        quit.setOnAction(e -> Platform.exit());

        HBox passwordHeader = Ui.row(fieldName("Mot de passe"), Ui.spacer(), reveal);
        VBox content = new VBox(8,
                Ui.label("Connexion", "login-title"),
                Ui.label("Entrez vos identifiants pour ouvrir la caisse", "login-subtitle"),
                gap(20),
                fieldName("Utilisateur"), username,
                gap(8),
                passwordHeader, new StackPane(password, visiblePassword),
                gap(20),
                submit,
                gap(8),
                fieldName("Adresse du serveur"), server,
                gap(8),
                quit);
        content.setMaxSize(FORM_WIDTH, VBox.USE_PREF_SIZE);

        StackPane panel = new StackPane(content);
        panel.getStyleClass().add("login-form");
        Platform.runLater(username::requestFocus);
        return panel;
    }

    private Region presentation() {
        VBox content = new VBox(16,
                logo(),
                Ui.label("Café Manager", "login-brand"),
                Ui.label("Votre caisse, simple et fiable.", "login-slogan"),
                gap(16),
                feature("Encaissement rapide, même hors ligne"),
                feature("Suivi des tables et des commandes"),
                feature("Stock et rapports de ventes"));
        content.setAlignment(Pos.CENTER_LEFT);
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
        SVGPath cup = new SVGPath();
        cup.setContent("M4 19h13v5a6 6 0 0 1-6 6h-1a6 6 0 0 1-6-6z "
                + "M17 20h2a4 4 0 0 1 0 8h-3v-2.500h3a1.5 1.500 0 0 0 0-3h-2z M3 32h16v2.500h-16z");
        cup.getStyleClass().add("login-cup");
        SVGPath steam = new SVGPath();
        steam.setContent("M7 5c-3 4 3 5 0 10 M11 5c-3 4 3 5 0 10 M15 5c-3 4 3 5 0 10");
        steam.getStyleClass().add("login-steam");
        Group art = new Group(cup, steam);
        art.setScaleX(1.4);
        art.setScaleY(1.4);
        // Le Group extérieur fait compter l'agrandissement dans la mise en page.
        StackPane badge = new StackPane(new Group(art));
        badge.getStyleClass().add("login-logo");
        badge.setMaxSize(StackPane.USE_PREF_SIZE, StackPane.USE_PREF_SIZE);
        return badge;
    }

    private static Label fieldName(String text) {
        return Ui.label(text, "login-field-name");
    }

    private static Node feature(String text) {
        Region marker = new Region();
        marker.getStyleClass().add("login-marker");
        marker.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        HBox line = Ui.row(marker, Ui.label(text, "login-feature"));
        line.setSpacing(14);
        return line;
    }

    private static Region gap(double height) {
        Region region = new Region();
        region.setMinHeight(height);
        return region;
    }
}
