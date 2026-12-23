package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;

public class ReportsView extends VBox {
    public ReportsView(ApiClient api) {
        getStyleClass().add("page");
        DatePicker from = new DatePicker(LocalDate.now().withDayOfMonth(1));
        DatePicker to = new DatePicker(LocalDate.now());
        VBox result = new VBox(8);
        result.getStyleClass().add("card");
        Runnable load = () -> {
            String range = "?from=" + from.getValue() + "&to=" + to.getValue();
            Ui.async(() -> api.get("/api/reports/summary" + range), s -> result.getChildren().setAll(
                    new Label("Chiffre d'affaires : " + Ui.money(s.get("revenue"))),
                    new Label("Commandes payées : " + s.get("orders").asText()),
                    new Label("Panier moyen : " + Ui.money(s.get("averageBasket"))),
                    new Label("Dépenses : " + Ui.money(s.get("expenses"))),
                    new Label("Coût des produits vendus : " + Ui.money(s.get("costOfGoods"))),
                    Ui.label("Bénéfice estimé : " + Ui.money(s.get("estimatedProfit")), "title")));
        };
        getChildren().addAll(Ui.label("Rapports", "title"),
                Ui.row(new Label("Du"), from, new Label("au"), to, Ui.primary("Afficher", load),
                        Ui.button("Export PDF", () -> export(api, "pdf", from.getValue(), to.getValue())),
                        Ui.button("Export Excel", () -> export(api, "xlsx", from.getValue(), to.getValue()))),
                result);
        load.run();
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
        }, saved -> Ui.info("Enregistré : " + saved));
    }
}
