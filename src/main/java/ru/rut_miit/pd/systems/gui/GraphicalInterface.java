package ru.rut_miit.pd.systems.gui;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.dto.InitData;
import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.systems.dps.event.DpsProcessingEvent;
import ru.rut_miit.pd.systems.dss.event.DssInitEvent;
import ru.rut_miit.pd.systems.dss.event.DssUpdatedEvent;
import ru.rut_miit.pd.systems.gui.event.GuiResetEvent;
import ru.rut_miit.pd.systems.gui.event.GuiSetConstantEvent;
import ru.rut_miit.pd.systems.gui.event.GuiSetConstantFileEvent;
import ru.rut_miit.pd.systems.gui.event.GuiSetSensorEvent;
import ru.rut_miit.pd.systems.gui.event.GuiSetSensorFileNowEvent;
import ru.rut_miit.pd.systems.gui.event.GuiSetSensorFilePostEvent;
import ru.rut_miit.pd.systems.gui.model.GuiHistoryStore;
import ru.rut_miit.pd.systems.gui.util.GuiExporter;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;
import ru.rut_miit.pd.systems.gui.view.AnalysisPanel;
import ru.rut_miit.pd.systems.gui.view.InputPanel;
import ru.rut_miit.pd.systems.gui.view.OperatorPanel;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.prefs.Preferences;

/**
 * Графический пользовательский интерфейс (ГПИ) имитатора моста.
 */
public class GraphicalInterface extends EngineSystem implements GraphicalUserInterface {
    private static final DateTimeFormatter FILE_STAMP_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm");
    private static final String PREF_DARK_THEME = "gui.darkTheme";
    private static final String MOON_PATH = "M 12 8.5 A 5 5 0 0 1 5.5 2 A 5.5 5.5 0 1 0 12 8.5 Z";
    private static final String SUN_PATH = "M 9.6 7 A 2.6 2.6 0 1 1 4.4 7 A 2.6 2.6 0 1 1 9.6 7 "
            + "M 7 1 L 7 2.5 M 7 11.5 L 7 13 M 1 7 L 2.5 7 M 11.5 7 L 13 7 "
            + "M 2.8 2.8 L 3.8 3.8 M 10.2 10.2 L 11.2 11.2 M 11.2 2.8 L 10.2 3.8 M 3.8 10.2 L 2.8 11.2";

    private final GuiHistoryStore historyStore = new GuiHistoryStore();

    private Stage stage;
    private StackPane rootPane;
    private InputPanel inputPanel;
    private OperatorPanel operatorPanel;
    private AnalysisPanel analysisPanel;

    private Rectangle topSodDot;
    private Label topSodStatusLabel;
    private Label topUpdatedLabel;
    private Button themeToggleBtn;
    private SVGPath themeIcon;
    private Label toastLabel;
    private final PauseTransition toastTimer = new PauseTransition(Duration.seconds(2.6));

    private boolean darkTheme = loadDarkThemePreference();
    private volatile boolean lastProcessingState = false;
    private volatile boolean attached = false;
    private InitData initData;

    public GraphicalInterface(Engine engine) {
        super(engine);
        getEngine().subscribe(DpsProcessingEvent.class, this::onDpsProcessing);
        getEngine().subscribe(DssUpdatedEvent.class, this::onDssUpdated);
        getEngine().subscribe(DssInitEvent.class, this::onDssInit);
    }

