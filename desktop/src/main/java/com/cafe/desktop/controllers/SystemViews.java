package com.cafe.desktop.controllers;

import com.cafe.desktop.components.CrudView;
import com.cafe.desktop.components.CrudView.Column;
import com.cafe.desktop.components.CrudView.Field;
import com.cafe.desktop.components.CrudView.Kind;
import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Écrans du super administrateur : maintenance, contrôle de l'application et corrections. */
public class SystemViews {
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Africa/Casablanca"));
    private static final Map<String, String> PERMISSIONS = Map.ofEntries(
            Map.entry("USER_MANAGE", "Gérer les employés"), Map.entry("PRODUCT_MANAGE", "Gérer le catalogue"),
            Map.entry("TABLE_MANAGE", "Configurer les tables"), Map.entry("ORDER_CREATE", "Prendre les commandes"),
            Map.entry("ORDER_PREPARE", "Préparer et servir"), Map.entry("ORDER_CANCEL", "Annuler une commande"),
            Map.entry("ORDER_DISCOUNT", "Accorder une remise"), Map.entry("PAYMENT_PROCESS", "Encaisser"),
            Map.entry("CASH_MANAGE", "Ouvrir et fermer la caisse"), Map.entry("STOCK_MANAGE", "Gérer le stock"),
            Map.entry("SUPPLIER_MANAGE", "Fournisseurs et achats"), Map.entry("EXPENSE_MANAGE", "Saisir les dépenses"),
            Map.entry("REPORT_VIEW", "Voir les rapports"));

    private final ApiClient api;

    public SystemViews(ApiClient api) {
        this.api = api;
    }

    public Node audit() {
        DatePicker from = new DatePicker(LocalDate.now().minusDays(7));
        DatePicker to = new DatePicker(LocalDate.now());
        CrudView view = new CrudView("Journal d'audit", List.of(
                new Column("Date", n -> time(n.path("createdAt"))), Column.of("Utilisateur", "username"),
                Column.of("Action", "action"), Column.of("Détail", "details")),
                () -> api.get("/api/system/audit?from=" + day(from) + "&to=" + day(to)));
        from.setOnAction(e -> view.load());
        to.setOnAction(e -> view.load());
        view.getChildren().add(1, Ui.row(new Label("Du"), from, new Label("au"), to,
                Ui.label("500 lignes maximum ; la recherche filtre par utilisateur ou action.", "muted")));
        return view;
    }

    public Node status() {
        Label state = new Label("Chargement…");
        state.setWrapText(true);
        VBox card = new VBox(8, Ui.label("État du système", "section-title"), state);
        card.getStyleClass().add("card");
        Runnable refresh = () -> Ui.async(() -> api.get("/api/system/status"), s -> state.setText(
                "Serveur : version " + s.path("version").asText() + " · Java " + s.path("java").asText()
                        + " · démarré le " + time(s.path("startedAt"))
                        + "\nBase : " + s.path("database").asText() + " · " + s.path("databaseSize").asText()
                        + " · schéma V" + s.path("schema").asText()
                        + "\nDisque : " + gigabytes(s.path("diskFree")) + " libres sur " + gigabytes(s.path("diskTotal"))
                        + "\nDernière sauvegarde : " + (s.path("lastBackup").isNull() ? "aucune"
                        : time(s.path("lastBackup")))));

        CrudView view = new CrudView("Système et sauvegardes", List.of(
                Column.of("Sauvegarde", "name"),
                new Column("Date", n -> time(n.path("createdAt"))),
                new Column("Taille", n -> Math.max(1, n.path("size").asLong() / 1024) + " Ko")),
                () -> api.get("/api/system/backups"));
        view.action("Sauvegarder maintenant", () -> Ui.async(() -> api.post("/api/system/backups", null), done -> {
            view.load();
            refresh.run();
        }));
        view.onSelected("Télécharger", row -> {
            String name = row.path("name").asText();
            download(view, "/api/system/backups/" + name, name);
        });
        view.onSelected("Restaurer…", row -> {
            String name = row.path("name").asText();
            if (typed("RESTAURER", "Restaurer " + name, "Tout ce qui a été saisi depuis cette sauvegarde sera perdu. "
                    + "La base actuelle est sauvegardée avant.")) {
                Ui.async(() -> api.post("/api/system/backups/" + name + "/restore", Map.of("confirm", "RESTAURER")),
                        done -> {
                            view.load();
                            refresh.run();
                            Ui.info("Base restaurée. Reconnectez-vous.");
                        });
            }
        });
        view.getChildren().add(1, card);
        refresh.run();
        return view;
    }

