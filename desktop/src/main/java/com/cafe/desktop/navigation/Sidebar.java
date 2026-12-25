package com.cafe.desktop.navigation;

import com.cafe.desktop.components.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.SVGPath;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Menu latéral : des entrées simples et des groupes repliables, reliés à leurs pages par un trait. */
public class Sidebar extends VBox {
    /** Une entrée simple a une seule page et pas de nom ; un groupe a un nom et une icône. */
    public record Section(String title, String icon, List<Page> pages) {
        static Section single(Page page) {
            return new Section(null, null, List.of(page));
        }
    }

    /** Abscisse du trait : le centre de l'icône du groupe. */
    private static final double LINE_X = 23;

    /** Icônes au trait, dessinées dans un carré de 24. */
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("Dashboard", "M4 4h7v7H4z M13 4h7v7h-7z M4 13h7v7H4z M13 13h7v7h-7z"),
            Map.entry("Vente", "M3 4h3l2.5 11h10L21 7H7 M10 20a1 1 0 1 0 0.1 0 M17 20a1 1 0 1 0 0.1 0"),
            Map.entry("Point de vente", "M5 3h14v18l-3-2-2 2-2-2-2 2-2-2-3 2z M8 8h8 M8 12h8"),
            Map.entry("Commandes", "M9 4h6v3H9z M9 5H5v16h14V5h-4 M8 13l3 3 5-6"),
            Map.entry("Tables", "M3 9h18 M5 9l-1 11 M19 9l1 11 M7 9V5h10v4"),
            Map.entry("Catalogue", "M4 9h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5z M17 11h1a3 3 0 0 1 0 6h-1.5 "
                    + "M8 3v3 M12 3v3"),
            Map.entry("Produits", "M6 8h12l-1.5 13h-9z M5 8h14 M12 8l2-5h3"),
            Map.entry("Catégories", "M3 12V4h8l10 10-7 7z M7.5 8a0.5 0.5 0 1 0 0.1 0"),
            Map.entry("Suppléments", "M12 3a9 9 0 1 0 0.1 0 M12 8v8 M8 12h8"),
            Map.entry("Config. tables", "M4 7h10 M18 7h2 M16 5v4 M4 17h2 M10 17h10 M8 15v4"),
            Map.entry("Stock et achats", "M3 6h11v10H3z M14 10h4l3 3v3h-7 M7 17a2 2 0 1 0 0.1 0 "
                    + "M17 17a2 2 0 1 0 0.1 0"),
            Map.entry("Stocks", "M12 3l9 4.5v9L12 21l-9-4.5v-9z M3 7.5l9 4.5 9-4.5 M12 12v9"),
            Map.entry("Fournisseurs", "M4 21V9l8-6 8 6v12z M10 21v-6h4v6"),
            Map.entry("Achats", "M5 8h14l-1 13H6z M9 10V7a3 3 0 0 1 6 0v3"),
            Map.entry("Gestion", "M4 8h16v12H4z M9 8V4h6v4 M4 13h16"),
            Map.entry("Dépenses", "M3 6h18v13H3z M3 10h18 M7 15h4"),
            Map.entry("Employés", "M9 5a3.5 3.5 0 1 0 0.1 0 M3 20c0-8 12-8 12 0 M16 6a3 3 0 0 1 0 6 "
                    + "M18 14c2 1 3 3 3 6"),
            Map.entry("Rapports", "M4 20h16 M7 20v-7 M12 20V5 M17 20v-10"),
            Map.entry("Maintenance", "M14 6a5 5 0 0 0-6 6l-5 5 4 4 5-5a5 5 0 0 0 6-6l-3 3-4-4z"),
            Map.entry("Application", "M4 7h10 M18 7h2 M16 5v4 M4 17h2 M10 17h10 M8 15v4"),
            Map.entry("Corrections", "M4 20l4-1L19 8l-3-3L5 16z M14 7l3 3"),
            Map.entry("Journal d'audit", "M6 3h9l4 4v14H6z M9 11h7 M9 15h7"),
            Map.entry("Système", "M4 4h16v7H4z M4 13h16v7H4z M8 7.5h1 M8 16.5h1"),
            Map.entry("Sécurité", "M12 3l8 3v6c0 5-4 8-8 9-4-1-8-4-8-9V6z"),
            Map.entry("Rôles", "M9 5a3.5 3.5 0 1 0 0.1 0 M3 20c0-8 12-8 12 0 M16 11l2 2 4-4"),
            Map.entry("Café et modules", "M4 9h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5z M17 11h1a3 3 0 0 1 0 6h-1.5"),
            Map.entry("Paiements", "M3 6h18v13H3z M3 10h18 M7 15h4"),
            Map.entry("Caisses", "M4 11h16v9H4z M7 11V4h10v7 M10 15h4"),
            Map.entry("Supprimés", "M5 7h14 M9 7V4h6v3 M7 7l1 13h8l1-13"),
            Map.entry("Données", "M12 3c4 0 8 1 8 3s-4 3-8 3-8-1-8-3 4-3 8-3z M4 6v12c0 2 4 3 8 3s8-1 8-3V6 M4 12c0 2 4 3 8 3s8-1 8-3"),
            Map.entry("Paramètres", "M12 8.5a3.5 3.5 0 1 0 0.1 0 M12 2v3 M12 19v3 M2 12h3 M19 12h3 "
                    + "M5 5l2 2 M17 17l2 2 M19 5l-2 2 M7 17l-2 2"));

    private final Label brand = Ui.label("Dos Olivos", "brand");
    private final ImageView logo = new ImageView(Ui.logo(64));
    private final ToggleGroup group = new ToggleGroup();
    private final Consumer<Page> open;
    private ToggleButton first;

    public Sidebar(List<Section> sections, Predicate<Page> allowed, Consumer<Page> open, Node... footer) {
        this.open = open;
        getStyleClass().add("sidebar");

        VBox entries = new VBox(2);
        for (Section section : sections) {
            List<Page> pages = section.pages().stream().filter(allowed).toList();
            if (pages.isEmpty()) {
                continue;
            }
            if (section.title() == null) {
                entries.getChildren().add(entry(pages.get(0)));
            } else {
                entries.getChildren().add(group(section, pages));
            }
        }
        // Le menu défile sur les petits écrans ; le nom et la déconnexion restent visibles.
        ScrollPane scroll = new ScrollPane(entries);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        logo.setPreserveRatio(true);
        logo.setFitWidth(44);
        logo.setFitHeight(44);
        brand.setGraphic(logo);

        getChildren().addAll(brand, scroll);
        getChildren().addAll(footer);
    }

    /** Nom et logo choisis dans les paramètres du café ; {@code image} nulle : logo d'origine. */
    public void brand(String name, Image image) {
        brand.setText(name);
        if (image != null) {
            logo.setImage(image);
        }
    }

    /** Affiche la première page autorisée. */
    public void openFirst() {
        if (first != null) {
            first.fire();
        }
    }

    private ToggleButton entry(Page page) {
        ToggleButton button = new ToggleButton(page.title(), icon(page.title()));
        button.setToggleGroup(group);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> {
            button.setSelected(true);
            open.accept(page);
        });
        if (first == null) {
            first = button;
        }
        return button;
    }

    private Node group(Section section, List<Page> pages) {
        VBox children = new VBox();
        for (int i = 0; i < pages.size(); i++) {
            ToggleButton button = entry(pages.get(i));
            HBox.setHgrow(button, Priority.ALWAYS);
            HBox row = new HBox(guide(i == pages.size() - 1), button);
            children.getChildren().add(row);
        }

        SVGPath chevron = shape("M6 15l6-6 6 6", "nav-icon");
        HBox title = new HBox(12, icon(section.title()), new Label(section.title()), Ui.spacer(), chevron);
        title.setAlignment(Pos.CENTER_LEFT);
        Button header = new Button();
        header.setGraphic(title);
        header.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        header.getStyleClass().add("nav-group");
        header.setMaxWidth(Double.MAX_VALUE);
        // La largeur suit le bouton, pour garder le chevron à droite.
        title.prefWidthProperty().bind(header.widthProperty().subtract(28));
        header.setOnAction(e -> {
            boolean show = !children.isVisible();
            children.setVisible(show);
            children.setManaged(show);
            chevron.setRotate(show ? 0 : 180);
        });
        return new VBox(header, children);
    }

    /** Trait vertical ; il s'arrondit vers la dernière page du groupe. */
    private static Region guide(boolean last) {
        Path path = new Path();
        path.getStyleClass().add("nav-line");
        path.setManaged(false);
        Pane pane = new Pane(path);
        pane.setMinWidth(40);
        pane.setPrefWidth(40);
        pane.heightProperty().addListener((o, before, height) -> {
            double middle = height.doubleValue() / 2;
            if (last) {
                path.getElements().setAll(new MoveTo(LINE_X, 0), new LineTo(LINE_X, middle - 8),
                        new QuadCurveTo(LINE_X, middle, LINE_X + 10, middle));
            } else {
                path.getElements().setAll(new MoveTo(LINE_X, 0), new LineTo(LINE_X, height.doubleValue()));
            }
        });
        return pane;
    }

    private static SVGPath icon(String name) {
        return shape(ICONS.getOrDefault(name, "M12 8a4 4 0 1 0 0.1 0"), "nav-icon");
    }

    private static SVGPath shape(String content, String styleClass) {
        SVGPath shape = new SVGPath();
        shape.setContent(content);
        shape.getStyleClass().add(styleClass);
        return shape;
    }
}