    public void attach(Stage stage) {
        this.stage = stage;

        BorderPane shell = new BorderPane();
        shell.setTop(buildTopBar());

        inputPanel = new InputPanel(new InputPanel.Actions() {
            @Override
            public void onSetConstant(ConstantSetter<?> setter) {
                getEngine().publish(new GuiSetConstantEvent(setter));
            }

            @Override
            public void onSetConstantFile(String path) {
                getEngine().publish(new GuiSetConstantFileEvent(path));
                showToast("Файл констант передан в СИД");
            }

            @Override
            public void onSetSensor(SensorSetter setter) {
                getEngine().publish(new GuiSetSensorEvent(setter));
            }

            @Override
            public void onSetSensorFilePost(String path) {
                getEngine().publish(new GuiSetSensorFilePostEvent(path));
                showToast("Файл датчиков (постобработка) передан в СИД");
            }

            @Override
            public void onSetSensorFileNow(String path) {
                getEngine().publish(new GuiSetSensorFileNowEvent(path));
                showToast("Файл датчиков (реальное время) передан в СИД");
            }

            @Override
            public void onReset() {
                historyStore.clear();
                inputPanel.clear();
                operatorPanel.clear();
                analysisPanel.clear();
                if (topUpdatedLabel != null) {
                    topUpdatedLabel.setText("Обновлено: —");
                }
                getEngine().publish(new GuiResetEvent());
                showToast("Значения сброшены");
            }

            @Override
            public void onExportConstants() {
                handleExportConstants();
            }

            @Override
            public void onExportSensors() {
                handleExportSensors();
            }

            @Override
            public void onNotify(String message) {
                showToast(message);
            }

            @Override
            public boolean isDarkTheme() {
                return darkTheme;
            }
        });

        operatorPanel = new OperatorPanel();
        analysisPanel = new AnalysisPanel(this::handleExportReport);

        // Tab 1: Управление и состояние
        GridPane controlGrid = new GridPane();
        controlGrid.setHgap(14);
        controlGrid.setVgap(14);
        controlGrid.setPadding(new Insets(14, 18, 16, 18));

        ColumnConstraints colLeft = new ColumnConstraints();
        colLeft.setPercentWidth(50);
        colLeft.setHgrow(Priority.ALWAYS);
        ColumnConstraints colRight = new ColumnConstraints();
        colRight.setPercentWidth(50);
        colRight.setHgrow(Priority.ALWAYS);
        controlGrid.getColumnConstraints().setAll(colLeft, colRight);

        RowConstraints rowGrow = new RowConstraints();
        rowGrow.setVgrow(Priority.ALWAYS);
        controlGrid.getRowConstraints().setAll(rowGrow);

        controlGrid.add(inputPanel, 0, 0);
        controlGrid.add(operatorPanel, 1, 0);

        Tab controlTab = new Tab("Управление и состояние", controlGrid);

        // Tab 2: Анализ и прогноз
        VBox analysisWrap = new VBox(analysisPanel);
        analysisWrap.setPadding(new Insets(14, 18, 16, 18));
        VBox.setVgrow(analysisPanel, Priority.ALWAYS);

        Tab analysisTab = new Tab("Анализ и прогноз", analysisWrap);

        TabPane tabPane = new TabPane(controlTab, analysisTab);
        tabPane.getStyleClass().add("main-tabs");
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        shell.setCenter(tabPane);

        toastLabel = new Label();
        toastLabel.getStyleClass().add("toast");
        toastLabel.setVisible(false);
        toastLabel.setMouseTransparent(true);
        toastTimer.setOnFinished(e -> toastLabel.setVisible(false));

        rootPane = new StackPane(shell, toastLabel);
        StackPane.setAlignment(toastLabel, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toastLabel, new Insets(0, 0, 16, 0));

        Scene scene = new Scene(rootPane, 1240, 780);
        URL cssUrl = getClass().getResource("/ru/rut_miit/pd/systems/gui/styles.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        } else {
            getLogger().log(Level.WARNING, "GUI stylesheet not found");
        }

        stage.setTitle("Имитатор моста");
        stage.setMinWidth(920);
        stage.setMinHeight(620);
        stage.setScene(scene);

        attached = true;
        applyTheme(darkTheme);
        applyProcessingState(lastProcessingState);
        if (initData != null) {
            applyInitData(initData);
        }
        if (historyStore.getLatestData() != null) {
            applyUpdatedData(historyStore.getLatestData());
        }

        stage.show();
        getEngine().publish(new GuiResetEvent());
    }

    private void applyTheme(boolean dark) {
        this.darkTheme = dark;
        if (rootPane != null) {
            if (dark) {
                if (!rootPane.getStyleClass().contains("dark-theme")) {
                    rootPane.getStyleClass().add("dark-theme");
                }
            } else {
                rootPane.getStyleClass().remove("dark-theme");
            }
        }
        if (themeIcon != null) {
            themeIcon.setContent(dark ? SUN_PATH : MOON_PATH);
        }
        if (themeToggleBtn != null && themeToggleBtn.getTooltip() != null) {
            themeToggleBtn.getTooltip().setText(dark ? "Переключить на светлую тему" : "Переключить на тёмную тему");
        }
        if (analysisPanel != null) {
            analysisPanel.setDarkTheme(dark);
        }
    }

    private boolean loadDarkThemePreference() {
        try {
            return Preferences.userNodeForPackage(GraphicalInterface.class).getBoolean(PREF_DARK_THEME, false);
        } catch (Exception ignored) {
            return false;
        }
    }

    private void saveDarkThemePreference(boolean dark) {
        try {
            Preferences.userNodeForPackage(GraphicalInterface.class).putBoolean(PREF_DARK_THEME, dark);
        } catch (Exception ignored) {
            // Preferences storage may be restricted in sandboxed environments
        }
    }

