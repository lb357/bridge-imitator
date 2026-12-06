package ru.rut_miit.pd.systems.gui.view;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.StringConverter;
import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.dto.InitData;
import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.dto.constant.DoubleConstantSetter;
import ru.rut_miit.pd.dto.constant.TableConstantSetter;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.constant.DoubleConstant;
import ru.rut_miit.pd.model.constant.TableConstant;
import ru.rut_miit.pd.model.sensor.Sensor;
import ru.rut_miit.pd.model.sensor.SensorFunctionType;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;

import java.io.File;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Ввод параметров моста и окружения, загрузка файлов, экспорт и сброс.
 */
public class InputPanel extends VBox {
    public interface Actions {
        void onSetConstant(ConstantSetter<?> setter);
        void onSetConstantFile(String path);
        void onSetSensor(SensorSetter setter);
        void onSetSensorFilePost(String path);
        void onSetSensorFileNow(String path);
        void onReset();
        void onExportConstants();
        void onExportSensors();
        void onNotify(String message);
        boolean isDarkTheme();
    }

    private final Actions actions;

    private final Button tabBridgeBtn = new Button("Мост и зона (0)");
    private final Button tabEnvBtn = new Button("Окружение (0)");
    private final VBox bridgePane = new VBox(10);
    private final VBox envPane = new VBox(10);
    private final StackPane tabContent = new StackPane(bridgePane, envPane);

    // Bridge constants tab
    private List<Constant<?>> initConstants = List.of();
    private final Map<Integer, Constant<?>> knownConstants = new LinkedHashMap<>();
    private final ObservableList<Constant<?>> constantRows = FXCollections.observableArrayList();
    private final TableView<Constant<?>> constantsTable = new TableView<>(constantRows);
    private final ComboBox<Constant<?>> constCombo = new ComboBox<>();
    private final TextField constIdField = new TextField();
    private final TextField constValueField = new TextField();
    private final Label constUnitLabel = new Label();
    private final Button editTableBtn = new Button("Редактировать таблицу (0)");
    private final Label constFormError = new Label();
    private Map<Integer, Double> manualTableBuffer = new LinkedHashMap<>();
    private boolean currentConstantIsTable = false;
    private boolean syncingConstCombo = false;

    // Environment sensors tab
    private record SensorRow(Sensor sensor, SensorValue value) {
    }

    private List<Sensor> initSensors = List.of();
    private final Map<Integer, Sensor> knownSensors = new LinkedHashMap<>();
    private final ObservableList<SensorRow> sensorRows = FXCollections.observableArrayList();
    private final TableView<SensorRow> sensorsTable = new TableView<>(sensorRows);
    private final ComboBox<Sensor> sensorCombo = new ComboBox<>();
    private final TextField sensorIdField = new TextField();
    private final TextField sensorTimeField = new TextField();
    private final TextField sensorValueField = new TextField();
    private final Label sensorUnitLabel = new Label();
    private final Label sensorHintLabel = new Label("ID, время и значение.");
    private final Label sensorFormError = new Label();
    private boolean syncingSensorCombo = false;

    private final Label fileNoteLabel = new Label("Файл не загружен.");

    public InputPanel(Actions actions) {
        this.actions = actions;
        getStyleClass().add("card");
        setSpacing(12);

        buildHeader();
        buildTabs();
        buildBridgeTab();
        buildEnvTab();
        buildBottomActions();

        switchTab(true);
    }

    private void buildHeader() {
        Label title = new Label("Параметры");
        title.getStyleClass().add("card-title");
        getChildren().add(title);
    }

    private void buildTabs() {
        tabBridgeBtn.setMaxWidth(Double.MAX_VALUE);
        tabEnvBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(tabBridgeBtn, Priority.ALWAYS);
        HBox.setHgrow(tabEnvBtn, Priority.ALWAYS);

        tabBridgeBtn.setOnAction(e -> switchTab(true));
        tabEnvBtn.setOnAction(e -> switchTab(false));

        HBox tabBar = new HBox(4, tabBridgeBtn, tabEnvBtn);
        tabBar.getStyleClass().add("tab-bar");
        getChildren().addAll(tabBar, tabContent);
        VBox.setVgrow(tabContent, Priority.ALWAYS);
    }

