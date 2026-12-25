package com.cafe.desktop.controllers;

import com.cafe.desktop.components.CrudView;
import com.cafe.desktop.components.CrudView.Column;
import com.cafe.desktop.components.CrudView.Field;
import com.cafe.desktop.components.CrudView.Kind;
import com.cafe.desktop.components.Ui;
import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.control.TextInputDialog;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.*;

/** Définition des écrans de gestion (colonnes, formulaires, actions). */
public final class Management {
    private final ApiClient api;

    public Management(ApiClient api) {
        this.api = api;
    }

    public CrudView products() {
        CrudView view = new CrudView("Produits", List.of(Column.of("Nom", "name"),
                Column.of("Catégorie", "categoryName"), Column.money("Prix", "salePrice"),
                Column.money("Prix actuel", "currentPrice"), Column.of("Disponible", "available")),
                () -> api.get("/api/products"));
        List<Field> fields = List.of(Field.of("name", "Nom", Kind.TEXT),
                Field.choice("categoryId", "Catégorie", () -> CrudView.choices(api, "/api/categories", "name"),
                        n -> n == null ? "" : n.get("categoryId").asText()),
                Field.of("description", "Description", Kind.TEXT),
                Field.of("salePrice", "Prix de vente", Kind.NUMBER),
                Field.of("purchasePrice", "Prix d'achat", Kind.NUMBER),
                Field.of("promoPrice", "Prix promo", Kind.NUMBER),
                Field.of("promoUntil", "Promo jusqu'au (AAAA-MM-JJ)", Kind.NUMBER),
                Field.of("imageUrl", "Image (URL)", Kind.TEXT),
                Field.of("available", "Disponible", Kind.CHECK),
                new Field("variants", "Tailles (Petit:0, Grand:5)", Kind.TEXT, null, Management::variantsText));
        view.action("Ajouter", () -> view.form("Nouveau produit", fields, null, values -> {
            values.put("variants", variants((String) values.get("variants"), null));
            view.call(() -> api.post("/api/products", values));
        }));
        view.onSelected("Modifier", row -> view.form("Produit", fields, row, values -> {
            values.put("variants", variants((String) values.get("variants"), row));
            view.call(() -> api.put("/api/products/" + row.get("id").asText(), values));
        }));
        view.onSelected("Photo", row -> photo(view, row));
        view.onSelected("Retirer la photo", row -> {
            if (Ui.confirm("Retirer la photo de " + row.get("name").asText() + " ?")) {
                view.call(() -> api.delete("/api/products/" + row.get("id").asText() + "/photo"));
            }
        });
        view.onSelected("Recette", row -> recipe(view, row));
        view.onSelected("Supprimer", row -> {
            if (Ui.confirm("Supprimer " + row.get("name").asText() + " ?")) {
                view.call(() -> api.delete("/api/products/" + row.get("id").asText()));
            }
        });
        return view;
    }

