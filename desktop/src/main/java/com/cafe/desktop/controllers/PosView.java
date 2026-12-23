package com.cafe.desktop.controllers;

import com.cafe.desktop.components.Ui;
import com.cafe.desktop.offline.LocalStore;
import com.cafe.desktop.offline.SyncEngine;
import com.cafe.desktop.services.ApiClient;
import com.cafe.desktop.services.OfflineException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Point de vente. Les montants affichés sont indicatifs : le serveur recalcule tous les prix. */
public class PosView extends BorderPane {
    private static final String[] METHODS = {"CASH", "CARD", "MOBILE", "OTHER"};

    private final ApiClient api;
    private final LocalStore store;
    private final SyncEngine sync;

    private final FlowPane grid = new FlowPane(12, 12);
    private final HBox categoryBar = new HBox(8);
    private final ToggleGroup categoryGroup = new ToggleGroup();
    private final TextField search = new TextField();
    private final VBox lines = new VBox(10);
    private final Label total = Ui.label("0.00 MAD", "big");
    private final Label status = Ui.label("", "muted");
    private final ToggleButton dineIn = new ToggleButton("Sur place");
    private final ToggleButton takeAway = new ToggleButton("À emporter");
    private final ComboBox<JsonNode> table = new ComboBox<>();
    private final TextField customer = new TextField();
    private final ComboBox<String> method = new ComboBox<>();

    private final List<Line> cart = new ArrayList<>();
    private final Map<String, CompletableFuture<Image>> photos = new HashMap<>();
    private JsonNode products = ApiClient.JSON.createArrayNode();
    private JsonNode supplements = ApiClient.JSON.createArrayNode();
    private String category;

    private static final class Line {
        JsonNode product;
        JsonNode variant;
        final List<JsonNode> extras = new ArrayList<>();
        String note = "";
        int quantity = 1;

        BigDecimal unitPrice() {
            BigDecimal price = product.get("currentPrice").decimalValue();
            if (variant != null) {
                price = price.add(variant.get("priceDelta").decimalValue());
            }
            for (JsonNode extra : extras) {
                price = price.add(extra.get("price").decimalValue());
            }
            return price;
        }
    }

    private record Menu(JsonNode categories, JsonNode products, JsonNode supplements, JsonNode tables) {
    }

    public PosView(ApiClient api, LocalStore store) {
        this.api = api;
        this.store = store;
        this.sync = new SyncEngine(store, api);

        search.setPromptText("Rechercher un produit");
        search.textProperty().addListener((o, a, b) -> drawProducts());
        categoryBar.getStyleClass().add("category");
        grid.setPadding(new Insets(4));
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox left = new VBox(12, search, categoryBar, scroll, status);
        left.getStyleClass().add("page");
        setCenter(left);
        setRight(receipt());

        Timeline retry = new Timeline(new KeyFrame(Duration.seconds(15), e -> synchronize()));
        retry.setCycleCount(Animation.INDEFINITE);
        sceneProperty().addListener((o, before, after) -> {
            if (after == null) {
                retry.stop();
            } else {
                retry.play();
            }
        });
        load();
        synchronize();
    }

    private VBox receipt() {
        ToggleGroup type = new ToggleGroup();
        dineIn.setToggleGroup(type);
        takeAway.setToggleGroup(type);
        takeAway.setSelected(true);
        type.selectedToggleProperty().addListener((o, before, after) -> {
            if (after == null) {
                before.setSelected(true);
            }
            table.setDisable(!dineIn.isSelected());
        });
        HBox types = Ui.row(dineIn, takeAway);
        types.getStyleClass().add("category");
        table.setPromptText("Table");
        table.setDisable(true);
        table.setMaxWidth(Double.MAX_VALUE);
        table.setConverter(converter("tableNumber"));
        customer.setPromptText("Nom du client");
        method.getItems().addAll("Espèces", "Carte", "Mobile", "Autre");
        method.getSelectionModel().selectFirst();
        method.setMaxWidth(Double.MAX_VALUE);
        ScrollPane items = new ScrollPane(lines);
        items.setFitToWidth(true);
        VBox.setVgrow(items, Priority.ALWAYS);
        Button pay = Ui.primary("Encaisser", () -> submit(true));
        Button send = Ui.button("Envoyer en préparation", () -> submit(false));
        pay.setMaxWidth(Double.MAX_VALUE);
        send.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(types, customer, table, items,
                Ui.row(new Label("Total"), Ui.spacer(), total), method, pay, send);
        box.getStyleClass().add("receipt");
        box.setPrefWidth(340);
        return box;
    }

    private static StringConverter<JsonNode> converter(String field) {
        return new StringConverter<>() {
            @Override
            public String toString(JsonNode node) {
                return node == null ? "" : node.get(field).asText();
            }

            @Override
            public JsonNode fromString(String text) {
                return null;
            }
        };
    }