    private HBox buildTopBar() {
        Label title = new Label("Имитатор моста");
        title.getStyleClass().add("app-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        topSodDot = new Rectangle(8, 8);
        topSodDot.getStyleClass().add("dot-idle");
        Label sodPrefix = new Label("СОД:");
        sodPrefix.getStyleClass().add("chip-text");
        topSodStatusLabel = new Label("Ожидание");
        topSodStatusLabel.getStyleClass().add("chip-strong");
        HBox sodChip = new HBox(6, topSodDot, sodPrefix, topSodStatusLabel);
        sodChip.getStyleClass().add("status-chip");
        sodChip.setAlignment(Pos.CENTER_LEFT);

        topUpdatedLabel = new Label("Обновлено: —");
        topUpdatedLabel.getStyleClass().add("chip-text");
        HBox timeChip = new HBox(topUpdatedLabel);
        timeChip.getStyleClass().add("status-chip");
        timeChip.setAlignment(Pos.CENTER_LEFT);

        themeIcon = new SVGPath();
        themeIcon.setContent(darkTheme ? SUN_PATH : MOON_PATH);
        themeIcon.getStyleClass().add("theme-icon-svg");

        themeToggleBtn = new Button();
        themeToggleBtn.setGraphic(themeIcon);
        themeToggleBtn.getStyleClass().add("theme-icon-btn");
        themeToggleBtn.setTooltip(new Tooltip(darkTheme ? "Переключить на светлую тему" : "Переключить на тёмную тему"));
        themeToggleBtn.setOnAction(e -> {
            boolean next = !darkTheme;
            applyTheme(next);
            saveDarkThemePreference(next);
        });

        HBox topbar = new HBox(8, title, spacer, sodChip, timeChip, themeToggleBtn);
        topbar.getStyleClass().add("topbar");
        topbar.setAlignment(Pos.CENTER_LEFT);
        return topbar;
    }

    @Override
    public void onDpsProcessing(DpsProcessingEvent event) {
        if (event == null) {
            return;
        }
        boolean processing = Boolean.TRUE.equals(event.getData());
        lastProcessingState = processing;
        runOnFx(() -> {
            if (attached) {
                applyProcessingState(processing);
            }
        });
    }

    @Override
    public void onDssUpdated(DssUpdatedEvent event) {
        if (event == null || event.getData() == null) {
            return;
        }
        FullSystemData data = event.getData();
        runOnFx(() -> {
            historyStore.recordUpdate(data);
            if (attached) {
                applyUpdatedData(data);
            }
        });
    }

    private void runOnFx(Runnable task) {
        if (Platform.isFxApplicationThread()) {
            task.run();
            return;
        }
        try {
            Platform.runLater(task);
        } catch (IllegalStateException ignored) {
            // FX toolkit is not initialized yet
        }
    }

    private void applyProcessingState(boolean processing) {
        if (topSodDot != null && topSodStatusLabel != null) {
            topSodDot.getStyleClass().setAll(processing ? "dot-processing" : "dot-idle");
            topSodStatusLabel.setText(processing ? "В обработке" : "Ожидание");
        }
    }

    private void applyInitData(InitData data) {
        inputPanel.applyInitData(data);
        operatorPanel.applyInitData(data);
        analysisPanel.refresh(historyStore);
    }

    private void applyUpdatedData(FullSystemData data) {
        inputPanel.updateData(data);
        operatorPanel.updateData(data);
        analysisPanel.refresh(historyStore);
        if (topUpdatedLabel != null) {
            Instant ts = historyStore.getLastUpdatedAt();
            topUpdatedLabel.setText("Обновлено: " + GuiFormatters.formatClock(ts != null ? ts : Instant.now()));
        }
    }

    private void handleExportConstants() {
        FullSystemData latest = historyStore.getLatestData();
        List<Constant<?>> constants;
        if (latest != null && latest.constants() != null && !latest.constants().isEmpty()) {
            constants = latest.constants();
        } else if (initData != null && initData.constants() != null) {
            constants = initData.constants();
        } else {
            constants = List.of();
        }
        File target = chooseSaveFile(
                "Экспорт констант",
                "bridge-constants-" + FILE_STAMP_FMT.format(LocalDateTime.now()) + ".json",
                new FileChooser.ExtensionFilter("JSON (*.json)", "*.json"),
                new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv")
        );
        if (target == null) {
            return;
        }
        try {
            GuiExporter.exportConstants(target.toPath(), constants);
            showToast("Константы экспортированы: " + target.getName());
        } catch (IOException ex) {
            showError("Ошибка экспорта констант", ex.getMessage());
        }
    }

    private void handleExportSensors() {
        FullSystemData latest = historyStore.getLatestData();
        List<SensorValue> sensors =
                latest != null && latest.sensorValues() != null ? latest.sensorValues() : List.of();
        File target = chooseSaveFile(
                "Экспорт показаний датчиков",
                "environment-sensors-" + FILE_STAMP_FMT.format(LocalDateTime.now()) + ".json",
                new FileChooser.ExtensionFilter("JSON (*.json)", "*.json"),
                new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv")
        );
        if (target == null) {
            return;
        }
        try {
            GuiExporter.exportSensors(target.toPath(), sensors);
            showToast("Показания экспортированы: " + target.getName());
        } catch (IOException ex) {
            showError("Ошибка экспорта показаний", ex.getMessage());
        }
    }

    private void handleExportReport() {
        GuiHistoryStore.TimeInterval interval = analysisPanel.getSelectedInterval();
        List<GuiHistoryStore.Snapshot> filtered = historyStore.getFilteredSnapshots(interval);
        Optional<GuiHistoryStore.LinearRegressionResult> forecast =
                historyStore.computeLinearExtrapolation(historyStore.getTrendSeries(filtered), interval);

        File target = chooseSaveFile(
                "Экспорт аналитического отчёта",
                "bridge-report-" + FILE_STAMP_FMT.format(LocalDateTime.now()) + ".docx",
                new FileChooser.ExtensionFilter("Документ Word (*.docx)", "*.docx"),
                new FileChooser.ExtensionFilter("Документ PDF (*.pdf)", "*.pdf"),
                new FileChooser.ExtensionFilter("Таблица CSV (*.csv)", "*.csv"),
                new FileChooser.ExtensionFilter("Текстовый отчёт (*.txt)", "*.txt")
        );
        if (target == null) {
            return;
        }
        try {
            java.awt.image.BufferedImage trendImage = analysisPanel.snapshotTrendChart();
            java.awt.image.BufferedImage safetyImage = analysisPanel.snapshotSafetyChart();
            GuiExporter.exportAnalyticalReport(
                    target.toPath(),
                    historyStore.getLatestData(),
                    filtered,
                    interval,
                    forecast,
                    trendImage,
                    safetyImage
            );
            showToast("Отчёт сохранён: " + target.getName());
        } catch (IOException ex) {
            showError("Ошибка экспорта отчёта", ex.getMessage());
        }
    }

    private File chooseSaveFile(String title, String initialName, FileChooser.ExtensionFilter... filters) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialFileName(initialName);
        chooser.getExtensionFilters().addAll(filters);
        File chosen = chooser.showSaveDialog(stage);
        if (chosen == null) {
            return null;
        }
        FileChooser.ExtensionFilter selectedFilter = chooser.getSelectedExtensionFilter();
        if (selectedFilter != null && !selectedFilter.getExtensions().isEmpty()) {
            String pattern = selectedFilter.getExtensions().getFirst();
            if (pattern.startsWith("*.")) {
                String expectedExt = pattern.substring(1).toLowerCase();
                String name = chosen.getName();
                int dot = name.lastIndexOf('.');
                if (dot < 0) {
                    return new File(chosen.getParentFile(), name + expectedExt);
                }
                String currentExt = name.substring(dot).toLowerCase();
                if (!currentExt.equals(expectedExt) && filters.length > 1) {
                    return new File(chosen.getParentFile(), name.substring(0, dot) + expectedExt);
                }
            }
        }
        return chosen;
    }