    private void switchTab(boolean bridgeSelected) {
        bridgePane.setVisible(bridgeSelected);
        bridgePane.setManaged(bridgeSelected);
        envPane.setVisible(!bridgeSelected);
        envPane.setManaged(!bridgeSelected);

        tabBridgeBtn.getStyleClass().setAll("seg-tab");
        tabEnvBtn.getStyleClass().setAll("seg-tab");
        if (bridgeSelected) {
            tabBridgeBtn.getStyleClass().add("seg-tab-active");
        } else {
            tabEnvBtn.getStyleClass().add("seg-tab-active");
        }
    }

    private void buildBridgeTab() {
        constantsTable.setPlaceholder(new Label("Нет данных."));
        constantsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(constantsTable, Priority.ALWAYS);

        TableColumn<Constant<?>, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(cell -> {
            Constant<?> c = cell.getValue();
            return new ReadOnlyStringWrapper(c != null ? String.valueOf(c.getId()) : "");
        });
        idCol.setMinWidth(48);
        idCol.setPrefWidth(48);
        idCol.setMaxWidth(56);

        TableColumn<Constant<?>, String> nameCol = new TableColumn<>("Константа");
        nameCol.setCellValueFactory(cell -> {
            Constant<?> c = cell.getValue();
            String text = c != null && c.getLabel() != null ? c.getLabel() : "";
            return new ReadOnlyStringWrapper(text);
        });
        nameCol.setPrefWidth(200);

        TableColumn<Constant<?>, String> valCol = new TableColumn<>("Значение");
        valCol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(formatConstantValue(cell.getValue())));
        valCol.setPrefWidth(100);

        TableColumn<Constant<?>, String> unitCol = new TableColumn<>("Ед. изм.");
        unitCol.setCellValueFactory(cell -> {
            Constant<?> c = cell.getValue();
            return new ReadOnlyStringWrapper(c != null && c.getUnit() != null ? c.getUnit() : "");
        });
        unitCol.setPrefWidth(68);

        constantsTable.getColumns().setAll(List.of(idCol, nameCol, valCol, unitCol));

