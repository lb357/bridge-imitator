package ru.rut_miit.pd.systems.gui.view;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;

/**
 * Диалог редактирования табличной константы вида Map&lt;Integer, Double&gt;.
 */
public class TableConstantDialog extends Dialog<Map<Integer, Double>> {
    private record EntryRow(int key, double value) {
    }

    private final ObservableList<EntryRow> rows = FXCollections.observableArrayList();
    private final Label errorLabel = new Label();

    public TableConstantDialog(String title, Map<Integer, Double> initialData) {
        this(title, initialData, false);
    }

    public TableConstantDialog(String title, Map<Integer, Double> initialData, boolean darkTheme) {
        setTitle("Табличная константа");
        setHeaderText(title != null ? title : "Редактирование таблицы");
        setResizable(true);

        if (initialData != null) {
            Map<Integer, Double> sorted = new TreeMap<>(initialData);
            sorted.forEach((k, v) -> {
                if (k != null && v != null && Double.isFinite(v)) {
                    rows.add(new EntryRow(k, v));
                }
            });
        }

        TableView<EntryRow> table = new TableView<>(rows);
        table.setPrefHeight(240);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Таблица пуста. Добавьте пары «ключ — значение» ниже."));

        TableColumn<EntryRow, Integer> keyCol = new TableColumn<>("Ключ (int)");
        keyCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().key()));

        TableColumn<EntryRow, String> valCol = new TableColumn<>("Значение");
        valCol.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(GuiFormatters.formatDouble(cell.getValue().value())));

        table.getColumns().setAll(java.util.List.of(keyCol, valCol));

        TextField keyField = new TextField();
        keyField.setPromptText("Ключ (целое)");
        keyField.setMinWidth(105);
        keyField.setPrefWidth(115);

        TextField valField = new TextField();
        valField.setPromptText("Значение");
        valField.setMinWidth(110);
        valField.setPrefWidth(140);
        HBox.setHgrow(valField, Priority.ALWAYS);

        Button addBtn = new Button("Добавить / Обновить");
        addBtn.setMinWidth(Region.USE_PREF_SIZE);
        addBtn.setOnAction(e -> {
            errorLabel.setText("");
            int key;
            try {
                key = Integer.parseInt(keyField.getText().trim());
            } catch (NumberFormatException ex) {
                errorLabel.setText("Ключ должен быть целым числом.");
                return;
            }
            OptionalDouble valOpt = GuiFormatters.parseDouble(valField.getText());
            if (valOpt.isEmpty()) {
                errorLabel.setText("Введите корректное числовое значение.");
                return;
            }
            rows.removeIf(r -> r.key() == key);
            rows.add(new EntryRow(key, valOpt.getAsDouble()));
            rows.sort(Comparator.comparingInt(EntryRow::key));
            keyField.clear();
            valField.clear();
        });

        Button removeBtn = new Button("Удалить");
        removeBtn.setMinWidth(Region.USE_PREF_SIZE);
        removeBtn.setOnAction(e -> {
            EntryRow selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                rows.remove(selected);
            }
        });

        HBox controls = new HBox(8, keyField, valField, addBtn, removeBtn);
        controls.setAlignment(Pos.CENTER_LEFT);

        errorLabel.getStyleClass().add("error-text");

        VBox content = new VBox(10, table, controls, errorLabel);
        content.setPadding(new Insets(12));
        content.setMinWidth(580);
        content.setPrefWidth(620);

        getDialogPane().setMinWidth(600);
        getDialogPane().setContent(content);

        java.net.URL cssUrl = getClass().getResource("/ru/rut_miit/pd/systems/gui/styles.css");
        if (cssUrl != null) {
            getDialogPane().getStylesheets().add(cssUrl.toExternalForm());
        }
        if (darkTheme) {
            getDialogPane().getStyleClass().add("dark-theme");
        }

        ButtonType applyType = new ButtonType("Применить", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        getDialogPane().getButtonTypes().addAll(applyType, cancelType);

        setResultConverter(buttonType -> {
            if (buttonType == applyType) {
                Map<Integer, Double> result = new LinkedHashMap<>();
                for (EntryRow row : rows) {
                    result.put(row.key(), row.value());
                }
                return result;
            }
            return null;
        });
    }
}
