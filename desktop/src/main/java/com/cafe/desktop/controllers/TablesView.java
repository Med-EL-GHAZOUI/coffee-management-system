package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class TablesView extends ScrollPane {
    private final ApiClient api;
    private final FlowPane grid = new FlowPane(12, 12);
    private final Label summary = Ui.label("Chargement…", "muted");
    private final VBox empty = Ui.empty("Aucune table",
            "Ajoutez vos tables dans Catalogue › Config. tables pour pouvoir prendre des commandes.");

    public TablesView(ApiClient api) {
        this.api = api;
        empty.getStyleClass().add("card");
        VBox.setVgrow(empty, Priority.ALWAYS);
        VBox page = new VBox(Ui.header("Plan des tables", summary, Ui.button("Actualiser", this::load)),
                grid, empty);
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        setFitToHeight(true);
        show(empty, false);
        load();
    }

    private void load() {
        Ui.async(() -> api.get("/api/tables"), this::draw);
    }

    private void draw(JsonNode tables) {
        grid.getChildren().clear();
        int occupied = 0;
        int reserved = 0;
        for (JsonNode t : tables) {
            String status = t.get("status").asText();
            boolean awaitingClear = t.path("awaitingClear").asBoolean();
            String text = switch (status) {
                case "OCCUPIED" -> awaitingClear ? "Payée · à libérer" : "Occupée";
                case "RESERVED" -> "Réservée";
                default -> "Disponible";
            };
            occupied += status.equals("OCCUPIED") ? 1 : 0;
            reserved += status.equals("RESERVED") ? 1 : 0;

            Label pill = Ui.label(text, "pill");
            pill.getStyleClass().add(status.toLowerCase(java.util.Locale.ROOT));
            VBox card = new VBox(8, Ui.label(t.get("tableNumber").asText(), "big"),
                    Ui.label(t.get("capacity").asInt() + " places", "muted"), pill);
            card.getStyleClass().add("card");
            card.setAlignment(Pos.TOP_CENTER);
            card.setPrefWidth(170);
            card.setPrefHeight(170);
            if (!status.equals("OCCUPIED")) {
                String action = status.equals("RESERVED") ? "release" : "reserve";
                Button button = Ui.button(status.equals("RESERVED") ? "Libérer" : "Réserver",
                        () -> Ui.async(() -> api.post("/api/tables/" + t.get("id").asText() + "/" + action, null),
                                x -> load()));
                card.getChildren().add(button);
            } else if (awaitingClear && api.can("ORDER_CREATE")) {
                card.getChildren().add(Ui.primary("Table vide",
                        () -> Ui.async(() -> api.post("/api/tables/" + t.get("id").asText() + "/clear", null),
                                x -> load())));
            }
            grid.getChildren().add(card);
        }
        int available = tables.size() - occupied - reserved;
        summary.setText(available + " disponible(s) · " + occupied + " occupée(s) · " + reserved + " réservée(s)");
        show(grid, !tables.isEmpty());
        show(empty, tables.isEmpty());
    }

    private static void show(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}