    private void photo(CrudView view, JsonNode product) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Photo de " + product.get("name").asText());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images JPEG ou PNG",
                "*.jpg", "*.jpeg", "*.png"));
        File file = chooser.showOpenDialog(view.getScene().getWindow());
        if (file == null) {
            return;
        }
        view.call(() -> {
            try {
                return api.put("/api/products/" + product.get("id").asText() + "/photo",
                        Files.readAllBytes(file.toPath()));
            } catch (IOException e) {
                throw new UncheckedIOException("Fichier illisible : " + file.getName(), e);
            }
        });
    }

    private static String variantsText(JsonNode product) {
        if (product == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        product.get("variants").forEach(v -> parts.add(v.get("name").asText() + ":" + v.get("priceDelta").asText()));
        return String.join(", ", parts);
    }

    private static Map<String, String> pairs(String text) {
        Map<String, String> pairs = new LinkedHashMap<>();
        for (String part : text.split(",")) {
            int colon = part.lastIndexOf(':');
            if (colon > 0) {
                pairs.put(part.substring(0, colon).trim(), part.substring(colon + 1).trim());
            }
        }
        return pairs;
    }

    private static List<Map<String, Object>> variants(String text, JsonNode product) {
        List<Map<String, Object>> list = new ArrayList<>();
        pairs(text).forEach((name, delta) -> {
            Map<String, Object> variant = new LinkedHashMap<>();
            if (product != null) {
                product.get("variants").forEach(v -> {
                    if (v.get("name").asText().equalsIgnoreCase(name)) {
                        variant.put("id", v.get("id").asText());
                    }
                });
            }
            variant.put("name", name);
            variant.put("priceDelta", delta);
            variant.put("active", true);
            list.add(variant);
        });
        return list;
    }

    private void recipe(CrudView view, JsonNode product) {
        String path = "/api/inventory/recipes/" + product.get("id").asText();
        record Data(JsonNode recipe, JsonNode ingredients) {
        }
        Ui.async(() -> new Data(api.get(path), api.get("/api/inventory/ingredients")), data -> {
            List<String> current = new ArrayList<>();
            data.recipe().forEach(line -> {
                if (line.path("variantId").isNull()) {
                    current.add(line.get("name").asText() + ":" + line.get("quantity").asText());
                }
            });
            TextInputDialog dialog = new TextInputDialog(String.join(", ", current));
            Ui.style(dialog, "Recette de " + product.get("name").asText(),
                    "Ingrédient:quantité, séparés par des virgules");
            dialog.getEditor().setPrefColumnCount(40);
            dialog.showAndWait().ifPresent(text -> {
                Map<String, String> ids = new HashMap<>();
                data.ingredients().forEach(i -> ids.put(i.get("name").asText().toLowerCase(Locale.ROOT),
                        i.get("id").asText()));
                List<Map<String, Object>> items = new ArrayList<>();
                for (Map.Entry<String, String> e : pairs(text).entrySet()) {
                    String id = ids.get(e.getKey().toLowerCase(Locale.ROOT));
                    if (id == null) {
                        Ui.info("Ingrédient inconnu : " + e.getKey());
                        return;
                    }
                    items.add(Map.of("ingredientId", id, "quantity", e.getValue()));
                }
                view.call(() -> api.put(path, Map.of("items", items)));
            });
        });
    }

    public CrudView categories() {
        return simple("Catégories", "/api/categories",
                List.of(Column.of("Nom", "name"), Column.of("Ordre", "position"), Column.of("Active", "active")),
                List.of(Field.of("name", "Nom", Kind.TEXT), Field.of("position", "Ordre", Kind.NUMBER),
                        Field.of("active", "Active", Kind.CHECK)), true);
    }

    public CrudView supplements() {
        return simple("Suppléments", "/api/supplements",
                List.of(Column.of("Nom", "name"), Column.money("Prix", "price"), Column.of("Actif", "active")),
                List.of(Field.of("name", "Nom", Kind.TEXT), Field.of("price", "Prix", Kind.NUMBER),
                        Field.of("active", "Actif", Kind.CHECK)), false);
    }

    public CrudView tableSetup() {
        return simple("Configuration des tables", "/api/tables",
                List.of(Column.of("Numéro", "tableNumber"), Column.of("Zone", "area"),
                        Column.of("Places", "capacity"), Column.of("État", "status")),
                List.of(Field.of("tableNumber", "Numéro", Kind.TEXT), Field.of("area", "Zone", Kind.TEXT),
                        Field.of("capacity", "Places", Kind.NUMBER)), true);
    }

    public CrudView suppliers() {
        return simple("Fournisseurs", "/api/suppliers",
                List.of(Column.of("Nom", "name"), Column.of("Téléphone", "phone"), Column.of("E-mail", "email")),
                List.of(Field.of("name", "Nom", Kind.TEXT), Field.of("phone", "Téléphone", Kind.TEXT),
                        Field.of("email", "E-mail", Kind.NUMBER), Field.of("address", "Adresse", Kind.TEXT),
                        Field.of("active", "Actif", Kind.CHECK)), false);
    }

    private CrudView simple(String title, String path, List<Column> columns, List<Field> fields, boolean deletable) {
        CrudView view = new CrudView(title, columns, () -> api.get(path));
        view.action("Ajouter", () -> view.form("Ajouter", fields, null,
                values -> view.call(() -> api.post(path, values))));
        view.onSelected("Modifier", row -> view.form("Modifier", fields, row,
                values -> view.call(() -> api.put(path + "/" + row.get("id").asText(), values))));
        if (deletable) {
            view.onSelected("Supprimer", row -> {
                if (Ui.confirm("Confirmer la suppression ?")) {
                    view.call(() -> api.delete(path + "/" + row.get("id").asText()));
                }
            });
        }
        return view;
    }

    public CrudView stock() {
        CrudView view = new CrudView("Stocks", List.of(Column.of("Ingrédient", "name"), Column.of("Unité", "unit"),
                Column.of("Quantité", "currentQuantity"), Column.of("Seuil", "minimumQuantity"),
                new Column("Alerte", n -> n.get("low").asBoolean() ? "STOCK FAIBLE" : "")),
                () -> api.get("/api/inventory/ingredients"));
        List<Field> fields = List.of(Field.of("name", "Nom", Kind.TEXT), Field.of("unit", "Unité", Kind.TEXT),
                Field.of("minimumQuantity", "Seuil d'alerte", Kind.NUMBER));
        view.action("Ajouter", () -> view.form("Ingrédient", fields, null,
                values -> view.call(() -> api.post("/api/inventory/ingredients", values))));
        view.onSelected("Modifier", row -> view.form("Ingrédient", fields, row,
                values -> view.call(() -> api.put("/api/inventory/ingredients/" + row.get("id").asText(), values))));
        Map<String, String> types = new LinkedHashMap<>();
        types.put("Entrée", "IN");
        types.put("Sortie", "OUT");
        types.put("Inventaire (quantité comptée)", "ADJUSTMENT");
        view.onSelected("Mouvement", row -> view.form(row.get("name").asText(), List.of(
                        Field.choice("type", "Type", () -> types, n -> "IN"),
                        Field.of("quantity", "Quantité", Kind.NUMBER), Field.of("reason", "Motif", Kind.TEXT)), null,
                values -> view.call(() -> api.post("/api/inventory/ingredients/" + row.get("id").asText()
                        + "/movements", values))));
        return view;
    }

    public CrudView purchases() {
        CrudView view = new CrudView("Achats", List.of(Column.of("Fournisseur", "supplier"),
                Column.money("Total", "total"), Column.of("État", "status"), Column.of("Facture", "invoiceNumber"),
                Column.of("Payée", "invoicePaid")), () -> api.get("/api/purchases"));
        view.action("Commander", () -> view.form("Commande fournisseur", List.of(
                        Field.choice("supplierId", "Fournisseur",
                                () -> CrudView.choices(api, "/api/suppliers", "name"), n -> ""),
                        Field.choice("ingredientId", "Ingrédient",
                                () -> CrudView.choices(api, "/api/inventory/ingredients", "name"), n -> ""),
                        Field.of("quantity", "Quantité", Kind.NUMBER),
                        Field.of("unitPrice", "Prix unitaire", Kind.NUMBER)), null,
                v -> view.call(() -> api.post("/api/purchases", Map.of("supplierId", v.get("supplierId"),
                        "items", List.of(Map.of("ingredientId", v.get("ingredientId"),
                                "quantity", v.get("quantity"), "unitPrice", v.get("unitPrice"))))))));
        view.onSelected("Réceptionner", row -> view.call(
                () -> api.post("/api/purchases/" + row.get("id").asText() + "/receive", null)));
        view.onSelected("Facture", row -> view.form("Facture", List.of(
                        Field.of("invoiceNumber", "Numéro", Kind.TEXT), Field.of("paid", "Payée", Kind.CHECK)), null,
                v -> view.call(() -> api.put("/api/purchases/" + row.get("id").asText() + "/invoice", v))));
        return view;
    }

    public CrudView expenses() {
        CrudView view = new CrudView("Dépenses du mois", List.of(Column.of("Date", "date"),
                Column.of("Catégorie", "category"), Column.of("Description", "description"),
                Column.money("Montant", "amount"), Column.of("Par", "user")), () -> api.get("/api/expenses"));
        view.action("Ajouter", () -> view.form("Dépense", List.of(Field.of("category", "Catégorie", Kind.TEXT),
                        Field.of("description", "Description", Kind.TEXT),
                        Field.of("amount", "Montant", Kind.NUMBER),
                        new Field("paidFromCash", "Payée depuis la caisse", Kind.CHECK, null, n -> "false")), null,
                v -> view.call(() -> api.post("/api/expenses", v))));
        return view;
    }

    public CrudView employees() {
        CrudView view = new CrudView("Employés", List.of(Column.of("Nom", "fullName"),
                Column.of("Identifiant", "username"),
                new Column("Rôles", n -> n.get("roles").toString().replaceAll("[\\[\\]\"]", "")),
                Column.of("Actif", "active")), () -> api.get("/api/users"));
        Map<String, String> roles = new LinkedHashMap<>();
        roles.put("Administrateur", "ADMIN");
        roles.put("Gérant", "MANAGER");
        roles.put("Caissier", "CASHIER");
        roles.put("Serveur", "WAITER");
        roles.put("Responsable stock", "STOCK_KEEPER");
        Field role = Field.choice("role", "Rôle", () -> roles,
                n -> n == null ? "WAITER" : n.get("roles").get(0).asText());
        view.action("Ajouter", () -> view.form("Nouvel employé", List.of(
                        Field.of("fullName", "Nom complet", Kind.TEXT), Field.of("username", "Identifiant", Kind.TEXT),
                        Field.of("password", "Mot de passe (8 min.)", Kind.PASSWORD), role), null,
                v -> {
                    v.put("roles", List.of(v.remove("role")));
                    view.call(() -> api.post("/api/users", v));
                }));
        view.onSelected("Modifier", row -> view.form("Employé", List.of(
                        Field.of("fullName", "Nom complet", Kind.TEXT), Field.of("active", "Actif", Kind.CHECK),
                        Field.of("newPassword", "Nouveau mot de passe", Kind.PASSWORD), role), row,
                v -> {
                    v.put("roles", List.of(v.remove("role")));
                    view.call(() -> api.put("/api/users/" + row.get("id").asText(), v));
                }));
        view.onSelected("Supprimer", row -> !hasRole(row, "ADMIN"), row -> {
            if (Ui.confirm("Supprimer " + row.get("fullName").asText() + " ?")) {
                view.call(() -> api.delete("/api/users/" + row.get("id").asText()));
            }
        });
        return view;
    }

    private static boolean hasRole(JsonNode user, String role) {
        for (JsonNode r : user.path("roles")) {
            if (r.asText().equals(role)) {
                return true;
            }
        }
        return false;
    }
}
