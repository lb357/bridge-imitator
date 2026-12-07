package ru.rut_miit.pd.systems.gui.view;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import ru.rut_miit.pd.systems.gui.model.GuiHistoryStore;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;

import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Меню анализа: график тренда S с линейной экстраполяцией, график оценок безопасности и экспорт отчёта.
 */
public class AnalysisPanel extends VBox {
    private static final Color[] LIGHT_PALETTE = {
            Color.web("#1e7e49"),
            Color.web("#1f5a99"),
            Color.web("#b37700"),
            Color.web("#c0352b"),
            Color.web("#6b4c9a"),
            Color.web("#1f7a78")
    };

    private static final Color[] DARK_PALETTE = {
            Color.web("#34b36d"),
            Color.web("#5b9bd5"),
            Color.web("#d99b26"),
            Color.web("#e05248"),
            Color.web("#a682e0"),
            Color.web("#3dc2be")
    };

    private final ComboBox<GuiHistoryStore.TimeInterval> intervalCombo = new ComboBox<>();
    private final Button exportReportBtn = new Button("Экспорт отчёта");

    private final Line trendFactLine = new Line(0, 0, 14, 0);
    private final Line trendForecastLine = new Line(0, 0, 14, 0);
    private final ChartCanvas trendChart = new ChartCanvas();
    private final Label sNowLabel = new Label("S сейчас: —");
    private final Label sForecastLabel = new Label("Прогноз: —");

    private final FlowPane seriesSelectorPane = new FlowPane(12, 6);
    private final ChartCanvas safetyChart = new ChartCanvas();
    private final Label rNowLabel = new Label("R сейчас: —");
    private final Label worstGroupLabel = new Label("Максимум: —");
    private final Label safetyZoneNoteLabel = new Label("Порог внимания: 80% · Авария: 100%");

    private boolean showOverallR = true;
    private final Map<Integer, Boolean> groupVisibility = new LinkedHashMap<>();
    private Map<Integer, String> renderedGroups = Map.of();
    private GuiHistoryStore currentStore;
    private boolean darkTheme = false;

    public AnalysisPanel(Runnable onExportReport) {
        getStyleClass().add("card");
        setSpacing(12);

        buildHeader(onExportReport);
        buildChartsGrid();
    }

    private void buildHeader(Runnable onExportReport) {
        Label title = new Label("Анализ и прогноз");
        title.getStyleClass().add("card-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        intervalCombo.getItems().setAll(GuiHistoryStore.TimeInterval.values());
        intervalCombo.setValue(GuiHistoryStore.TimeInterval.ALL);
        intervalCombo.setPrefWidth(135);
        intervalCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (currentStore != null) {
                refresh(currentStore);
            }
        });

        exportReportBtn.getStyleClass().add("btn-primary");
        exportReportBtn.setOnAction(e -> {
            if (onExportReport != null) {
                onExportReport.run();
            }
        });

        HBox tools = new HBox(8, intervalCombo, exportReportBtn);
        tools.setAlignment(Pos.CENTER_RIGHT);

