package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;

public class ReportsView extends VBox {
    public ReportsView(ApiClient api) {
        getStyleClass().add("page");
        LocalDate today = LocalDate.now();
        DatePicker from = new DatePicker(today.withDayOfMonth(1));
        DatePicker to = new DatePicker(today);
        GridPane result = new GridPane();
        result.setHgap(14);
        result.setVgap(14);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 3);
            result.getColumnConstraints().add(column);
        }
        Runnable load = () -> {
            String range = "?from=" + from.getValue() + "&to=" + to.getValue();
            Ui.async(() -> api.get("/api/reports/summary" + range), s -> draw(result, s));
        };

        Label subtitle = Ui.label("Résultats de la période choisie", "muted");
        getChildren().addAll(
                Ui.header("Rapports", subtitle,
                        Ui.button("Export PDF", () -> export(api, "pdf", from.getValue(), to.getValue())),
                        Ui.button("Export Excel", () -> export(api, "xlsx", from.getValue(), to.getValue()))),
                Ui.row(new Label("Du"), from, new Label("au"), to, Ui.primary("Afficher", load),
                        period("Aujourd'hui", today, from, to, load),
                        period("7 jours", today.minusDays(6), from, to, load),
                        period("Ce mois", today.withDayOfMonth(1), from, to, load)),
                result);
        load.run();
    }

    private static Button period(String text, LocalDate start, DatePicker from, DatePicker to, Runnable load) {
        return Ui.button(text, () -> {
            from.setValue(start);
            to.setValue(LocalDate.now());
            load.run();
        });
    }

    private static void draw(GridPane result, JsonNode s) {
        result.getChildren().clear();
        VBox profit = stat("Bénéfice estimé", Ui.money(s.get("estimatedProfit")));
        profit.getStyleClass().add(s.get("estimatedProfit").decimalValue().signum() < 0 ? "alert" : "highlight");
        result.addRow(0, stat("Chiffre d'affaires", Ui.money(s.get("revenue"))),
                stat("Commandes payées", s.get("orders").asText()),
                stat("Panier moyen", Ui.money(s.get("averageBasket"))));
        result.addRow(1, stat("Dépenses", Ui.money(s.get("expenses"))),
                stat("Coût des produits vendus", Ui.money(s.get("costOfGoods"))),
                profit);
    }

    private static VBox stat(String title, String value) {
        VBox box = new VBox(6, Ui.label(title, "muted"), Ui.label(value, "big"));
        box.getStyleClass().add("card");
        return box;
    }

    private void export(ApiClient api, String format, LocalDate from, LocalDate to) {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("rapport-" + from + "-" + to + "." + format);
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file == null) {
            return;
        }
        Ui.async(() -> {
            try {
                api.download("/api/reports/export." + format + "?from=" + from + "&to=" + to, file.toPath());
                return file;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, Ui::saved);
    }
}
