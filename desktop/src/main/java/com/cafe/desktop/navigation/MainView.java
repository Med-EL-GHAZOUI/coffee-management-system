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
import javafx.scene.layout.BorderPane;

import java.util.List;

public class MainView extends BorderPane {
    public MainView(ApiClient api) {
        LocalStore store = LocalStore.defaultStore();
        Management management = new Management(api);
        List<Sidebar.Section> sections = List.of(
                Sidebar.Section.single(new Page("Dashboard", "REPORT_VIEW", () -> new DashboardView(api))),
                new Sidebar.Section("Vente", "Vente", List.of(
                        new Page("Point de vente", "ORDER_CREATE", () -> new PosView(api, store)),
                        new Page("Commandes", null, () -> new OrdersView(api)),
                        new Page("Tables", null, () -> new TablesView(api)))),
                new Sidebar.Section("Catalogue", "Catalogue", List.of(
                        new Page("Produits", "PRODUCT_MANAGE", management::products),
                        new Page("Catégories", "PRODUCT_MANAGE", management::categories),
                        new Page("Suppléments", "PRODUCT_MANAGE", management::supplements),
                        new Page("Config. tables", "TABLE_MANAGE", management::tableSetup))),
                new Sidebar.Section("Stock et achats", "Stock et achats", List.of(
                        new Page("Stocks", "STOCK_MANAGE", management::stock),
                        new Page("Fournisseurs", "SUPPLIER_MANAGE", management::suppliers),
                        new Page("Achats", "SUPPLIER_MANAGE", management::purchases))),
                new Sidebar.Section("Gestion", "Gestion", List.of(
                        new Page("Dépenses", "EXPENSE_MANAGE", management::expenses),
                        new Page("Employés", "USER_MANAGE", management::employees),
                        new Page("Rapports", "REPORT_VIEW", () -> new ReportsView(api)))),
                Sidebar.Section.single(new Page("Paramètres", null, () -> new SettingsView(api, store))));

        Label who = Ui.label(api.user().get("fullName").asText(), "muted");
        Sidebar menu = new Sidebar(sections, page -> page.permission() == null || api.can(page.permission()),
                page -> setCenter(page.view().get()),
                who, Ui.button("Se déconnecter", () -> {
                    api.logout();
                    getScene().setRoot(new LoginView(api));
                }));
        setLeft(menu);
        menu.openFirst();
    }
}