        HBox head = new HBox(12, title, spacer, tools);
        head.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(head);
    }

    private void buildChartsGrid() {
        // Left: Trend S
        Label trendTitle = new Label("Индикатор тренда S");
        trendTitle.getStyleClass().add("chart-title");

        HBox trendLegend = buildTrendLegend();
        Region trendSpacer = new Region();
        HBox.setHgrow(trendSpacer, Priority.ALWAYS);
        HBox trendHead = new HBox(10, trendTitle, trendSpacer, trendLegend);
        trendHead.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(trendChart, Priority.ALWAYS);

        sNowLabel.getStyleClass().add("row-sub");
        sForecastLabel.getStyleClass().add("row-sub");
        HBox trendFoot = new HBox(16, sNowLabel, sForecastLabel);
        trendFoot.setAlignment(Pos.CENTER_LEFT);

        VBox trendCard = new VBox(8, trendHead, trendChart, trendFoot);
        trendCard.getStyleClass().add("chart-card");

        // Right: Safety R and groups
        Label safetyTitle = new Label("Оценки безопасности");
        safetyTitle.getStyleClass().add("chart-title");

        seriesSelectorPane.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(safetyChart, Priority.ALWAYS);

        rNowLabel.getStyleClass().add("row-sub");
        rNowLabel.setMinWidth(Region.USE_PREF_SIZE);
        worstGroupLabel.getStyleClass().add("row-sub");
        worstGroupLabel.setMinWidth(Region.USE_PREF_SIZE);
        safetyZoneNoteLabel.getStyleClass().add("muted-text");
        safetyZoneNoteLabel.setMinWidth(Region.USE_PREF_SIZE);
        FlowPane safetyFoot = new FlowPane(14, 4, rNowLabel, worstGroupLabel, safetyZoneNoteLabel);
        safetyFoot.setAlignment(Pos.CENTER_LEFT);

        VBox safetyCard = new VBox(8, safetyTitle, seriesSelectorPane, safetyChart, safetyFoot);
        safetyCard.getStyleClass().add("chart-card");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        VBox.setVgrow(grid, Priority.ALWAYS);

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setHgrow(Priority.ALWAYS);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().setAll(col1, col2);

        RowConstraints row1 = new RowConstraints();
        row1.setVgrow(Priority.ALWAYS);
        grid.getRowConstraints().setAll(row1);

        grid.add(trendCard, 0, 0);
        grid.add(safetyCard, 1, 0);

        getChildren().add(grid);
        rebuildSeriesCheckboxes(Map.of());
    }

    private HBox buildTrendLegend() {
        trendFactLine.setStroke(trendLineColor());
        trendFactLine.setStrokeWidth(2.0);
        Label factLbl = new Label("Фактический");
        factLbl.getStyleClass().add("muted-text");

        trendForecastLine.setStroke(forecastLineColor());
        trendForecastLine.setStrokeWidth(1.8);
        trendForecastLine.getStrokeDashArray().setAll(4.0, 3.0);
        Label forecastLbl = new Label("Прогнозируемый");
        forecastLbl.getStyleClass().add("muted-text");

        HBox legend = new HBox(8, trendFactLine, factLbl, trendForecastLine, forecastLbl);
        legend.setAlignment(Pos.CENTER_RIGHT);
        return legend;
    }

    public void setDarkTheme(boolean darkTheme) {
        this.darkTheme = darkTheme;
        trendChart.setDarkTheme(darkTheme);
        safetyChart.setDarkTheme(darkTheme);
        trendFactLine.setStroke(trendLineColor());
        trendForecastLine.setStroke(forecastLineColor());
        rebuildSeriesCheckboxes(renderedGroups);
        if (currentStore != null) {
            refresh(currentStore);
        }
    }

    private Color primarySafetyColor() {
        return primarySafetyColor(darkTheme);
    }

    private Color primarySafetyColor(boolean dark) {
        return dark ? Color.web("#e4e8ee") : Color.web("#171c22");
    }

    private Color trendLineColor() {
        return trendLineColor(darkTheme);
    }

    private Color trendLineColor(boolean dark) {
        return dark ? Color.web("#5b9bd5") : Color.web("#1f5a99");
    }

    private Color forecastLineColor() {
        return forecastLineColor(darkTheme);
    }

    private Color forecastLineColor(boolean dark) {
        return dark ? Color.web("#d99b26") : Color.web("#b37700");
    }

    private Color[] activePalette() {
        return palette(darkTheme);
    }

    private Color[] palette(boolean dark) {
        return dark ? DARK_PALETTE : LIGHT_PALETTE;
    }

    public GuiHistoryStore.TimeInterval getSelectedInterval() {
        return intervalCombo.getValue() != null ? intervalCombo.getValue() : GuiHistoryStore.TimeInterval.ALL;
    }

    public void refresh(GuiHistoryStore store) {
        this.currentStore = store;
        if (store == null) {
            clear();
            return;
        }

        GuiHistoryStore.TimeInterval interval = getSelectedInterval();
        List<GuiHistoryStore.Snapshot> snapshots = store.getFilteredSnapshots(interval);
        Map<Integer, String> knownGroups = store.getKnownGroups();
        Map<Integer, Double> groupWarnings = store.getGroupWarningPercents();

        for (Integer gid : knownGroups.keySet()) {
            groupVisibility.putIfAbsent(gid, false);
        }
        if (!knownGroups.equals(renderedGroups)) {
            rebuildSeriesCheckboxes(knownGroups);
            renderedGroups = new LinkedHashMap<>(knownGroups);
        }

        // Trend S chart
        List<GuiHistoryStore.TimeValuePoint> trendPoints = store.getTrendSeries(snapshots);
        Optional<GuiHistoryStore.LinearRegressionResult> forecastOpt =
                store.computeLinearExtrapolation(trendPoints, interval);
        List<ChartCanvas.Series> trendSeries = buildTrendSeries(trendPoints, forecastOpt, darkTheme);
        Instant nowDivider = (forecastOpt.isPresent() && !trendPoints.isEmpty())
                ? trendPoints.getLast().time()
                : null;
        if (forecastOpt.isPresent()) {
            GuiHistoryStore.LinearRegressionResult forecast = forecastOpt.get();
            sForecastLabel.setText("Прогноз (" + formatHorizon(forecast.horizon()) + "): "
                    + GuiFormatters.formatPercentValue(forecast.forecastEndValue()));
        } else {
            sForecastLabel.setText("Прогноз: —");
        }

        sNowLabel.setText(!trendPoints.isEmpty()
                ? "S сейчас: " + GuiFormatters.formatPercentValue(trendPoints.getLast().value())
                : "S сейчас: —");

        trendChart.setChartData("S, %", 80.0, nowDivider, trendSeries);

        // Safety R & groups chart
        List<Double> selectedThresholds = new ArrayList<>();
        List<ChartCanvas.Series> safetySeries = buildSafetySeries(
                store, snapshots, knownGroups, groupWarnings, darkTheme, selectedThresholds
        );

        Double safetyWarningPercent = resolveUniformWarningThreshold(selectedThresholds);
        if (selectedThresholds.isEmpty()) {
            safetyZoneNoteLabel.setText("Серии скрыты");
        } else if (safetyWarningPercent != null) {
            safetyZoneNoteLabel.setText("Порог внимания: "
                    + GuiFormatters.formatDouble(safetyWarningPercent) + "% · Авария: 100%");
        } else {
            safetyZoneNoteLabel.setText("Разные пороги внимания · Авария: 100%");
        }

        safetyChart.setChartData("отклонение, %", safetyWarningPercent, null, safetySeries);

        if (!snapshots.isEmpty()) {
            GuiHistoryStore.Snapshot latest = snapshots.getLast();
            rNowLabel.setText("R сейчас: " + (latest.safetyPercent() != null
                    ? GuiFormatters.formatPercentValue(latest.safetyPercent()) : "—"));

            GuiHistoryStore.GroupPoint worst = null;
            for (GuiHistoryStore.GroupPoint gp : latest.groups().values()) {
                if (worst == null || gp.percent() > worst.percent()) {
                    worst = gp;
                }
            }
            worstGroupLabel.setText(worst != null
                    ? "Максимум: G" + worst.id() + " · " + GuiFormatters.formatPercentValue(worst.percent())
                    : "Максимум: —");
        } else {
            rNowLabel.setText("R сейчас: —");
            worstGroupLabel.setText("Максимум: —");
        }
    }

    private Double resolveUniformWarningThreshold(List<Double> thresholds) {
        if (thresholds.isEmpty()) {
            return null;
        }
        double first = thresholds.getFirst();
        if (!Double.isFinite(first) || first <= 0.0 || first >= 100.0) {
            return null;
        }
        for (int i = 1; i < thresholds.size(); i++) {
            if (Math.abs(thresholds.get(i) - first) > 0.05) {
                return null;
            }
        }
        return first;
    }

    private void rebuildSeriesCheckboxes(Map<Integer, String> knownGroups) {
        seriesSelectorPane.getChildren().clear();

        CheckBox rBox = new CheckBox("R (Общая)");
        rBox.setSelected(showOverallR);
        rBox.setGraphic(new Rectangle(12, 3, primarySafetyColor()));
        rBox.setGraphicTextGap(6);
        rBox.setOnAction(e -> {
            showOverallR = rBox.isSelected();
            if (currentStore != null) {
                refresh(currentStore);
            }
        });
        seriesSelectorPane.getChildren().add(rBox);

        Color[] palette = activePalette();
        int colorIdx = 0;
        for (Map.Entry<Integer, String> entry : knownGroups.entrySet()) {
            int gid = entry.getKey();
            String label = entry.getValue();
            Color color = palette[colorIdx % palette.length];
            colorIdx++;

            CheckBox cb = new CheckBox(GuiFormatters.formatIdLabel(gid, label));
            cb.setSelected(Boolean.TRUE.equals(groupVisibility.getOrDefault(gid, false)));
            cb.setGraphic(new Rectangle(12, 3, color));
            cb.setGraphicTextGap(6);
            cb.setOnAction(e -> {
                groupVisibility.put(gid, cb.isSelected());
                if (currentStore != null) {
                    refresh(currentStore);
                }
            });
            seriesSelectorPane.getChildren().add(cb);
        }
    }

    private String formatHorizon(Duration horizon) {
        if (horizon == null) {
            return "+0 с";
        }
        long totalSeconds = Math.max(1L, Math.round(horizon.toMillis() / 1000.0));
        if (totalSeconds < 60L) {
            return "+" + totalSeconds + " с";
        }
        if (totalSeconds < 600L) {
            long mins = totalSeconds / 60L;
            long secs = totalSeconds % 60L;
            return secs == 0L ? ("+" + mins + " мин") : ("+" + mins + " мин " + secs + " с");
        }
        if (totalSeconds < 3600L) {
            long mins = Math.round(totalSeconds / 60.0);
            return mins < 60L ? ("+" + mins + " мин") : "+1 ч";
        }
        if (totalSeconds < 48L * 3600L) {
            long totalMinutes = Math.round(totalSeconds / 60.0);
            long hours = totalMinutes / 60L;
            long mins = totalMinutes % 60L;
            if (mins == 0L || hours >= 12L) {
                return "+" + Math.round(totalSeconds / 3600.0) + " ч";
            }
            return "+" + hours + " ч " + mins + " мин";
        }
        double days = Math.round((totalSeconds / 86400.0) * 10.0) / 10.0;
        return "+" + GuiFormatters.formatDouble(days) + " дн.";
    }

    private List<ChartCanvas.Series> buildTrendSeries(
            List<GuiHistoryStore.TimeValuePoint> trendPoints,
            Optional<GuiHistoryStore.LinearRegressionResult> forecastOpt,
            boolean dark
    ) {
        List<ChartCanvas.Series> series = new ArrayList<>();
        if (!trendPoints.isEmpty()) {
            series.add(new ChartCanvas.Series(
                    "S",
                    trendLineColor(dark),
                    1.8,
                    false,
                    trendPoints
            ));
        }
        forecastOpt.ifPresent(forecast -> series.add(new ChartCanvas.Series(
                "Прогноз S",
                forecastLineColor(dark),
                1.7,
                true,
                forecast.forecastPoints()
        )));
        return series;
    }

    private List<ChartCanvas.Series> buildSafetySeries(
            GuiHistoryStore store,
            List<GuiHistoryStore.Snapshot> snapshots,
            Map<Integer, String> knownGroups,
            Map<Integer, Double> groupWarnings,
            boolean dark,
            List<Double> selectedThresholdsOut
    ) {
        List<ChartCanvas.Series> series = new ArrayList<>();
        List<GuiHistoryStore.TimeValuePoint> rPoints = store.getSafetySeries(snapshots);
        if (showOverallR) {
            if (selectedThresholdsOut != null) {
                selectedThresholdsOut.add(80.0);
            }
            if (!rPoints.isEmpty()) {
                series.add(new ChartCanvas.Series(
                        "R",
                        primarySafetyColor(dark),
                        2.0,
                        false,
                        rPoints
                ));
            }
        }

        Color[] palette = palette(dark);
        int colorIdx = 0;
        for (Map.Entry<Integer, String> entry : knownGroups.entrySet()) {
            int gid = entry.getKey();
            Color color = palette[colorIdx % palette.length];
            colorIdx++;
            if (Boolean.TRUE.equals(groupVisibility.getOrDefault(gid, false))) {
                Double warn = groupWarnings.get(gid);
                if (selectedThresholdsOut != null && warn != null && Double.isFinite(warn) && warn > 0.0) {
                    selectedThresholdsOut.add(warn);
                }
                List<GuiHistoryStore.TimeValuePoint> gPoints = store.getGroupSeries(snapshots, gid);
                if (!gPoints.isEmpty()) {
                    series.add(new ChartCanvas.Series(
                            "G" + gid,
                            color,
                            1.7,
                            false,
                            gPoints
                    ));
                }
            }
        }
        return series;
    }

    private static final Color[] MONO_PALETTE = {
            Color.web("#222222"),
            Color.web("#555555"),
            Color.web("#777777")
    };

    private List<ChartCanvas.Series> buildMonoTrendSeries(
            List<GuiHistoryStore.TimeValuePoint> trendPoints,
            Optional<GuiHistoryStore.LinearRegressionResult> forecastOpt
    ) {
        List<ChartCanvas.Series> series = new ArrayList<>();
        if (!trendPoints.isEmpty()) {
            series.add(new ChartCanvas.Series(
                    "S",
                    Color.web("#000000"),
                    2.0,
                    false,
                    trendPoints
            ));
        }
        forecastOpt.ifPresent(forecast -> series.add(new ChartCanvas.Series(
                "Прогноз S",
                Color.web("#444444"),
                1.8,
                true,
                forecast.forecastPoints()
        )));
        return series;
    }

    private List<ChartCanvas.Series> buildMonoSafetySeries(
            GuiHistoryStore store,
            List<GuiHistoryStore.Snapshot> snapshots,
            Map<Integer, String> knownGroups
    ) {
        List<ChartCanvas.Series> series = new ArrayList<>();
        List<GuiHistoryStore.TimeValuePoint> rPoints = store.getSafetySeries(snapshots);
        if (showOverallR && !rPoints.isEmpty()) {
            series.add(new ChartCanvas.Series(
                    "R",
                    Color.web("#000000"),
                    2.2,
                    false,
                    rPoints
            ));
        }

        int idx = 0;
        for (Map.Entry<Integer, String> entry : knownGroups.entrySet()) {
            int gid = entry.getKey();
            Color color = MONO_PALETTE[idx % MONO_PALETTE.length];
            boolean dashed = (idx % 2 == 1);
            idx++;
            if (Boolean.TRUE.equals(groupVisibility.getOrDefault(gid, false))) {
                List<GuiHistoryStore.TimeValuePoint> gPoints = store.getGroupSeries(snapshots, gid);
                if (!gPoints.isEmpty()) {
                    series.add(new ChartCanvas.Series(
                            "G" + gid,
                            color,
                            1.7,
                            dashed,
                            gPoints
                    ));
                }
            }
        }
        return series;
    }

    /**
     * Снимок графика тренда S в строго чёрно-белой палитре для печати (780x340).
     */
    public BufferedImage snapshotTrendChart() {
        List<ChartCanvas.Series> printSeries = List.of();
        if (currentStore != null) {
            GuiHistoryStore.TimeInterval interval = getSelectedInterval();
            List<GuiHistoryStore.Snapshot> snapshots = currentStore.getFilteredSnapshots(interval);
            List<GuiHistoryStore.TimeValuePoint> trendPoints = currentStore.getTrendSeries(snapshots);
            Optional<GuiHistoryStore.LinearRegressionResult> forecastOpt =
                    currentStore.computeLinearExtrapolation(trendPoints, interval);
            printSeries = buildMonoTrendSeries(trendPoints, forecastOpt);
        }
        return trendChart.renderPrintSnapshot(780, 340, printSeries);
    }

    /**
     * Снимок графика безопасности R/G_k в строго чёрно-белой палитре для печати (780x340).
     */
    public BufferedImage snapshotSafetyChart() {
        List<ChartCanvas.Series> printSeries = List.of();
        if (currentStore != null) {
            List<GuiHistoryStore.Snapshot> snapshots = currentStore.getFilteredSnapshots(getSelectedInterval());
            Map<Integer, String> knownGroups = currentStore.getKnownGroups();
            printSeries = buildMonoSafetySeries(currentStore, snapshots, knownGroups);
        }
        return safetyChart.renderPrintSnapshot(780, 340, printSeries);
    }

    public void clear() {
        groupVisibility.clear();
        renderedGroups = Map.of();
        showOverallR = true;
        rebuildSeriesCheckboxes(Map.of());
        trendChart.setChartData("S, %", 80.0, null, List.of());
        safetyChart.setChartData("отклонение, %", 80.0, null, List.of());
        safetyZoneNoteLabel.setText("Порог внимания: 80% · Авария: 100%");
        sNowLabel.setText("S сейчас: —");
        sForecastLabel.setText("Прогноз: —");
        rNowLabel.setText("R сейчас: —");
        worstGroupLabel.setText("Максимум: —");
    }
}