    public Node accounts() {
        CrudView view = new CrudView("Comptes et sécurité", List.of(
                Column.of("Nom", "fullName"), Column.of("Identifiant", "username"),
                new Column("État", n -> n.path("locked").asBoolean() ? "Verrouillé"
                        : n.path("active").asBoolean() ? "Actif" : "Désactivé"),
                new Column("Échecs", n -> n.path("failedLogins").asText()),
                new Column("Appareils connectés", SystemViews::devices)),
                () -> api.get("/api/system/accounts"));
        view.onSelected("Débloquer", row -> view.call(() -> api.post(account(row) + "/unlock", null)));
        view.onSelected("Déconnecter", row -> {
            if (Ui.confirm("Déconnecter " + row.path("fullName").asText() + " de tous ses appareils ?")) {
                view.call(() -> api.post(account(row) + "/disconnect", null));
            }
        });
        view.onSelected("Nouveau mot de passe", row -> view.form("Mot de passe de " + row.path("fullName").asText(),
                List.of(Field.of("newPassword", "Nouveau (8 caractères minimum)", Kind.PASSWORD)), null,
                values -> view.call(() -> api.post(account(row) + "/password", values))));
        return view;
    }

    public Node deletedUsers() {
        CrudView view = new CrudView("Employés supprimés", List.of(
                Column.of("Nom", "fullName"), Column.of("Ancien identifiant", "username")),
                () -> api.get("/api/system/deleted-users"));
        view.onSelected("Restaurer", row -> view.form("Restaurer " + row.path("fullName").asText(),
                List.of(Field.of("username", "Identifiant", Kind.TEXT),
                        Field.of("password", "Nouveau mot de passe", Kind.PASSWORD)), row,
                values -> view.call(() -> api.post("/api/system/deleted-users/" + row.path("id").asText()
                        + "/restore", values))));
        return view;
    }

