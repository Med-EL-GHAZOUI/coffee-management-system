package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.offline.LocalStore;
import com.cafe.desktop.services.ApiClient;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.Map;

public class SettingsView extends ScrollPane {
    private final ApiClient api;
    private final LocalStore store;
    private final VBox cash = card("Caisse");
    private final VBox offline = card("Opérations hors ligne en attente");

    public SettingsView(ApiClient api, LocalStore store) {
        this.api = api;
        this.store = store;
        VBox page = new VBox(new VBox(2, Ui.label("Paramètres", "title"),
                Ui.label("Caisse, sécurité du compte et synchronisation", "muted")));
        page.getStyleClass().add("page");
        if (api.can("CASH_MANAGE")) {
            page.getChildren().add(cash);
            loadCash();
        }
        page.getChildren().addAll(password(), offline);
        setContent(page);
        setFitToWidth(true);
        drawOffline();
    }

    private static VBox card(String title) {
        VBox box = new VBox(8, Ui.label(title, "section-title"));
        box.getStyleClass().add("card");
        box.setMaxWidth(640);
        return box;
    }

    private void loadCash() {
        Ui.async(() -> api.get("/api/cash/current"), current -> {
            boolean open = !current.get("session").isNull();
            cash.getChildren().remove(1, cash.getChildren().size());
            cash.getChildren().addAll(new Label(open
                            ? "Caisse ouverte · montant attendu : " + Ui.money(current.get("expectedAmount"))
                            : "Caisse fermée"),
                    Ui.primary(open ? "Fermer la caisse" : "Ouvrir la caisse", () -> {
                        TextInputDialog dialog = new TextInputDialog();
                        Ui.style(dialog, open ? "Fermer la caisse" : "Ouvrir la caisse",
                                open ? "Espèces comptées dans la caisse (MAD)" : "Fond de caisse au départ (MAD)");
                        dialog.getEditor().setPromptText("0.00");
                        dialog.showAndWait().ifPresent(value -> Ui.async(() -> api.post(
                                open ? "/api/cash/close" : "/api/cash/open",
                                Map.of("amount", value.replace(',', '.').trim())), session -> {
                            if (open) {
                                Ui.info("Caisse fermée · écart : " + Ui.money(session.get("difference")));
                            }
                            loadCash();
                        }));
                    }));
        });
    }

    private VBox password() {
        PasswordField current = new PasswordField();
        current.setPromptText("Mot de passe actuel");
        PasswordField next = new PasswordField();
        next.setPromptText("Nouveau mot de passe (8 caractères minimum)");
        VBox box = card("Mot de passe");
        box.getChildren().addAll(current, next, Ui.button("Modifier", () -> {
            String before = current.getText();
            String after = next.getText();
            Ui.async(() -> api.post("/api/auth/password",
                    Map.of("currentPassword", before, "newPassword", after)), done -> {
                current.clear();
                next.clear();
                Ui.info("Mot de passe modifié");
            });
        }));
        return box;
    }

    private void drawOffline() {
        offline.getChildren().remove(1, offline.getChildren().size());
        for (LocalStore.Pending p : store.pending()) {
            offline.getChildren().add(Ui.row(
                    new Label(p.type() + (p.error() == null ? "" : " — refusée : " + p.error())), Ui.spacer(),
                    Ui.button("Abandonner", () -> {
                        if (Ui.confirm("Abandonner définitivement cette opération ?")) {
                            store.remove(p.operationId());
                            drawOffline();
                        }
                    })));
        }
        if (store.pending().isEmpty()) {
            offline.getChildren().add(Ui.label("Rien en attente", "muted"));
        }
    }
}
