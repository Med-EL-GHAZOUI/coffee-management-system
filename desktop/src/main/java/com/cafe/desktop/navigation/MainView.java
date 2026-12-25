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
import com.cafe.desktop.controllers.SystemViews;
import com.cafe.desktop.services.ApiClient;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;

import java.util.List;
import java.util.Locale;

public class MainView extends BorderPane {
    public MainView(ApiClient api) {
        LocalStore store = LocalStore.defaultStore();
        Management management = new Management(api);
        SystemViews system = new SystemViews(api);
        String superAdmin = "SYSTEM_MANAGE";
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
                new Sidebar.Section("Maintenance", "Maintenance", List.of(
                        new Page("Journal d'audit", superAdmin, system::audit),
                        new Page("Système", superAdmin, system::status),
                        new Page("Sécurité", superAdmin, system::accounts))),
                new Sidebar.Section("Application", "Application", List.of(
                        new Page("Rôles", superAdmin, system::roles),
                        new Page("Café et modules", superAdmin, system::cafe))),
                new Sidebar.Section("Corrections", "Corrections", List.of(
                        new Page("Paiements", superAdmin, system::payments),
                        new Page("Caisses", superAdmin, system::cashSessions),
                        new Page("Supprimés", superAdmin, system::deletedUsers),
                        new Page("Données", superAdmin, system::data))),
                Sidebar.Section.single(new Page("Paramètres", null, () -> new SettingsView(api, store))));

        String name = api.user().get("fullName").asText();
        Label who = new Label(name);
        who.setGraphic(Ui.label(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), "rank"));
        who.setGraphicTextGap(10);
        Button logout = Ui.button("Se déconnecter", () -> {
            api.logout();
            getScene().setRoot(new LoginView(api));
        });
        logout.setMaxWidth(Double.MAX_VALUE);
        Sidebar menu = new Sidebar(sections, page -> page.permission() == null || api.can(page.permission()),
                page -> setCenter(page.view().get()),
                who, logout);
        setLeft(menu);
        Ui.async(() -> api.get("/api/settings"),
                cafe -> menu.brand(cafe.path("name").asText("Dos Olivos"), SystemViews.image(cafe.path("logo"))));
        menu.openFirst();
    }
}