    private void load() {
        Ui.async(() -> {
            try {
                Menu menu = new Menu(api.get("/api/categories"), api.get("/api/products"),
                        api.get("/api/supplements"), api.get("/api/tables"));
                store.cache("menu", ApiClient.JSON.writeValueAsString(menu));
                return menu;
            } catch (OfflineException e) {
                String cached = store.cached("menu");
                if (cached == null) {
                    throw e;
                }
                return read(cached);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
        }, this::show);
    }

    private static Menu read(String cached) {
        try {
            return ApiClient.JSON.readValue(cached, Menu.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void show(Menu menu) {
        products = menu.products();
        supplements = menu.supplements();
        table.getItems().clear();
        menu.tables().forEach(table.getItems()::add);
        categoryBar.getChildren().clear();
        addCategory("Tout", null);
        for (JsonNode c : menu.categories()) {
            if (c.get("active").asBoolean()) {
                addCategory(c.get("name").asText(), c.get("id").asText());
            }
        }
        drawProducts();
    }

    private void addCategory(String name, String id) {
        ToggleButton button = new ToggleButton(name);
        button.setToggleGroup(categoryGroup);
        button.setSelected(Objects.equals(id, category));
        button.setOnAction(e -> {
            button.setSelected(true);
            category = id;
            drawProducts();
        });
        categoryBar.getChildren().add(button);
    }

    private void drawProducts() {
        grid.getChildren().clear();
        String query = search.getText().toLowerCase(Locale.ROOT).trim();
        for (JsonNode p : products) {
            if (category != null && !category.equals(p.get("categoryId").asText())
                    || !p.get("name").asText().toLowerCase(Locale.ROOT).contains(query)
                    || !p.get("available").asBoolean()) {
                continue;
            }
            Label name = new Label(p.get("name").asText());
            name.setWrapText(true);
            VBox tile = new VBox(6, picture(p), name, Ui.label(Ui.money(p.get("currentPrice")), "muted"));
            tile.getStyleClass().add("tile");
            tile.setPrefWidth(150);
            tile.setAlignment(Pos.CENTER);
            tile.setOnMouseClicked(e -> add(p));
            grid.getChildren().add(tile);
        }
    }

    private javafx.scene.Node picture(JsonNode product) {
        String url = product.path("imageUrl").asText("");
        if (url.startsWith("/api/")) {
            return uploaded(url);
        }
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file:")) {
            ImageView view = new ImageView(new Image(url, 90, 90, true, true, true));
            view.setFitHeight(90);
            view.setFitWidth(90);
            view.setPreserveRatio(true);
            return view;
        }
        Label initial = Ui.label(product.get("name").asText().substring(0, 1).toUpperCase(Locale.ROOT), "title");
        initial.setMinHeight(90);
        return initial;
    }

    /** Photo envoyée au serveur : chargée avec le jeton, une seule fois par version. */
    private ImageView uploaded(String path) {
        ImageView view = new ImageView();
        view.setFitHeight(90);
        view.setFitWidth(90);
        view.setPreserveRatio(true);
        photos.computeIfAbsent(path, p -> CompletableFuture.supplyAsync(
                        () -> new Image(new ByteArrayInputStream(api.bytes(p)), 90, 90, true, true)))
                .whenComplete((image, error) -> Platform.runLater(() -> {
                    if (error == null) {
                        view.setImage(image);
                    } else {
                        photos.remove(path); // nouvel essai au prochain affichage
                    }
                }));
        return view;
    }

    private void add(JsonNode product) {
        JsonNode variant = null;
        if (!product.get("variants").isEmpty()) {
            Map<String, JsonNode> choices = new LinkedHashMap<>();
            product.get("variants").forEach(v -> choices.put(v.get("name").asText(), v));
            ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.keySet().iterator().next(), choices.keySet());
            dialog.setHeaderText("Taille de " + product.get("name").asText());
            Optional<String> choice = dialog.showAndWait();
            if (choice.isEmpty()) {
                return;
            }
            variant = choices.get(choice.get());
        }
        for (Line line : cart) {
            if (line.product.get("id").equals(product.get("id")) && Objects.equals(line.variant, variant)
                    && line.extras.isEmpty() && line.note.isEmpty()) {
                line.quantity++;
                drawCart();
                return;
            }
        }
        Line line = new Line();
        line.product = product;
        line.variant = variant;
        cart.add(line);
        drawCart();
    }

    private void options(Line line) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setHeaderText("Options : " + line.product.get("name").asText());
        VBox content = new VBox(8);
        Map<CheckBox, JsonNode> boxes = new LinkedHashMap<>();
        for (JsonNode s : supplements) {
            if (s.get("active").asBoolean()) {
                CheckBox box = new CheckBox(s.get("name").asText() + " (+" + Ui.money(s.get("price")) + ")");
                box.setSelected(line.extras.contains(s));
                boxes.put(box, s);
                content.getChildren().add(box);
            }
        }
        TextField note = new TextField(line.note);
        note.setPromptText("Note (ex. moins de sucre)");
        content.getChildren().add(note);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        if (dialog.showAndWait().filter(ButtonType.OK::equals).isPresent()) {
            line.extras.clear();
            boxes.forEach((box, s) -> {
                if (box.isSelected()) {
                    line.extras.add(s);
                }
            });
            line.note = note.getText().trim();
            drawCart();
        }
    }

    private void drawCart() {
        lines.getChildren().clear();
        BigDecimal sum = BigDecimal.ZERO;
        for (Line line : cart) {
            BigDecimal amount = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity));
            sum = sum.add(amount);
            String name = line.product.get("name").asText()
                    + (line.variant == null ? "" : " (" + line.variant.get("name").asText() + ")");
            Button less = Ui.button("−", () -> {
                if (--line.quantity == 0) {
                    cart.remove(line);
                }
                drawCart();
            });
            Button more = Ui.button("+", () -> {
                line.quantity++;
                drawCart();
            });
            lines.getChildren().add(new VBox(4,
                    Ui.row(new Label(name), Ui.spacer(), new Label(Ui.money(amount))),
                    Ui.row(Ui.button("Options", () -> options(line)), Ui.spacer(), less,
                            new Label(String.valueOf(line.quantity)), more)));
        }
        total.setText(Ui.money(sum));
    }

    private record Outcome(String message, boolean stored) {
    }

    private void submit(boolean pay) {
        if (cart.isEmpty()) {
            return;
        }
        if (dineIn.isSelected() && table.getValue() == null) {
            Ui.info("Choisissez une table");
            return;
        }
        String id = UUID.randomUUID().toString();
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("id", id);
        order.put("orderType", dineIn.isSelected() ? "DINE_IN" : "TAKE_AWAY");
        order.put("tableId", dineIn.isSelected() ? table.getValue().get("id").asText() : null);
        order.put("customerName", customer.getText());
        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal estimate = BigDecimal.ZERO;
        for (Line line : cart) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("productId", line.product.get("id").asText());
            item.put("variantId", line.variant == null ? null : line.variant.get("id").asText());
            item.put("quantity", line.quantity);
            item.put("supplementIds", line.extras.stream().map(s -> s.get("id").asText()).toList());
            item.put("note", line.note);
            items.add(item);
            estimate = estimate.add(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity)));
        }
        order.put("items", items);
        String chosen = METHODS[method.getSelectionModel().getSelectedIndex()];
        BigDecimal amount = estimate;
        setDisable(true);
        Ui.<Object>async(() -> {
            try {
                return send(id, order, pay, chosen, amount);
            } catch (RuntimeException e) {
                return e;
            }
        }, result -> {
            setDisable(false);
            if (result instanceof Outcome outcome) {
                if (outcome.stored()) {
                    cart.clear();
                    customer.clear();
                    drawCart();
                }
                Ui.info(outcome.message());
                load();
                refreshStatus();
            } else {
                Ui.error((Throwable) result);
            }
        });
    }

    private Outcome send(String id, Map<String, Object> order, boolean pay, String chosen, BigDecimal estimate) {
        String number;
        BigDecimal due;
        try {
            JsonNode created = api.post("/api/orders", order);
            number = created.get("orderNumber").asText();
            due = created.get("remaining").decimalValue();
        } catch (OfflineException e) {
            queue("CREATE_ORDER", id, order);
            if (pay) {
                queue("PAY", id, payment(id, chosen, estimate));
            }
            return new Outcome("Hors ligne : commande enregistrée, elle sera synchronisée.", true);
        }
        if (!pay) {
            return new Outcome("Commande #" + number + " envoyée", true);
        }
        Map<String, Object> payment = payment(id, chosen, due);
        try {
            api.post("/api/orders/" + id + "/payments", payment);
        } catch (OfflineException e) {
            queue("PAY", id, payment);
            return new Outcome("Commande #" + number + " : paiement à synchroniser", true);
        } catch (RuntimeException e) {
            // La commande existe déjà : on vide le panier pour ne pas la créer deux fois.
            return new Outcome("Commande #" + number + " créée mais non payée : " + e.getMessage()
                    + "\nEncaissez-la depuis l'écran Commandes.", true);
        }
        return new Outcome("Commande #" + number + " payée : " + Ui.money(due), true);
    }

    private static Map<String, Object> payment(String orderId, String method, BigDecimal amount) {
        return Map.of("amount", amount, "method", method, "idempotencyKey", orderId + "-pay");
    }

    private void queue(String type, String orderId, Object payload) {
        try {
            store.enqueue(type, orderId, ApiClient.JSON.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void synchronize() {
        Ui.async(() -> {
            try {
                sync.flush();
                return true;
            } catch (OfflineException e) {
                return false;
            }
        }, online -> refreshStatus(online));
    }

    private void refreshStatus() {
        synchronize();
    }

    private void refreshStatus(boolean online) {
        List<LocalStore.Pending> pending = store.pending();
        long rejected = pending.stream().filter(p -> p.error() != null).count();
        status.setText((online ? "● Connecté" : "○ Hors ligne")
                + (pending.isEmpty() ? "" : " · " + pending.size() + " opération(s) en attente")
                + (rejected == 0 ? "" : " · " + rejected + " refusée(s), voir Paramètres"));
    }
}
