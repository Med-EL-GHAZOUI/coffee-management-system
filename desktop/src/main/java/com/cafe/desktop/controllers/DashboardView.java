package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

public class DashboardView extends ScrollPane {
    public DashboardView(ApiClient api) {
        VBox page = new VBox();
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        Ui.async(() -> api.get("/api/reports/dashboard"), d -> draw(page, d));
    }

    private void draw(VBox page, JsonNode d) {
        JsonNode today = d.get("today");
        FlowPane cards = new FlowPane(12, 12,
                card("Chiffre d'affaires", Ui.money(today.get("revenue")),
                        "Hier : " + Ui.money(d.get("previousDayRevenue"))),
                card("Commandes payées", today.get("orders").asText(),
                        d.get("ordersInProgress").asText() + " en cours"),
                card("Panier moyen", Ui.money(today.get("averageBasket")), ""),
                card("Dépenses du jour", Ui.money(today.get("expenses")), ""),
                card("Tables occupées", d.get("occupiedTables").asText(),
                        d.get("availableTables").asText() + " disponibles"),
                card("Stock faible", d.get("lowStock").asText(), "ingrédient(s)"));

        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), new NumberAxis());
        chart.setTitle("Ventes des 7 derniers jours (MAD)");
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        d.get("lastSevenDays").forEach(day -> series.getData()
                .add(new XYChart.Data<>(day.get("day").asText().substring(5), day.get("revenue").asDouble())));
        chart.getData().add(series);
        chart.getStyleClass().add("card");

        VBox top = new VBox(8, Ui.label("Produits les plus vendus aujourd'hui", "title"));
        top.getStyleClass().add("card");
        d.get("topProducts").forEach(p -> top.getChildren().add(Ui.row(new Label(p.get("name").asText()),
                Ui.spacer(), new Label(p.get("quantity").asText() + " · " + Ui.money(p.get("amount"))))));
        if (d.get("topProducts").isEmpty()) {
            top.getChildren().add(Ui.label("Aucune vente pour le moment", "muted"));
        }
        page.getChildren().setAll(Ui.label("Tableau de bord", "title"), cards, chart, top);
    }

    private static VBox card(String title, String value, String detail) {
        VBox box = new VBox(4, Ui.label(title, "muted"), Ui.label(value, "big"), Ui.label(detail, "muted"));
        box.getStyleClass().add("card");
        box.setPrefWidth(220);
        return box;
    }
}
