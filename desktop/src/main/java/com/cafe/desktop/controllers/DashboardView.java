package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class DashboardView extends ScrollPane {
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH);

    private final ApiClient api;
    private final VBox page = new VBox();

    public DashboardView(ApiClient api) {
        this.api = api;
        page.getStyleClass().add("page");
        setContent(page);
        setFitToWidth(true);
        setFitToHeight(true);
        load();
    }

    private void load() {
        Ui.async(() -> api.get("/api/reports/dashboard"), this::draw);
    }

    private void draw(JsonNode d) {
        JsonNode today = d.get("today");
        long lowStock = d.get("lowStock").asLong();

        GridPane cards = grid(33.33, 33.33, 33.34);
        cards.addRow(0,
                card("Chiffre d'affaires", Ui.money(today.get("revenue")), trend(today, d),
                        "M3 17l6-6 4 4 8-8 M15 7h6v6"),
                card("Commandes payées", today.get("orders").asText(),
                        detail(d.get("ordersInProgress").asText() + " en cours"),
                        "M9 4h6v3H9z M9 5H5v16h14V5h-4 M8 13l3 3 5-6"),
                card("Panier moyen", Ui.money(today.get("averageBasket")), detail("par commande payée"),
                        "M5 8h14l-1 13H6z M9 10V7a3 3 0 0 1 6 0v3"));
        VBox stock = card("Stock faible", String.valueOf(lowStock),
                detail(lowStock == 0 ? "Aucune alerte" : "ingrédient(s) à réapprovisionner"),
                "M12 3l10 18H2z M12 10v5 M12 18v0.1");
        if (lowStock > 0) {
            stock.getStyleClass().add("alert");
        }
        cards.addRow(1,
                card("Dépenses du jour", Ui.money(today.get("expenses")), detail("sorties enregistrées"),
                        "M3 6h18v13H3z M3 10h18 M7 15h4"),
                card("Tables occupées", d.get("occupiedTables").asText(),
                        detail(d.get("availableTables").asText() + " disponibles"),
                        "M3 9h18 M5 9l-1 11 M19 9l1 11 M7 9V5h10v4"),
                stock);

        GridPane bottom = grid(64, 36);
        bottom.addRow(0, sales(d.get("lastSevenDays")), topProducts(d.get("topProducts")));
        VBox.setVgrow(bottom, Priority.ALWAYS);
        RowConstraints fill = new RowConstraints();
        fill.setVgrow(Priority.ALWAYS);
        bottom.getRowConstraints().add(fill);

        VBox heading = new VBox(2, Ui.label("Tableau de bord", "title"),
                Ui.label(capitalize(LocalDate.now().format(TODAY)), "muted"));
        HBox header = Ui.row(heading, Ui.spacer(), Ui.button("Actualiser", this::load));

        page.getChildren().setAll(header, cards, bottom);
    }

    private static Node sales(JsonNode days) {
        NumberAxis amounts = new NumberAxis();
        amounts.setMinorTickVisible(false);
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), amounts);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setMinHeight(220);
        chart.setPrefHeight(280);
        chart.setVerticalGridLinesVisible(false);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        double total = 0;
        for (JsonNode day : days) {
            double revenue = day.get("revenue").asDouble();
            total += revenue;
            series.getData().add(new XYChart.Data<>(
                    LocalDate.parse(day.get("day").asText().substring(0, 10)).format(DAY), revenue));
        }
        chart.getData().add(series);

        StackPane body = new StackPane(chart);
        if (total == 0) {
            // Sans vente, l'axe n'a pas d'échelle : on le masque et on explique le vide.
            amounts.setAutoRanging(false);
            amounts.setUpperBound(100);
            amounts.setTickUnit(25);
            body.getChildren().add(Ui.label("Aucune vente sur les 7 derniers jours", "muted"));
        }
        VBox.setVgrow(body, Priority.ALWAYS);
        return panel("Ventes des 7 derniers jours (MAD)", body);
    }

    private static Node topProducts(JsonNode products) {
        VBox list = new VBox(12);
        int rank = 1;
        for (JsonNode p : products) {
            Label number = Ui.label(String.valueOf(rank++), "rank");
            VBox name = new VBox(new Label(p.get("name").asText()),
                    Ui.label(p.get("quantity").asText() + " vendu(s)", "muted"));
            list.getChildren().add(Ui.row(number, name, Ui.spacer(), new Label(Ui.money(p.get("amount")))));
        }
        if (products.isEmpty()) {
            list.setAlignment(Pos.CENTER);
            list.getChildren().add(Ui.label("Aucune vente pour le moment", "muted"));
        }
        VBox.setVgrow(list, Priority.ALWAYS);
        return panel("Meilleures ventes du jour", list);
    }

    private static VBox panel(String title, Node content) {
        VBox box = new VBox(14, Ui.label(title, "section-title"), content);
        box.getStyleClass().add("card");
        return box;
    }

    private static GridPane grid(double... widths) {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(14);
        for (double width : widths) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(width);
            grid.getColumnConstraints().add(column);
        }
        return grid;
    }

    private static VBox card(String title, String value, Label detail, String icon) {
        SVGPath shape = new SVGPath();
        shape.setContent(icon);
        shape.getStyleClass().add("nav-icon");
        StackPane badge = new StackPane(shape);
        badge.getStyleClass().add("badge");
        VBox text = new VBox(4, Ui.label(title, "muted"), Ui.label(value, "big"), detail);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox content = new HBox(12, text, badge);
        VBox box = new VBox(content);
        box.getStyleClass().add("card");
        return box;
    }

    private static Label detail(String text) {
        return Ui.label(text, "muted");
    }

    /** Évolution du chiffre d'affaires par rapport à la veille. */
    private static Label trend(JsonNode today, JsonNode d) {
        BigDecimal now = today.get("revenue").decimalValue();
        BigDecimal before = d.get("previousDayRevenue").decimalValue();
        if (before.signum() == 0) {
            return detail("Hier : " + Ui.money(before));
        }
        BigDecimal percent = now.subtract(before).multiply(BigDecimal.valueOf(100))
                .divide(before, 0, RoundingMode.HALF_UP);
        Label label = detail((percent.signum() > 0 ? "+" : "") + percent + " % par rapport à hier");
        label.getStyleClass().add(percent.signum() < 0 ? "down" : "up");
        return label;
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
