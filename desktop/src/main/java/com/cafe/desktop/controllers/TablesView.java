package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

public class TablesView extends VBox {
    private final ApiClient api;
    private final FlowPane grid = new FlowPane(12, 12);

    public TablesView(ApiClient api) {
        this.api = api;
        getStyleClass().add("page");
        getChildren().addAll(Ui.row(Ui.label("Plan des tables", "title"), Ui.spacer(),
                Ui.button("Actualiser", this::load)), grid);
        load();
    }

    private void load() {
        Ui.async(() -> api.get("/api/tables"), this::draw);
    }

    private void draw(JsonNode tables) {
        grid.getChildren().clear();
        for (JsonNode t : tables) {
            String status = t.get("status").asText();
            VBox card = new VBox(8, Ui.label(t.get("tableNumber").asText(), "title"),
                    new Label(t.get("capacity").asInt() + " places"), new Label(switch (status) {
                case "OCCUPIED" -> "Occupée";
                case "RESERVED" -> "Réservée";
                default -> "Disponible";
            }));
            card.getStyleClass().add("tile");
            card.setPrefWidth(160);
            if (!status.equals("OCCUPIED")) {
                String action = status.equals("RESERVED") ? "release" : "reserve";
                card.getChildren().add(Ui.button(status.equals("RESERVED") ? "Libérer" : "Réserver",
                        () -> Ui.async(() -> api.post("/api/tables/" + t.get("id").asText() + "/" + action, null),
                                x -> load())));
            }
            grid.getChildren().add(card);
        }
    }
}