    private void showToast(String message) {
        if (toastLabel == null || message == null || message.isBlank()) {
            return;
        }
        toastLabel.setText(message);
        toastLabel.setVisible(true);
        toastTimer.playFromStart();
    }

    private void showError(String header, String details) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(header);
        alert.setContentText(details != null ? details : "Ошибка ввода-вывода.");
        if (stage != null) {
            alert.initOwner(stage);
        }
        URL cssUrl = getClass().getResource("/ru/rut_miit/pd/systems/gui/styles.css");
        if (cssUrl != null) {
            alert.getDialogPane().getStylesheets().add(cssUrl.toExternalForm());
        }
        if (darkTheme) {
            alert.getDialogPane().getStyleClass().add("dark-theme");
        }
        alert.showAndWait();
    }

    @Override
    public void onDssInit(DssInitEvent event) {
        if (event == null || event.getData() == null) {
            return;
        }
        InitData snapshot = copyInitData(event.getData());
        runOnFx(() -> {
            this.initData = snapshot;
            historyStore.applyInitData(snapshot);
            if (attached) {
                applyInitData(snapshot);
            }
        });
    }

    private static InitData copyInitData(InitData raw) {
        return new InitData(
                copyNonNull(raw.sensors()),
                copyNonNull(raw.sensorSystems()),
                copyNonNull(raw.sensorGroups()),
                copyNonNull(raw.constants())
        );
    }

    private static <T> List<T> copyNonNull(List<T> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        return source.stream().filter(Objects::nonNull).toList();
    }
}