        constantsTable.setRowFactory(tv -> {
            TableRow<Constant<?>> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (row.isEmpty()) {
                    return;
                }
                Constant<?> selected = row.getItem();
                loadConstantIntoForm(selected);
                if (event.getClickCount() == 2 && selected instanceof TableConstant tc) {
                    openTableEditorForConstant(tc);
                }
            });
            return row;
        });

        Label manualTitle = new Label("ЗАДАТЬ КОНСТАНТУ");
        manualTitle.getStyleClass().add("section-label");

        constCombo.setPromptText("Выбрать константу");
        constCombo.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(constCombo, Priority.ALWAYS);
        constCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Constant<?> c) {
                return c == null ? "" : GuiFormatters.formatIdLabel(c.getId(), c.getLabel());
            }

            @Override
            public Constant<?> fromString(String string) {
                return null;
            }
        });
        constCombo.valueProperty().addListener((obs, oldC, newC) -> {
            if (syncingConstCombo || newC == null) {
                return;
            }
            loadConstantIntoForm(newC);
        });

        constIdField.setPromptText("ID");
        constIdField.setPrefWidth(64);
        constIdField.setMinWidth(Region.USE_PREF_SIZE);
        constIdField.setEditable(false);
        constIdField.setFocusTraversable(false);
        constIdField.getStyleClass().add("readonly-field");

        HBox constSelectRow = new HBox(7, constCombo, constIdField);
        constSelectRow.setAlignment(Pos.CENTER_LEFT);

        constValueField.setPromptText("Значение");
        HBox.setHgrow(constValueField, Priority.ALWAYS);

        constUnitLabel.getStyleClass().add("muted-text");
        constUnitLabel.setMinWidth(Region.USE_PREF_SIZE);
        constUnitLabel.setVisible(false);
        constUnitLabel.setManaged(false);

        editTableBtn.getStyleClass().addAll("btn", "btn-small");
        editTableBtn.setVisible(false);
        editTableBtn.setManaged(false);
        HBox.setHgrow(editTableBtn, Priority.ALWAYS);
        editTableBtn.setMaxWidth(Double.MAX_VALUE);

        editTableBtn.setOnAction(e -> {
            String dialogTitle = "Табличная константа";
            try {
                int id = Integer.parseInt(constIdField.getText().trim());
                Constant<?> known = knownConstants.get(id);
                if (known != null) {
                    dialogTitle = GuiFormatters.formatIdLabel(known.getId(), known.getLabel());
                }
            } catch (NumberFormatException ignored) {
                // Keep default title
            }
            TableConstantDialog dialog = new TableConstantDialog(
                    dialogTitle,
                    manualTableBuffer,
                    actions.isDarkTheme()
            );
            if (getScene() != null) {
                dialog.initOwner(getScene().getWindow());
            }
            dialog.showAndWait().ifPresent(map -> {
                manualTableBuffer = new LinkedHashMap<>(map);
                editTableBtn.setText("Редактировать таблицу (" + manualTableBuffer.size() + ")");
            });
        });

        Button sendConstBtn = new Button("Задать");
        sendConstBtn.getStyleClass().addAll("btn-primary", "btn-small");
        sendConstBtn.setMinWidth(Region.USE_PREF_SIZE);
        sendConstBtn.setOnAction(e -> submitManualConstant());

        HBox manualRow = new HBox(7, constValueField, constUnitLabel, editTableBtn, sendConstBtn);
        manualRow.setAlignment(Pos.CENTER_LEFT);

        constFormError.getStyleClass().add("error-text");
        constFormError.setWrapText(true);
        constFormError.visibleProperty().bind(constFormError.textProperty().isNotEmpty());
        constFormError.managedProperty().bind(constFormError.textProperty().isNotEmpty());

        VBox manualBox = new VBox(6, manualTitle, constSelectRow, manualRow, constFormError);
        manualBox.getStyleClass().add("surface-box");

        bridgePane.getChildren().addAll(constantsTable, manualBox);
    }

    private void setConstantMode(boolean isTable, String unit) {
        currentConstantIsTable = isTable;
        constValueField.setVisible(!isTable);
        constValueField.setManaged(!isTable);
        editTableBtn.setVisible(isTable);
        editTableBtn.setManaged(isTable);

        boolean showUnit = !isTable && unit != null && !unit.isBlank();
        constUnitLabel.setText(showUnit ? unit : "");
        constUnitLabel.setVisible(showUnit);
        constUnitLabel.setManaged(showUnit);
    }

    private void loadConstantIntoForm(Constant<?> c) {
        if (c == null) {
            return;
        }
        constFormError.setText("");
        syncingConstCombo = true;
        try {
            constIdField.setText(String.valueOf(c.getId()));
            constCombo.setValue(knownConstants.getOrDefault(c.getId(), c));
        } finally {
            syncingConstCombo = false;
        }
        if (c instanceof DoubleConstant dc) {
            setConstantMode(false, dc.getUnit());
            constValueField.setText(dc.getValue() != null ? GuiFormatters.formatInputDouble(dc.getValue()) : "");
        } else if (c instanceof TableConstant tc) {
            manualTableBuffer = tc.getValue() != null ? new LinkedHashMap<>(tc.getValue()) : new LinkedHashMap<>();
            editTableBtn.setText("Редактировать таблицу (" + manualTableBuffer.size() + ")");
            setConstantMode(true, tc.getUnit());
        }
    }

    private void openTableEditorForConstant(TableConstant tc) {
        TableConstantDialog dialog = new TableConstantDialog(
                GuiFormatters.formatIdLabel(tc.getId(), tc.getLabel()),
                tc.getValue(),
                actions.isDarkTheme()
        );
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.showAndWait().ifPresent(updated -> {
            actions.onSetConstant(new TableConstantSetter(tc.getId(), updated));
            actions.onNotify("Константа #" + tc.getId() + " обновлена");
        });
    }

    private void submitManualConstant() {
        constFormError.setText("");
        int id;
        try {
            id = Integer.parseInt(constIdField.getText().trim());
        } catch (NumberFormatException ex) {
            constFormError.setText("Выберите константу из списка или таблицы.");
            return;
        }
        Constant<?> known = knownConstants.get(id);
        boolean isTable = (known instanceof TableConstant) || (known == null && currentConstantIsTable);
        if (isTable) {
            if (manualTableBuffer.isEmpty()) {
                constFormError.setText("Добавьте хотя бы одну запись таблицы.");
                return;
            }
            actions.onSetConstant(new TableConstantSetter(id, new LinkedHashMap<>(manualTableBuffer)));
            actions.onNotify("Константа #" + id + " отправлена");
        } else {
            OptionalDouble valOpt = GuiFormatters.parseDouble(constValueField.getText());
            if (valOpt.isEmpty()) {
                constFormError.setText("Введите корректное число.");
                return;
            }
            actions.onSetConstant(new DoubleConstantSetter(id, valOpt.getAsDouble()));
            actions.onNotify("Константа #" + id + " отправлена");
        }
    }

    private void buildEnvTab() {
        Label formTitle = new Label("ВВОД ПОКАЗАНИЯ ДАТЧИКА");
        formTitle.getStyleClass().add("section-label");

        sensorCombo.setPromptText("Выбрать датчик");
        sensorCombo.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(sensorCombo, Priority.ALWAYS);
        sensorCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Sensor sensor) {
                return sensor == null ? "" : GuiFormatters.formatIdLabel(sensor.getId(), sensor.getLabel());
            }

            @Override
            public Sensor fromString(String string) {
                return null;
            }
        });
        sensorCombo.valueProperty().addListener((obs, oldS, newS) -> {
            if (syncingSensorCombo || newS == null) {
                return;
            }
            sensorIdField.setText(String.valueOf(newS.getId()));
            updateSensorHint(newS);
        });

        sensorIdField.setPromptText("ID");
        sensorIdField.setPrefWidth(64);
        sensorIdField.setMinWidth(Region.USE_PREF_SIZE);
        sensorIdField.setEditable(false);
        sensorIdField.setFocusTraversable(false);
        sensorIdField.getStyleClass().add("readonly-field");

        HBox row1 = new HBox(7, sensorCombo, sensorIdField);
        row1.setAlignment(Pos.CENTER_LEFT);

        sensorTimeField.setText(GuiFormatters.formatDateTime(Instant.now()));
        sensorTimeField.setPromptText("Время");
        sensorTimeField.setMinWidth(138);
        HBox.setHgrow(sensorTimeField, Priority.ALWAYS);

        Button nowBtn = new Button("Сейчас");
        nowBtn.getStyleClass().addAll("btn", "btn-small");
        nowBtn.setMinWidth(Region.USE_PREF_SIZE);
        nowBtn.setOnAction(e -> sensorTimeField.setText(GuiFormatters.formatDateTime(Instant.now())));

        sensorValueField.setPromptText("Значение");
        sensorValueField.setMinWidth(74);
        sensorValueField.setPrefWidth(80);

        sensorUnitLabel.getStyleClass().add("muted-text");
        sensorUnitLabel.setMinWidth(Region.USE_PREF_SIZE);
        sensorUnitLabel.setVisible(false);
        sensorUnitLabel.setManaged(false);

        Button sendSensorBtn = new Button("Задать");
        sendSensorBtn.getStyleClass().addAll("btn-primary", "btn-small");
        sendSensorBtn.setMinWidth(Region.USE_PREF_SIZE);
        sendSensorBtn.setOnAction(e -> submitManualSensor());

        HBox row2 = new HBox(7, sensorTimeField, nowBtn, sensorValueField, sensorUnitLabel, sendSensorBtn);
        row2.setAlignment(Pos.CENTER_LEFT);

        sensorHintLabel.getStyleClass().add("muted-text");
        sensorHintLabel.setWrapText(true);

        sensorFormError.getStyleClass().add("error-text");
        sensorFormError.setWrapText(true);
        sensorFormError.visibleProperty().bind(sensorFormError.textProperty().isNotEmpty());
        sensorFormError.managedProperty().bind(sensorFormError.textProperty().isNotEmpty());

        VBox manualSensorBox = new VBox(6, formTitle, row1, row2, sensorHintLabel, sensorFormError);
        manualSensorBox.getStyleClass().add("surface-box");

        sensorsTable.setPlaceholder(new Label("Нет данных."));
        sensorsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(sensorsTable, Priority.ALWAYS);

        TableColumn<SensorRow, String> sIdCol = new TableColumn<>("ID");
        sIdCol.setCellValueFactory(cell -> {
            Sensor s = resolveRowSensor(cell.getValue());
            return new ReadOnlyStringWrapper(s != null ? String.valueOf(s.getId()) : "");
        });
        sIdCol.setMinWidth(38);
        sIdCol.setPrefWidth(40);
        sIdCol.setMaxWidth(44);

        TableColumn<SensorRow, String> timeCol = new TableColumn<>("Время");
        timeCol.setCellValueFactory(cell -> {
            SensorRow row = cell.getValue();
            SensorValue sv = row != null ? row.value() : null;
            return new ReadOnlyStringWrapper(sv != null ? GuiFormatters.formatClock(sv.getTime()) : "—");
        });
        timeCol.setMinWidth(68);
        timeCol.setPrefWidth(70);
        timeCol.setMaxWidth(76);

        TableColumn<SensorRow, String> nameCol = new TableColumn<>("Датчик");
        nameCol.setCellValueFactory(cell -> {
            Sensor s = resolveRowSensor(cell.getValue());
            String text = s != null && s.getLabel() != null ? s.getLabel() : "Датчик";
            return new ReadOnlyStringWrapper(text);
        });
        nameCol.setMinWidth(76);
        nameCol.setPrefWidth(100);

        TableColumn<SensorRow, String> valCol = new TableColumn<>("Значение");
        valCol.setCellValueFactory(cell -> {
            SensorRow row = cell.getValue();
            if (row == null || row.value() == null) {
                return new ReadOnlyStringWrapper("—");
            }
            return new ReadOnlyStringWrapper(GuiFormatters.formatDouble(row.value().getValue()));
        });
        valCol.setMinWidth(74);
        valCol.setPrefWidth(78);

        TableColumn<SensorRow, String> unitCol = new TableColumn<>("Ед. изм.");
        unitCol.setCellValueFactory(cell -> {
            Sensor s = resolveRowSensor(cell.getValue());
            String unit = (s != null && s.getSensorFunctionType() != null && s.getSensorFunctionType().getUnit() != null)
                    ? s.getSensorFunctionType().getUnit()
                    : "";
            return new ReadOnlyStringWrapper(unit);
        });
        unitCol.setMinWidth(66);
        unitCol.setPrefWidth(70);
        unitCol.setMaxWidth(84);

        TableColumn<SensorRow, String> procCol = new TableColumn<>("Статус");
        procCol.setCellValueFactory(cell -> {
            SensorRow row = cell.getValue();
            SensorValue sv = row != null ? row.value() : null;
            if (sv == null) {
                return new ReadOnlyStringWrapper("—");
            }
            return new ReadOnlyStringWrapper(sv.isProcessed() ? "Обраб." : "Ожид.");
        });
        procCol.setMinWidth(60);
        procCol.setPrefWidth(64);
        procCol.setMaxWidth(70);

        sensorsTable.getColumns().setAll(List.of(sIdCol, timeCol, nameCol, valCol, unitCol, procCol));

        sensorsTable.setRowFactory(tv -> {
            TableRow<SensorRow> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (row.isEmpty() || row.getItem() == null || row.getItem().sensor() == null) {
                    return;
                }
                SensorRow item = row.getItem();
                Sensor s = item.sensor();
                sensorFormError.setText("");
                sensorIdField.setText(String.valueOf(s.getId()));
                sensorValueField.setText(item.value() != null
                        ? GuiFormatters.formatInputDouble(item.value().getValue())
                        : "");
                syncingSensorCombo = true;
                try {
                    if (knownSensors.containsKey(s.getId())) {
                        sensorCombo.setValue(knownSensors.get(s.getId()));
                    } else {
                        sensorCombo.setValue(s);
                    }
                } finally {
                    syncingSensorCombo = false;
                }
                updateSensorHint(s);
            });
            return row;
        });

        envPane.getChildren().addAll(manualSensorBox, sensorsTable);
    }

    private static Sensor resolveRowSensor(SensorRow row) {
        if (row == null) {
            return null;
        }
        if (row.sensor() != null) {
            return row.sensor();
        }
        return row.value() != null ? row.value().getSensor() : null;
    }

    private void updateSensorHint(Sensor sensor) {
        if (sensor == null || sensor.getSensorFunctionType() == null) {
            sensorUnitLabel.setText("");
            sensorUnitLabel.setVisible(false);
            sensorUnitLabel.setManaged(false);
            sensorHintLabel.setText("ID, время (yyyy-MM-dd HH:mm:ss или ISO) и значение.");
            return;
        }
        SensorFunctionType ft = sensor.getSensorFunctionType();
        String unit = ft.getUnit();
        boolean showUnit = unit != null && !unit.isBlank();
        sensorUnitLabel.setText(showUnit ? unit : "");
        sensorUnitLabel.setVisible(showUnit);
        sensorUnitLabel.setManaged(showUnit);
        sensorHintLabel.setText(String.format("%s · [%s .. %s] %s",
                ft.getDescription(),
                GuiFormatters.formatDouble(ft.getMinValue()),
                GuiFormatters.formatDouble(ft.getMaxValue()),
                ft.getUnit()));
    }

    private void submitManualSensor() {
        sensorFormError.setText("");

        int id;
        try {
            id = Integer.parseInt(sensorIdField.getText().trim());
        } catch (NumberFormatException ex) {
            sensorFormError.setText("Выберите датчик из списка или таблицы.");
            return;
        }

        Optional<Instant> timeOpt = GuiFormatters.parseDateTime(sensorTimeField.getText());
        if (timeOpt.isEmpty()) {
            sensorFormError.setText("Неверный формат времени (yyyy-MM-dd HH:mm:ss или ISO).");
            return;
        }

        OptionalDouble valOpt = GuiFormatters.parseDouble(sensorValueField.getText());
        if (valOpt.isEmpty()) {
            sensorFormError.setText("Введите корректное число.");
            return;
        }

        double value = valOpt.getAsDouble();
        Sensor known = knownSensors.get(id);
        if (known != null && known.getSensorFunctionType() != null) {
            SensorFunctionType ft = known.getSensorFunctionType();
            if (value < ft.getMinValue() || value > ft.getMaxValue()) {
                sensorFormError.setText(String.format("Вне диапазона [%s .. %s] %s.",
                        GuiFormatters.formatDouble(ft.getMinValue()),
                        GuiFormatters.formatDouble(ft.getMaxValue()),
                        ft.getUnit()));
                return;
            }
        }

        actions.onSetSensor(new SensorSetter(timeOpt.get(), id, value));
        actions.onNotify("Показание датчика #" + id + " отправлено");
    }

    private void buildBottomActions() {
        MenuItem loadConstItem = new MenuItem("Константы");
        loadConstItem.setOnAction(e -> chooseInputFile("Файл констант", file -> {
            fileNoteLabel.setText("Файл: " + file.getName() + " (константы)");
            actions.onSetConstantFile(file.getAbsolutePath());
        }));

        MenuItem loadPostItem = new MenuItem("Датчики: постобработка");
        loadPostItem.setOnAction(e -> chooseInputFile("Файл датчиков (постобработка)", file -> {
            fileNoteLabel.setText("Файл: " + file.getName() + " (постобработка)");
            actions.onSetSensorFilePost(file.getAbsolutePath());
        }));

        MenuItem loadLiveItem = new MenuItem("Датчики: реальное время");
        loadLiveItem.setOnAction(e -> chooseInputFile("Файл датчиков (реальное время)", file -> {
            fileNoteLabel.setText("Файл: " + file.getName() + " (реальное время)");
            actions.onSetSensorFileNow(file.getAbsolutePath());
        }));

        MenuButton loadBtn = new MenuButton("Загрузить", null, loadConstItem, loadPostItem, loadLiveItem);
        loadBtn.getStyleClass().add("btn");

        MenuItem exportConstItem = new MenuItem("Константы (.json)");
        exportConstItem.setOnAction(e -> actions.onExportConstants());

        MenuItem exportSensorsItem = new MenuItem("Датчики (.json)");
        exportSensorsItem.setOnAction(e -> actions.onExportSensors());

        MenuButton exportBtn = new MenuButton("Экспорт", null, exportConstItem, exportSensorsItem);
        exportBtn.getStyleClass().add("btn-ghost");

        Button resetBtn = new Button("Сбросить");
        resetBtn.getStyleClass().add("btn-danger");
        resetBtn.setOnAction(e -> confirmAndReset());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox actionBar = new HBox(8, loadBtn, exportBtn, spacer, resetBtn);
        actionBar.setAlignment(Pos.CENTER_LEFT);

        fileNoteLabel.getStyleClass().add("muted-text");
        fileNoteLabel.setWrapText(true);

        getChildren().addAll(actionBar, fileNoteLabel);
    }

    private void chooseInputFile(String title, java.util.function.Consumer<File> onSelected) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Файлы JSON (*.json)", "*.json"),
                new FileChooser.ExtensionFilter("Все файлы", "*.*")
        );
        Window owner = getScene() != null ? getScene().getWindow() : null;
        File chosen = chooser.showOpenDialog(owner);
        if (chosen != null) {
            onSelected.accept(chosen);
        }
    }

    private void confirmAndReset() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Сброс значений");
        confirm.setHeaderText("Сбросить текущие значения?");
        confirm.setContentText("Будет отправлен сброс в СХД и очищена история графиков.");
        if (getScene() != null) {
            confirm.initOwner(getScene().getWindow());
        }
        java.net.URL cssUrl = getClass().getResource("/ru/rut_miit/pd/systems/gui/styles.css");
        if (cssUrl != null) {
            confirm.getDialogPane().getStylesheets().add(cssUrl.toExternalForm());
        }
        if (actions.isDarkTheme()) {
            confirm.getDialogPane().getStyleClass().add("dark-theme");
        }
        ButtonType yesBtn = new ButtonType("Сбросить", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtn = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        confirm.getButtonTypes().setAll(yesBtn, cancelBtn);

        confirm.showAndWait().ifPresent(btn -> {
            if (btn == yesBtn) {
                actions.onReset();
            }
        });
    }

    public void applyInitData(InitData data) {
        if (data == null) {
            initConstants = List.of();
            initSensors = List.of();
        } else {
            initConstants = data.constants() != null
                    ? data.constants().stream().filter(c -> c != null).toList()
                    : List.of();
            initSensors = data.sensors() != null
                    ? data.sensors().stream().filter(s -> s != null).toList()
                    : List.of();
        }
        rebuildConstants(List.of());
        rebuildSensors(List.of());
    }

    public void updateData(FullSystemData data) {
        if (data == null) {
            return;
        }
        rebuildConstants(data.constants());
        rebuildSensors(data.sensorValues());
    }

    private void rebuildConstants(List<Constant<?>> incomingConstants) {
        Map<Integer, Constant<?>> incomingById = new LinkedHashMap<>();
        if (incomingConstants != null) {
            for (Constant<?> c : incomingConstants) {
                if (c != null) {
                    incomingById.put(c.getId(), c);
                }
            }
        }

        List<Constant<?>> merged = new ArrayList<>();
        Map<Integer, Boolean> seenIds = new HashMap<>();
        for (Constant<?> initConst : initConstants) {
            Constant<?> effective = incomingById.getOrDefault(initConst.getId(), initConst);
            merged.add(effective);
            seenIds.put(initConst.getId(), Boolean.TRUE);
        }
        for (Constant<?> c : incomingById.values()) {
            if (!seenIds.containsKey(c.getId())) {
                merged.add(c);
            }
        }

        tabBridgeBtn.setText("Мост и зона (" + merged.size() + ")");
        constantRows.setAll(merged);

        knownConstants.clear();
        for (Constant<?> c : merged) {
            knownConstants.put(c.getId(), c);
        }
        syncingConstCombo = true;
        try {
            Constant<?> currentConst = constCombo.getValue();
            Integer selectedConstId = currentConst != null ? currentConst.getId() : null;
            constCombo.getItems().setAll(knownConstants.values());
            if (selectedConstId != null && knownConstants.containsKey(selectedConstId)) {
                constCombo.setValue(knownConstants.get(selectedConstId));
            }
        } finally {
            syncingConstCombo = false;
        }
    }

    private void rebuildSensors(List<SensorValue> incomingValues) {
        Map<Integer, SensorValue> latestBySensorId = new LinkedHashMap<>();
        if (incomingValues != null) {
            for (SensorValue sv : incomingValues) {
                if (sv == null || sv.getSensor() == null) {
                    continue;
                }
                int id = sv.getSensor().getId();
                SensorValue prev = latestBySensorId.get(id);
                if (prev == null || isNewerOrTie(sv.getTime(), prev.getTime())) {
                    latestBySensorId.put(id, sv);
                }
            }
        }

        List<SensorRow> rows = new ArrayList<>();
        Map<Integer, Boolean> seenIds = new HashMap<>();
        for (Sensor s : initSensors) {
            rows.add(new SensorRow(s, latestBySensorId.get(s.getId())));
            seenIds.put(s.getId(), Boolean.TRUE);
        }
        for (SensorValue sv : latestBySensorId.values()) {
            Sensor s = sv.getSensor();
            if (!seenIds.containsKey(s.getId())) {
                rows.add(new SensorRow(s, sv));
            }
        }

        tabEnvBtn.setText("Окружение (" + rows.size() + ")");
        sensorRows.setAll(rows);

        knownSensors.clear();
        for (SensorRow r : rows) {
            if (r.sensor() != null) {
                knownSensors.put(r.sensor().getId(), r.sensor());
            }
        }

        // Preserve user's active typing without triggering combo listener
        syncingSensorCombo = true;
        try {
            Sensor current = sensorCombo.getValue();
            Integer selectedId = current != null ? current.getId() : null;
            sensorCombo.getItems().setAll(knownSensors.values());
            if (selectedId != null && knownSensors.containsKey(selectedId)) {
                sensorCombo.setValue(knownSensors.get(selectedId));
            }
        } finally {
            syncingSensorCombo = false;
        }
    }

    private static boolean isNewerOrTie(Instant candidate, Instant current) {
        if (candidate == null && current == null) {
            return true;
        }
        if (candidate == null) {
            return false;
        }
        if (current == null) {
            return true;
        }
        return !candidate.isBefore(current);
    }

    private String formatConstantValue(Constant<?> c) {
        if (c == null || c.getValue() == null) {
            return "—";
        }
        if (c instanceof DoubleConstant dc) {
            return GuiFormatters.formatDouble(dc.getValue());
        }
        if (c instanceof TableConstant tc) {
            return "Таблица (" + tc.getValue().size() + ")";
        }
        return String.valueOf(c.getValue());
    }

    public void clear() {
        initConstants = List.of();
        initSensors = List.of();
        knownConstants.clear();
        knownSensors.clear();
        constantRows.clear();
        sensorRows.clear();
        syncingConstCombo = true;
        try {
            constCombo.getItems().clear();
        } finally {
            syncingConstCombo = false;
        }
        syncingSensorCombo = true;
        try {
            sensorCombo.getItems().clear();
        } finally {
            syncingSensorCombo = false;
        }
        manualTableBuffer.clear();
        editTableBtn.setText("Редактировать таблицу (0)");
        setConstantMode(false, null);
        constIdField.clear();
        constValueField.clear();
        constFormError.setText("");
        sensorIdField.clear();
        sensorValueField.clear();
        sensorFormError.setText("");
        updateSensorHint(null);
        tabBridgeBtn.setText("Мост и зона (0)");
        tabEnvBtn.setText("Окружение (0)");
        fileNoteLabel.setText("Файл не загружен.");
    }
}