    public Node roles() {
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(10);
        VBox card = new VBox(12, grid);
        card.getStyleClass().add("card");
        ScrollPane page = page("Rôles et permissions", "Appliqués immédiatement à tous les appareils.", card);
        Ui.async(() -> api.get("/api/system/roles"), rights -> {
            Map<String, Map<String, CheckBox>> boxes = new LinkedHashMap<>();
            int column = 1;
            for (JsonNode role : rights.path("roles")) {
                grid.add(Ui.label(role.path("description").asText(), "section-title"), column, 0);
                Set<String> granted = new HashSet<>();
                role.path("permissions").forEach(p -> granted.add(p.asText()));
                Map<String, CheckBox> column2 = new LinkedHashMap<>();
                int line = 1;
                for (JsonNode permission : rights.path("permissions")) {
                    CheckBox box = new CheckBox();
                    box.setSelected(granted.contains(permission.asText()));
                    column2.put(permission.asText(), box);
                    grid.add(box, column, line++);
                }
                boxes.put(role.path("name").asText(), column2);
                column++;
            }
            int line = 1;
            for (JsonNode permission : rights.path("permissions")) {
                grid.add(new Label(PERMISSIONS.getOrDefault(permission.asText(), permission.asText())), 0, line++);
            }
            card.getChildren().add(Ui.primary("Enregistrer", () -> {
                Map<String, List<String>> chosen = new LinkedHashMap<>();
                boxes.forEach((role, list) -> chosen.put(role, list.entrySet().stream()
                        .filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).collect(Collectors.toList())));
                Ui.async(() -> {
                    chosen.forEach((role, list) -> api.put("/api/system/roles/" + role, Map.of("permissions", list)));
                    return true;
                }, done -> Ui.info("Droits enregistrés"));
            }));
        });
        return page;
    }

    public Node cafe() {
        TextField name = new TextField();
        TextField address = new TextField();
        TextField phone = new TextField();
        TextField footer = new TextField();
        CheckBox stock = new CheckBox("Stock");
        CheckBox suppliers = new CheckBox("Fournisseurs et achats");
        CheckBox expenses = new CheckBox("Dépenses");
        CheckBox maintenance = new CheckBox("Bloquer tous les autres comptes (mode maintenance)");
        ImageView logo = new ImageView();
        logo.setFitHeight(64);
        logo.setPreserveRatio(true);

        Runnable load = () -> Ui.async(() -> api.get("/api/settings"), s -> {
            name.setText(s.path("name").asText());
            address.setText(s.path("address").asText());
            phone.setText(s.path("phone").asText());
            footer.setText(s.path("footer").asText());
            stock.setSelected(s.path("modules").path("stock").asBoolean());
            suppliers.setSelected(s.path("modules").path("suppliers").asBoolean());
            expenses.setSelected(s.path("modules").path("expenses").asBoolean());
            maintenance.setSelected(s.path("maintenance").asBoolean());
            logo.setImage(image(s.path("logo")));
        });

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        String[] labels = {"Nom du café", "Adresse", "Téléphone", "Bas du ticket"};
        TextField[] fields = {name, address, phone, footer};
        for (int i = 0; i < fields.length; i++) {
            fields[i].setPrefColumnCount(34);
            form.addRow(i, new Label(labels[i]), fields[i]);
        }

        Button choose = Ui.button("Choisir un logo…", () -> {
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            File file = chooser.showOpenDialog(logo.getScene().getWindow());
            if (file != null) {
                Ui.async(() -> api.put("/api/system/logo", read(file)), done -> load.run());
            }
        });
        Button remove = Ui.button("Retirer le logo",
                () -> Ui.async(() -> api.delete("/api/system/logo"), done -> load.run()));

        Button save = Ui.primary("Enregistrer", () -> {
            Map<String, Object> body = Map.of("name", name.getText(), "address", address.getText(),
                    "phone", phone.getText(), "footer", footer.getText(),
                    "modules", Map.of("stock", stock.isSelected(), "suppliers", suppliers.isSelected(),
                            "expenses", expenses.isSelected()),
                    "maintenance", maintenance.isSelected());
            Ui.async(() -> api.put("/api/system/settings", body), done -> Ui.info("Paramètres enregistrés"));
        });

        VBox card = new VBox(12, form, Ui.row(logo, choose, remove),
                Ui.label("Modules affichés aux autres comptes", "section-title"), Ui.row(stock, suppliers, expenses),
                Ui.label("Maintenance", "section-title"), maintenance, save);
        card.getStyleClass().add("card");
        load.run();
        return page("Paramètres du café", "Ticket, logo, modules et maintenance.", card);
    }

    public Node payments() {
        DatePicker date = new DatePicker(LocalDate.now());
        CrudView view = new CrudView("Corriger un paiement", List.of(
                new Column("Heure", n -> time(n.path("paidAt"))),
                new Column("Commande", n -> "#" + n.path("orderNumber").asText()),
                Column.money("Montant", "amount"), Column.of("Mode", "method"),
                new Column("État", n -> n.path("status").asText().equals("CANCELLED") ? "Annulé" : "Validé"),
                Column.of("Motif", "reason")),
                () -> api.get("/api/system/payments?date=" + day(date)));
        date.setOnAction(e -> view.load());
        view.getChildren().add(1, Ui.row(new Label("Journée"), date));
        view.onSelected("Annuler le paiement", row -> !row.path("status").asText().equals("CANCELLED"),
                row -> view.form("Annuler " + Ui.money(row.path("amount")),
                        List.of(Field.of("reason", "Motif", Kind.TEXT)), null,
                        values -> view.call(() -> api.post("/api/system/payments/" + row.path("id").asText()
                                + "/cancel", values))));
        return view;
    }

    public Node cashSessions() {
        CrudView view = new CrudView("Rouvrir une caisse", List.of(
                new Column("Ouverture", n -> time(n.path("openedAt"))),
                new Column("Clôture", n -> n.path("closedAt").isNull() ? "Ouverte" : time(n.path("closedAt"))),
                Column.money("Fond", "openingAmount"), Column.money("Compté", "countedAmount"),
                Column.money("Écart", "difference")),
                () -> api.get("/api/cash/sessions"));
        view.onSelected("Rouvrir", row -> !row.path("closedAt").isNull(),
                row -> view.form("Rouvrir la caisse", List.of(Field.of("reason", "Motif", Kind.TEXT)), null,
                        values -> view.call(() -> api.post("/api/system/cash-sessions/" + row.path("id").asText()
                                + "/reopen", values))));
        return view;
    }

    public Node data() {
        Button export = Ui.button("Exporter toutes les données…", () -> {
        });
        export.setOnAction(e -> download(export, "/api/system/export.zip", "export-" + LocalDate.now() + ".zip"));
        VBox exported = new VBox(8, Ui.label("Export complet", "section-title"),
                Ui.label("Un fichier CSV par table, sans les mots de passe.", "muted"), export);
        exported.getStyleClass().add("card");

        Button reset = Ui.button("Effacer les ventes…", () -> {
            if (typed("EFFACER", "Remise à zéro", "Ventes, paiements, caisses, dépenses, achats et mouvements de "
                    + "stock seront effacés. Le catalogue, les tables, les quantités en stock et les comptes restent. "
                    + "Une sauvegarde est faite avant.")) {
                Ui.async(() -> api.post("/api/system/reset", Map.of("confirm", "EFFACER")),
                        done -> Ui.info("Données de vente effacées"));
            }
        });
        reset.getStyleClass().add("danger");
        VBox erased = new VBox(8, Ui.label("Remise à zéro avant la mise en service", "section-title"),
                Ui.label("Pour repartir de zéro après les essais.", "muted"), reset);
        erased.getStyleClass().add("card");
        return page("Données", "Export et remise à zéro.", exported, erased);
    }

    private static ScrollPane page(String title, String subtitle, Node... content) {
        VBox page = new VBox(Ui.header(title, Ui.label(subtitle, "muted")));
        page.getChildren().addAll(content);
        page.getStyleClass().add("page");
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        return scroll;
    }

    /** Une action irréversible demande de recopier un mot. */
    private static boolean typed(String word, String title, String warning) {
        TextInputDialog dialog = new TextInputDialog();
        Ui.style(dialog, title, warning + " Tapez " + word + " pour confirmer.");
        return dialog.showAndWait().map(String::trim).filter(word::equals).isPresent();
    }

    private void download(Node owner, String path, String name) {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName(name);
        File target = chooser.showSaveDialog(owner.getScene().getWindow());
        if (target == null) {
            return;
        }
        Ui.async(() -> {
            try {
                api.download(path, target.toPath());
                return target;
            } catch (IOException e) {
                throw new UncheckedIOException("Impossible d'écrire " + target.getName(), e);
            }
        }, Ui::saved);
    }

    public static Image image(JsonNode base64) {
        return base64.isTextual()
                ? new Image(new ByteArrayInputStream(Base64.getDecoder().decode(base64.asText()))) : null;
    }

    private static byte[] read(File file) {
        try {
            return Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire " + file.getName(), e);
        }
    }

    private static String account(JsonNode row) {
        return "/api/system/accounts/" + row.path("id").asText();
    }

    private static String devices(JsonNode account) {
        List<String> devices = new ArrayList<>();
        account.path("sessions").forEach(s -> devices.add(s.path("device").asText() + " (" + time(s.path("since")) + ")"));
        return devices.isEmpty() ? "Aucun" : String.join(", ", devices);
    }

    private static String day(DatePicker picker) {
        return (picker.getValue() == null ? LocalDate.now() : picker.getValue()).toString();
    }

    private static String time(JsonNode instant) {
        return instant.isTextual() ? DATE_TIME.format(Instant.parse(instant.asText())) : "";
    }

    private static String gigabytes(JsonNode bytes) {
        return String.format(Locale.FRANCE, "%.1f Go", bytes.asLong() / 1e9);
    }
}
