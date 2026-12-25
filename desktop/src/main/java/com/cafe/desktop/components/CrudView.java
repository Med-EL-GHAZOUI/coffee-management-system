package com.cafe.desktop.components;

import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Écran liste + formulaire réutilisé par les modules de gestion. */
public class CrudView extends VBox {
    public record Column(String title, Function<JsonNode, String> value, boolean amount) {
        public Column(String title, Function<JsonNode, String> value) {
            this(title, value, false);
        }

        public static Column money(String title, String field) {
            return new Column(title, n -> n.path(field).isNumber() ? Ui.money(n.path(field)) : "", true);
        }

        public static Column of(String title, String field) {
            return new Column(title, n -> n.path(field).isNull() ? "" : Labels.of(n.path(field).asText()));
        }
    }

    public enum Kind {
        TEXT, NUMBER, CHECK, CHOICE, PASSWORD
    }

    /** {@code choices} : libellé → valeur envoyée ; {@code initial} : valeur tirée de la ligne modifiée. */
    public record Field(String name, String label, Kind kind, Supplier<Map<String, String>> choices,
                        Function<JsonNode, String> initial) {
        public static Field of(String name, String label, Kind kind) {
            return new Field(name, label, kind, null,
                    n -> n == null || n.path(name).isNull() ? "" : n.path(name).asText());
        }

        public static Field choice(String name, String label, Supplier<Map<String, String>> choices,
                                   Function<JsonNode, String> current) {
            return new Field(name, label, Kind.CHOICE, choices, current);
        }
    }

    private final TableView<JsonNode> table = new TableView<>();
    private final ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final FilteredList<JsonNode> visible = new FilteredList<>(rows);
    private final FlowPane selectionActions = new FlowPane(8, 8);
    private final HBox header;
    private final Label count = Ui.label("Chargement…", "muted");
    private final Supplier<JsonNode> loader;

    public CrudView(String title, List<Column> columns, Supplier<JsonNode> loader) {
        this.loader = loader;
        getStyleClass().add("page");
        for (Column column : columns) {
            TableColumn<JsonNode, String> c = new TableColumn<>(column.title());
            c.setCellValueFactory(d -> new ReadOnlyStringWrapper(column.value().apply(d.getValue())));
            if (column.amount()) {
                c.setComparator(Comparator.comparing(CrudView::amountOf));
            }
            table.getColumns().add(c);
        }
        SortedList<JsonNode> sorted = new SortedList<>(visible);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.setPlaceholder(Ui.empty("Rien à afficher", "Les éléments ajoutés apparaîtront ici."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(table, Priority.ALWAYS);
        TextField search = new TextField();
        search.setPromptText("Rechercher…");
        search.setPrefWidth(280);
        search.setMinWidth(200);
        search.textProperty().addListener((o, before, text) -> {
            String query = text.toLowerCase(Locale.ROOT).trim();
            visible.setPredicate(row -> columns.stream()
                    .anyMatch(column -> column.value().apply(row).toLowerCase(Locale.ROOT).contains(query)));
        });
        selectionActions.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(selectionActions, Priority.ALWAYS);
        header = Ui.header(title, count, Ui.button("Actualiser", this::load));
        getChildren().addAll(header, Ui.row(search, selectionActions), table);
        load();
    }

    public void load() {
        Ui.async(loader, loaded -> {
            List<JsonNode> list = new ArrayList<>();
            loaded.forEach(list::add);
            rows.setAll(list);
            count.setText(list.size() + (list.size() > 1 ? " éléments" : " élément"));
        });
    }

    private static BigDecimal amountOf(String text) {
        return text.isEmpty() ? BigDecimal.ZERO : new BigDecimal(text.replace(" MAD", ""));
    }

    public CrudView action(String label, Runnable action) {
        header.getChildren().add(Ui.primary(label, action));
        return this;
    }

    public CrudView onSelected(String label, Consumer<JsonNode> action) {
        return onSelected(label, row -> true, action);
    }

    /** Le bouton reste grisé pour les lignes refusées par {@code allowed}. */
    public CrudView onSelected(String label, Predicate<JsonNode> allowed, Consumer<JsonNode> action) {
        Button button = Ui.button(label,
                () -> action.accept(table.getSelectionModel().getSelectedItem()));
        var selected = table.getSelectionModel().selectedItemProperty();
        button.disableProperty().bind(Bindings.createBooleanBinding(
                () -> selected.get() == null || !allowed.test(selected.get()), selected));
        if (label.startsWith("Supprimer") || label.startsWith("Retirer")) {
            button.getStyleClass().add("danger");
        }
        selectionActions.getChildren().add(button);
        return this;
    }

    public void call(Supplier<JsonNode> request) {
        Ui.async(request, ignored -> load());
    }

    /**
     * Ouvre le formulaire. Les listes de choix sont chargées avant l'affichage.
     * Un champ numérique ou mot de passe vide est envoyé comme {@code null}.
     */
    public void form(String title, List<Field> fields, JsonNode row, Consumer<Map<String, Object>> submit) {
        Ui.async(() -> {
            Map<String, Map<String, String>> options = new HashMap<>();
            fields.stream().filter(f -> f.kind() == Kind.CHOICE)
                    .forEach(f -> options.put(f.name(), f.choices().get()));
            return options;
        }, options -> show(title, fields, row, options, submit));
    }

    private void show(String title, List<Field> fields, JsonNode row, Map<String, Map<String, String>> options,
                      Consumer<Map<String, Object>> submit) {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        Map<Field, Node> inputs = new LinkedHashMap<>();
        for (Field field : fields) {
            String initial = field.initial().apply(row);
            Node input = switch (field.kind()) {
                case CHECK -> {
                    CheckBox box = new CheckBox();
                    box.setSelected(initial.isEmpty() || initial.equals("true"));
                    yield box;
                }
                case CHOICE -> {
                    ComboBox<String> combo = new ComboBox<>();
                    Map<String, String> choices = options.get(field.name());
                    combo.getItems().addAll(choices.keySet());
                    choices.forEach((label, value) -> {
                        if (value.equals(initial)) {
                            combo.setValue(label);
                        }
                    });
                    yield combo;
                }
                case PASSWORD -> new PasswordField();
                default -> {
                    TextField text = new TextField(initial);
                    text.setPrefColumnCount(26);
                    yield text;
                }
            };
            grid.addRow(inputs.size(), new Label(field.label()), input);
            inputs.put(field, input);
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Ui.style(dialog, title, null);
        if (dialog.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
            return;
        }
        Map<String, Object> values = new LinkedHashMap<>();
        inputs.forEach((field, input) -> values.put(field.name(), switch (field.kind()) {
            case CHECK -> ((CheckBox) input).isSelected();
            case CHOICE -> options.get(field.name()).get(((ComboBox<?>) input).getValue());
            case NUMBER -> blankToNull(((TextField) input).getText().replace(',', '.'));
            case PASSWORD -> blankToNull(((PasswordField) input).getText());
            default -> ((TextField) input).getText().trim();
        }));
        submit.accept(values);
    }

    private static String blankToNull(String text) {
        return text.isBlank() ? null : text.trim();
    }

    public static Map<String, String> choices(ApiClient api, String path, String labelField) {
        Map<String, String> map = new LinkedHashMap<>();
        api.get(path).forEach(n -> map.put(n.get(labelField).asText(), n.get("id").asText()));
        return map;
    }
}
