package com.cafe.desktop.navigation;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.controllers.OrdersView;
import com.cafe.desktop.controllers.PosView;
import com.cafe.desktop.controllers.TablesView;
import com.cafe.desktop.offline.LocalStore;
import com.cafe.desktop.controllers.DashboardView;
import com.cafe.desktop.controllers.Management;
import com.cafe.desktop.controllers.ReportsView;
import com.cafe.desktop.controllers.SettingsView;
import com.cafe.desktop.services.ApiClient;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public class MainView extends BorderPane {
    public MainView(ApiClient api) {
        LocalStore store = LocalStore.defaultStore();
        Management management = new Management(api);
        List<Page> pages = new ArrayList<>();
        pages.add(new Page("Dashboard", "REPORT_VIEW", () -> new DashboardView(api)));
        pages.add(new Page("Point de vente", "ORDER_CREATE", () -> new PosView(api, store)));
        pages.add(new Page("Commandes", null, () -> new OrdersView(api)));
        pages.add(new Page("Tables", null, () -> new TablesView(api)));
        pages.add(new Page("Produits", "PRODUCT_MANAGE", management::products));
        pages.add(new Page("Catégories", "PRODUCT_MANAGE", management::categories));
        pages.add(new Page("Suppléments", "PRODUCT_MANAGE", management::supplements));
        pages.add(new Page("Config. tables", "TABLE_MANAGE", management::tableSetup));
        pages.add(new Page("Stocks", "STOCK_MANAGE", management::stock));
        pages.add(new Page("Fournisseurs", "SUPPLIER_MANAGE", management::suppliers));
        pages.add(new Page("Achats", "SUPPLIER_MANAGE", management::purchases));
        pages.add(new Page("Dépenses", "EXPENSE_MANAGE", management::expenses));
        pages.add(new Page("Employés", "USER_MANAGE", management::employees));
        pages.add(new Page("Rapports", "REPORT_VIEW", () -> new ReportsView(api)));
        pages.add(new Page("Paramètres", null, () -> new SettingsView(api, store)));
        // pages

        VBox menu = new VBox(4, Ui.label("Café Manager", "brand"));
        menu.getStyleClass().add("sidebar");
        ToggleGroup group = new ToggleGroup();
        ToggleButton first = null;
        for (Page page : pages) {
            if (page.permission() != null && !api.can(page.permission())) {
                continue;
            }
            ToggleButton entry = new ToggleButton(page.title());
            entry.setToggleGroup(group);
            entry.setMaxWidth(Double.MAX_VALUE);
            entry.setOnAction(e -> {
                entry.setSelected(true);
                setCenter(page.view().get());
            });
            menu.getChildren().add(entry);
            first = first == null ? entry : first;
        }
        Region filler = new Region();
        VBox.setVgrow(filler, Priority.ALWAYS);
        Label who = Ui.label(api.user().get("fullName").asText(), "muted");
        menu.getChildren().addAll(filler, who, Ui.button("Se déconnecter", () -> {
            api.logout();
            getScene().setRoot(new LoginView(api));
        }));
        setLeft(menu);
        if (first != null) {
            first.fire();
        }
    }
}
