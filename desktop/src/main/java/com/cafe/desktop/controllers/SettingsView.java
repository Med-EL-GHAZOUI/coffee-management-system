package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.offline.LocalStore;
import com.cafe.desktop.offline.SyncEngine;
import com.cafe.desktop.services.ApiClient;
import com.cafe.desktop.services.RemoteAccess;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SettingsView extends ScrollPane {
    private static final Map<String, String> ROLES = Map.of("ADMIN", "Administrateur", "MANAGER", "Gérant",
            "CASHIER", "Caissier", "WAITER", "Serveur", "STOCK_KEEPER", "Responsable stock",
            "SUPER_ADMIN", "Super administrateur");

    private final ApiClient api;
    private final LocalStore store;
    private final VBox cash = card("Caisse");
    private final VBox offline = card("Synchronisation");

    public SettingsView(ApiClient api, LocalStore store) {
        this.api = api;
        this.store = store;

        // Les autres comptes ne voient que leur compte, leur mot de passe et, s'ils la gèrent, la caisse.
        boolean admin = isAdmin();
        VBox left = new VBox(14, account());
        if (api.can("CASH_MANAGE")) {
            left.getChildren().add(cash);
            loadCash();
        }
        left.getChildren().add(password());
        VBox right = new VBox(14);
        if (admin) {
            right.getChildren().addAll(server(), remoteAccess(), offline, about());
        }

        GridPane columns = new GridPane();
        columns.setHgap(14);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            columns.getColumnConstraints().add(column);
        }
        columns.addRow(0, left, right);

        VBox page = new VBox(new VBox(2, Ui.label("Paramètres", "title"),
                Ui.label(admin ? "Compte, caisse, serveur et synchronisation"
                : api.can("CASH_MANAGE") ? "Compte, caisse et mot de passe" : "Compte et mot de passe", "muted")),
                columns);
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        if (admin) {
            drawOffline();
        }
    }

    private boolean isAdmin() {
        for (JsonNode role : api.user().path("roles")) {
            if (role.asText().equals("ADMIN") || role.asText().equals("SUPER_ADMIN")) {
                return true;
            }
        }
        return false;
    }

    private static VBox card(String title) {
        VBox box = new VBox(8, Ui.label(title, "section-title"));
        box.getStyleClass().add("card");
        return box;
    }

    private VBox account() {
        JsonNode user = api.user();
        String name = user.path("fullName").asText("");
        List<String> roles = new ArrayList<>();
        user.path("roles").forEach(role -> roles.add(ROLES.getOrDefault(role.asText(), role.asText())));

        Label initial = Ui.label(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), "rank");
        VBox identity = new VBox(2, new Label(name),
                Ui.label("Identifiant : " + user.path("username").asText(""), "muted"));
        HBox line = Ui.row(initial, identity, Ui.spacer(), Ui.label(String.join(", ", roles), "pill"));

        VBox box = card("Mon compte");
        box.getChildren().add(line);
        return box;
    }

    private VBox server() {
        Label state = Ui.label("Non testée", "pill");
        Button test = Ui.button("Tester la connexion", () -> testConnection(state));
        VBox box = card("Serveur");
        box.getChildren().addAll(new Label(api.baseUrl()),
                Ui.row(test, Ui.spacer(), state));
        return box;
    }

    private void testConnection(Label state) {
        state.setText("Test en cours…");
        state.getStyleClass().remove("occupied");
        Ui.async(() -> {
            try {
                api.get("/api/health");
                return true;
            } catch (RuntimeException e) {
                return false;
            }
        }, reachable -> {
            state.setText(reachable ? "Connecté" : "Injoignable");
            if (!reachable) {
                state.getStyleClass().add("occupied");
            }
        });
    }

    private VBox remoteAccess() {
        Label address = new Label("—");
        address.setWrapText(true);
        Label hint = Ui.label("", "muted");
        hint.setWrapText(true);
        Label state = Ui.label("Non vérifié", "pill");
        Button copy = Ui.button("Copier l'adresse", () -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(address.getText());
            Clipboard.getSystemClipboard().setContent(content);
        });
        copy.setDisable(true);
        Runnable check = () -> {
            state.setText("Vérification…");
            state.getStyleClass().remove("occupied");
            Ui.async(RemoteAccess::check, result -> {
                address.setText(result.url() == null ? "—" : result.url());
                copy.setDisable(result.url() == null);
                state.setText(result.reachable() ? "Actif" : result.url() == null ? "Non activé" : "Injoignable");
                if (!result.reachable()) {
                    state.getStyleClass().add("occupied");
                }
                hint.setText(result.reachable()
                        ? "Saisissez cette adresse sur l'écran de connexion du téléphone."
                        : result.url() == null
                        ? "À activer sur le PC serveur (voir « Accès à distance » dans le README)."
                        : "Vérifiez Internet et l'activation de Funnel. La première mise en ligne peut prendre 10 minutes.");
            });
        };
        VBox box = card("Accès à distance");
        box.getChildren().addAll(address, hint, Ui.row(Ui.button("Vérifier", check), copy, Ui.spacer(), state));
        check.run();
        return box;
    }

    private VBox about() {
        VBox box = card("À propos");
        box.getChildren().addAll(new Label("Dos Olivos 0.1.0"),
                Ui.label("Identifiant de ce poste : " + store.deviceId(), "muted"),
                Ui.label("Java " + System.getProperty("java.version"), "muted"));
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
        List<LocalStore.Pending> pending = store.pending();
        for (LocalStore.Pending p : pending) {
            offline.getChildren().add(Ui.row(
                    new Label(p.type() + (p.error() == null ? "" : " — refusée : " + p.error())), Ui.spacer(),
                    Ui.button("Abandonner", () -> {
                        if (Ui.confirm("Abandonner définitivement cette opération ?")) {
                            store.remove(p.operationId());
                            drawOffline();
                        }
                    })));
        }
        if (pending.isEmpty()) {
            offline.getChildren().add(Ui.label("Aucune opération hors ligne en attente", "muted"));
        }
        Button synchronize = Ui.button("Synchroniser maintenant",
                () -> Ui.async(() -> new SyncEngine(store, api).flush(), remaining -> {
                    drawOffline();
                    Ui.info(remaining == 0 ? "Tout est synchronisé" : remaining + " opération(s) en attente");
                }));
        synchronize.setDisable(pending.isEmpty());
        offline.getChildren().add(synchronize);
    }
}
