package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Labels;
import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

import java.util.*;

public class OrdersView extends ScrollPane {
    private static final List<String> FLOW = List.of("PENDING", "PREPARING", "READY", "SERVED", "COMPLETED");

    private final ApiClient api;
    private final FlowPane grid = new FlowPane(12, 12);

    public OrdersView(ApiClient api) {
        this.api = api;
        VBox page = new VBox(Ui.row(Ui.label("Commandes en cours", "title"), Ui.spacer(),
                Ui.button("Actualiser", this::load)), grid);
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        load();
    }

    private void load() {
        Ui.async(() -> api.get("/api/orders/open"), this::draw);
    }

    private void draw(JsonNode orders) {
        grid.getChildren().clear();
        for (JsonNode o : orders) {
            VBox card = new VBox(8, Ui.row(Ui.label("#" + o.get("orderNumber").asText(), "title"), Ui.spacer(),
                    new Label(Labels.of(o.get("status").asText()))));
            card.getStyleClass().add("card");
            card.setPrefWidth(300);
            for (JsonNode item : o.get("items")) {
                Label line = new Label(item.get("quantity").asInt() + " × " + item.get("productName").asText());
                line.setWrapText(true);
                card.getChildren().add(line);
                String note = item.path("note").asText("");
                if (!note.isBlank() && !note.equals("null")) {
                    card.getChildren().add(Ui.label(note, "muted"));
                }
            }
            card.getChildren().add(new Label("Reste : " + Ui.money(o.get("remaining"))));
            card.getChildren().add(actions(o, orders));
            grid.getChildren().add(card);
        }
        if (orders.isEmpty()) {
            grid.getChildren().add(Ui.label("Aucune commande en cours", "muted"));
        }
    }

    private FlowPane actions(JsonNode o, JsonNode all) {
        String id = o.get("id").asText();
        String path = "/api/orders/" + id;
        FlowPane actions = new FlowPane(6, 6);
        int step = FLOW.indexOf(o.get("status").asText());
        if (step >= 0 && step < 3 && api.can("ORDER_PREPARE")) {
            String next = FLOW.get(step + 1);
            actions.getChildren().add(Ui.primary("→ " + Labels.of(next),
                    () -> run(() -> api.post(path + "/status", Map.of("status", next)))));
        }
        if (!o.get("paymentStatus").asText().equals("PAID") && api.can("PAYMENT_PROCESS")) {
            actions.getChildren().add(Ui.button("Encaisser", () -> pay(o)));
        }
        actions.getChildren().add(Ui.button("Ticket", () -> Ui.async(() -> api.text(path + "/receipt"), text -> {
            TextArea area = new TextArea(text);
            area.setFont(Font.font("Consolas", 13));
            area.setEditable(false);
            area.setPrefColumnCount(44);
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.getDialogPane().setContent(area);
            ButtonType print = new ButtonType("Imprimer", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(print, ButtonType.CLOSE);
            if (dialog.showAndWait().filter(print::equals).isPresent()) {
                print(text);
            }
        })));
        actions.getChildren().add(Ui.button("Changer de table", () -> Ui.async(() -> api.get("/api/tables"),
                tables -> choose("Table de destination", tables, t -> t.get("tableNumber").asText())
                        .ifPresent(t -> run(() -> api.post(path + "/transfer",
                                Map.of("tableId", t.get("id").asText())))))));
        actions.getChildren().add(Ui.button("Fusionner", () -> {
            List<JsonNode> others = new ArrayList<>();
            all.forEach(other -> {
                if (!other.get("id").asText().equals(id)) {
                    others.add(other);
                }
            });
            choose("Commande à absorber", others, n -> "#" + n.get("orderNumber").asText())
                    .ifPresent(n -> run(() -> api.post(path + "/merge",
                            Map.of("sourceOrderId", n.get("id").asText()))));
        }));
        if (api.can("ORDER_CANCEL")) {
            actions.getChildren().add(Ui.button("Annuler", () -> {
                TextInputDialog reason = new TextInputDialog();
                reason.setHeaderText("Motif d'annulation");
                reason.showAndWait().filter(r -> !r.isBlank())
                        .ifPresent(r -> run(() -> api.post(path + "/cancel", Map.of("reason", r))));
            }));
        }
        return actions;
    }

    private void pay(JsonNode order) {
        Map<String, String> methods = new LinkedHashMap<>();
        methods.put("Espèces", "CASH");
        methods.put("Carte", "CARD");
        methods.put("Mobile", "MOBILE");
        methods.put("Autre", "OTHER");
        ChoiceDialog<String> method = new ChoiceDialog<>("Espèces", methods.keySet());
        method.setHeaderText("Mode de paiement");
        method.showAndWait().ifPresent(choice -> {
            TextInputDialog amount = new TextInputDialog(order.get("remaining").asText());
            amount.setHeaderText("Montant (paiement partiel possible)");
            amount.showAndWait().ifPresent(value -> run(() -> api.post(
                    "/api/orders/" + order.get("id").asText() + "/payments",
                    Map.of("amount", value.replace(',', '.').trim(), "method", methods.get(choice),
                            "idempotencyKey", UUID.randomUUID().toString()))));
        });
    }

    private static void print(String text) {
        javafx.print.PrinterJob job = javafx.print.PrinterJob.createPrinterJob();
        if (job == null) {
            Ui.info("Aucune imprimante disponible");
            return;
        }
        javafx.scene.text.Text node = new javafx.scene.text.Text(text);
        node.setFont(Font.font("Consolas", 9));
        if (job.showPrintDialog(null) && job.printPage(node)) {
            job.endJob();
        }
    }

    private static Optional<JsonNode> choose(String title, Iterable<JsonNode> nodes,
                                             java.util.function.Function<JsonNode, String> label) {
        Map<String, JsonNode> choices = new LinkedHashMap<>();
        nodes.forEach(n -> choices.put(label.apply(n), n));
        if (choices.isEmpty()) {
            Ui.info("Aucun choix disponible");
            return Optional.empty();
        }
        ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.keySet().iterator().next(), choices.keySet());
        dialog.setHeaderText(title);
        return dialog.showAndWait().map(choices::get);
    }

    private void run(java.util.function.Supplier<JsonNode> call) {
        Ui.async(call, ignored -> load());
    }
}
