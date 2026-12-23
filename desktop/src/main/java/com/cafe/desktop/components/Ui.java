package com.cafe.desktop.components;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Ui {
    private Ui() {
    }

    /** Exécute l'appel réseau hors du fil graphique puis revient dessus. */
    public static <T> void async(Supplier<T> work, Consumer<T> done) {
        CompletableFuture.supplyAsync(work).whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null) {
                error(error.getCause() != null ? error.getCause() : error);
            } else {
                done.accept(result);
            }
        }));
    }

    public static void error(Throwable error) {
        dialog(Alert.AlertType.ERROR, "Une erreur est survenue", new Label(error.getMessage()), ButtonType.OK).show();
    }

    public static void info(String message) {
        dialog(Alert.AlertType.INFORMATION, "Information", new Label(message), ButtonType.OK).show();
    }

    public static boolean confirm(String question) {
        return dialog(Alert.AlertType.CONFIRMATION, "Confirmation", new Label(question), ButtonType.OK, ButtonType.CANCEL)
                .showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    /** Annonce un fichier enregistré et propose de l'ouvrir. */
    public static void saved(File file) {
        ButtonType open = new ButtonType("Ouvrir", ButtonBar.ButtonData.OK_DONE);
        ButtonType close = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
        VBox details = new VBox(4, new Label(file.getName()), label(file.getAbsoluteFile().getParent(), "muted"));
        dialog(Alert.AlertType.INFORMATION, "Rapport enregistré", details, open, close)
                .showAndWait().filter(open::equals).ifPresent(chosen -> openFile(file));
    }

    private static void openFile(File file) {
        CompletableFuture.runAsync(() -> {
            try {
                Desktop.getDesktop().open(file);
            } catch (IOException e) {
                throw new UncheckedIOException("Impossible d'ouvrir " + file.getName(), e);
            }
        }).whenComplete((done, failure) -> {
            if (failure != null) {
                Platform.runLater(() -> error(failure.getCause()));
            }
        });
    }

    private static Alert dialog(Alert.AlertType type, String title, Node content, ButtonType... buttons) {
        Alert alert = new Alert(type, "", buttons);
        if (content instanceof Label message) {
            message.setWrapText(true);
        }
        alert.getDialogPane().setContent(content);
        boolean failed = type == Alert.AlertType.ERROR;
        Label mark = label(failed ? "!" : type == Alert.AlertType.CONFIRMATION ? "?" : "✓", "dialog-mark");
        if (failed) {
            mark.getStyleClass().add("error");
        }
        return style(alert, title, null, mark);
    }

    /**
     * Habille une boîte de dialogue : logo, titre, couleurs de l'application, centrée sur la fenêtre active.
     * À appeler une fois les boutons ajoutés.
     */
    public static <D extends Dialog<?>> D style(D dialog, String title, String hint) {
        return style(dialog, title, hint, null);
    }

    private static <D extends Dialog<?>> D style(D dialog, String title, String hint, Node mark) {
        Window.getWindows().stream().filter(Window::isFocused).findFirst().ifPresent(dialog::initOwner);
        dialog.setTitle("Café Manager");

        ImageView logo = new ImageView(logo(128));
        logo.setFitWidth(52);
        logo.setFitHeight(52);
        StackPane picture = new StackPane(logo);
        picture.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        if (mark != null) {
            StackPane.setAlignment(mark, Pos.BOTTOM_RIGHT);
            mark.setTranslateX(6);
            mark.setTranslateY(6);
            picture.getChildren().add(mark);
        }

        Label heading = label(title, "dialog-title");
        heading.setWrapText(true);
        VBox text = new VBox(4, heading);
        text.setAlignment(Pos.CENTER_LEFT);
        if (hint != null) {
            Label detail = label(hint, "muted");
            detail.setWrapText(true);
            text.getChildren().add(detail);
        }
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox header = new HBox(18, picture, text);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dialog-header");

        DialogPane pane = dialog.getDialogPane();
        dialog.setGraphic(null);
        pane.setHeader(header);
        pane.setMinWidth(440);
        pane.getStylesheets().add(Ui.class.getResource("/theme.css").toExternalForm());
        if (pane.getScene().getWindow() instanceof Stage window) {
            window.getIcons().setAll(logo(16), logo(32), logo(64));
        }
        for (ButtonType button : pane.getButtonTypes()) {
            if (!button.getButtonData().isCancelButton()) {
                pane.lookupButton(button).getStyleClass().add("primary");
            }
        }
        return dialog;
    }

    public static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(e -> action.run());
        return button;
    }

    public static Button primary(String text, Runnable action) {
        Button button = button(text, action);
        button.getStyleClass().add("primary");
        return button;
    }

    public static Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    /** Logo de l'application, dans l'une des tailles de {@code /icons}. */
    public static Image logo(int size) {
        return new Image(Ui.class.getResource("/icons/logo-" + size + ".png").toExternalForm());
    }

    public static Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    public static HBox row(Node... nodes) {
        HBox box = new HBox(10, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Titre de page avec une ligne d'explication, suivi des actions à droite. */
    public static HBox header(String title, Label subtitle, Node... actions) {
        HBox header = row(new VBox(2, label(title, "title"), subtitle), spacer());
        header.getChildren().addAll(actions);
        return header;
    }

    /** Message affiché à la place d'une liste vide. */
    public static VBox empty(String title, String hint) {
        Label detail = label(hint, "muted");
        detail.setWrapText(true);
        detail.setTextAlignment(TextAlignment.CENTER);
        VBox box = new VBox(6, label(title, "section-title"), detail);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty");
        return box;
    }

    public static String money(JsonNode value) {
        return money(value.isNumber() ? value.decimalValue() : BigDecimal.ZERO);
    }

    public static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " MAD";
    }
}
