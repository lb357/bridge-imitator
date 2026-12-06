package ru.rut_miit.pd.systems.gui.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.dto.InitData;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Меню оператора: общая оценка безопасности R, группировки датчиков и рекомендуемые меры.
 */
public class OperatorPanel extends VBox {
    private static final class ScaleBarPane extends Pane {
        private final Region track = new Region();
        private final Region tick80 = new Region();
        private final Region tick100 = new Region();
        private final Region marker = new Region();
        private final Label normLabel = new Label("Норма <80%");
        private final Label warnLabel = new Label("Внимание");
        private final Label alertLabel = new Label("Авария");
        private Double percentValue = null;

        ScaleBarPane() {
            setMinHeight(34);
            setPrefHeight(34);
            setMaxHeight(34);

            track.setManaged(false);
            track.getStyleClass().add("scale-track");

            tick80.setManaged(false);
            tick80.getStyleClass().add("scale-tick");

            tick100.setManaged(false);
            tick100.getStyleClass().add("scale-tick");

            marker.setManaged(false);
            marker.getStyleClass().add("scale-marker");
            marker.setVisible(false);

            normLabel.setManaged(false);
            normLabel.getStyleClass().addAll("zone-label", "text-normal");

            warnLabel.setManaged(false);
            warnLabel.getStyleClass().addAll("zone-label", "text-warning");

            alertLabel.setManaged(false);
            alertLabel.getStyleClass().addAll("zone-label", "text-alert");

            getChildren().addAll(track, tick80, tick100, marker, normLabel, warnLabel, alertLabel);
        }

        void setPercent(Double percent) {
            this.percentValue = percent;
            requestLayout();
        }

        @Override
        protected void layoutChildren() {
            double w = getWidth();
            double h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            double trackY = 3.0;
            double trackH = 8.0;
            track.resizeRelocate(0, trackY, w, trackH);

            double x80 = w * (80.0 / 120.0);
            double x100 = w * (100.0 / 120.0);
            tick80.resizeRelocate(Math.round(x80), trackY + trackH, 1.0, 4.0);
            tick100.resizeRelocate(Math.round(x100), trackY + trackH, 1.0, 4.0);

            double labelY = trackY + trackH + 6.0;
            double normW = normLabel.prefWidth(-1);
            double normH = normLabel.prefHeight(-1);
            double warnW = warnLabel.prefWidth(-1);
            double warnH = warnLabel.prefHeight(-1);
            double alertW = alertLabel.prefWidth(-1);
            double alertH = alertLabel.prefHeight(-1);

            double alertX = Math.max(0.0, w - alertW);
            double warnCenter = w * (90.0 / 120.0);
            double warnX = Math.max(normW + 6.0, Math.min(alertX - warnW - 6.0, warnCenter - warnW / 2.0));

            normLabel.resizeRelocate(0, labelY, normW, normH);
            warnLabel.resizeRelocate(warnX, labelY, warnW, warnH);
            alertLabel.resizeRelocate(alertX, labelY, alertW, alertH);

            if (percentValue == null || !Double.isFinite(percentValue)) {
                marker.setVisible(false);
                return;
            }
            double clamped = Math.max(0.0, Math.min(120.0, percentValue));
            double ratio = clamped / 120.0;
            double markerW = 5.0;
            double markerH = 14.0;
            double x = Math.max(0.0, Math.min(w - markerW, ratio * w - markerW / 2.0));
            marker.resizeRelocate(x, 0, markerW, markerH);
            marker.setVisible(true);
        }
    }

    private final VBox overallBox = new VBox(8);
    private final Label overallBadge = new Label("НЕТ ДАННЫХ");
    private final Label overallTitle = new Label("НЕТ ДАННЫХ");
    private final Button rToggleBtn = new Button("Подробнее (R) ▸");
    private final VBox rDetailsBox = new VBox(6);
    private final Label rNumericLabel = new Label("R: —");
    private final ScaleBarPane rScaleBar = new ScaleBarPane();
    private final Label overallNoteLabel = new Label("Ожидание данных от СХД.");

    private final Label groupsCountLabel = new Label("0 группировок");
    private final VBox groupsBox = new VBox(8);

    private List<SensorGroup> initGroups = List.of();
    private List<SensorSystem> initSystems = List.of();
    private boolean rExpanded = false;
    private final Set<Integer> expandedGroupIds = new HashSet<>();

    public OperatorPanel() {
        getStyleClass().add("card");
        setSpacing(12);

        buildHeader();
        buildOverallSection();
        buildGroupsSection();
    }

    private void buildHeader() {
        Label title = new Label("Состояние системы");
        title.getStyleClass().add("card-title");
        getChildren().add(title);
    }

    private void buildOverallSection() {
        overallBox.getStyleClass().addAll("overall-box", "status-unknown");

        Label cap = new Label("ОБЩАЯ БЕЗОПАСНОСТЬ");
        cap.getStyleClass().add("section-label");
        Region headSpacer = new Region();
        HBox.setHgrow(headSpacer, Priority.ALWAYS);
        overallBadge.getStyleClass().addAll("badge-pill", "text-unknown");
        HBox topRow = new HBox(8, cap, headSpacer, overallBadge);
        topRow.setAlignment(Pos.CENTER_LEFT);

        overallTitle.getStyleClass().add("status-title-unknown");
        Region mainSpacer = new Region();
        HBox.setHgrow(mainSpacer, Priority.ALWAYS);

        rToggleBtn.getStyleClass().add("disclosure-btn");
        rToggleBtn.setOnAction(e -> {
            rExpanded = !rExpanded;
            syncRDisclosureVisibility();
        });

        HBox mainRow = new HBox(10, overallTitle, mainSpacer, rToggleBtn);
        mainRow.setAlignment(Pos.CENTER_LEFT);

        rNumericLabel.getStyleClass().add("row-title");

        rDetailsBox.getChildren().addAll(rNumericLabel, rScaleBar);
        rDetailsBox.setPadding(new Insets(2, 0, 2, 0));
        syncRDisclosureVisibility();

        overallNoteLabel.getStyleClass().add("muted-text");
        overallNoteLabel.setWrapText(true);

        overallBox.getChildren().addAll(topRow, mainRow, rDetailsBox, overallNoteLabel);
        getChildren().add(overallBox);
    }

    private void syncRDisclosureVisibility() {
        rDetailsBox.setVisible(rExpanded);
        rDetailsBox.setManaged(rExpanded);
        rToggleBtn.setText(rExpanded ? "Скрыть R ▾" : "Подробнее (R) ▸");
    }

    private void buildGroupsSection() {
        Label title = new Label("ГРУППИРОВКИ ДАТЧИКОВ");
        title.getStyleClass().add("section-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        groupsCountLabel.getStyleClass().add("muted-text");
        HBox head = new HBox(8, title, spacer, groupsCountLabel);
        head.setAlignment(Pos.CENTER_LEFT);

        groupsBox.setFillWidth(true);
        showEmptyGroupsPlaceholder();

        ScrollPane scroll = new ScrollPane(groupsBox);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("inner-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        getChildren().addAll(head, scroll);
    }

    public void applyInitData(InitData data) {
        if (data == null) {
            initGroups = List.of();
            initSystems = List.of();
        } else {
            initGroups = data.sensorGroups() != null
                    ? data.sensorGroups().stream().filter(g -> g != null).toList()
                    : List.of();
            initSystems = data.sensorSystems() != null
                    ? data.sensorSystems().stream().filter(s -> s != null).toList()
                    : List.of();
        }
        updateOverall(null, List.of());
        rebuildGroups(List.of(), List.of());
    }

    public void updateData(FullSystemData data) {
        if (data == null) {
            clear();
            return;
        }
        Map<Integer, SensorGroupValue> latestGroups = indexLatestGroups(data.sensorGroupValues());
        updateOverall(data.safetyValue(), List.copyOf(latestGroups.values()));
        rebuildGroups(data.sensorGroupValues(), data.sensorSystemValues());
    }

    private void updateOverall(SafetyValue safety, List<SensorGroupValue> groups) {
        SystemStatus status = safety != null ? safety.getStatus() : null;
        String statusText = GuiFormatters.statusLabel(status);

        overallBox.getStyleClass().setAll("overall-box", GuiFormatters.statusBoxClass(status));
        overallBadge.getStyleClass().setAll("badge-pill", GuiFormatters.statusTextClass(status));
        overallBadge.setText(statusText);

        overallTitle.getStyleClass().setAll(GuiFormatters.statusTitleClass(status));
        overallTitle.setText(statusText);

        if (safety != null) {
            rNumericLabel.setText("Коэффициент безопасности R: " + GuiFormatters.formatPercent(safety.getValue()));
            rScaleBar.setPercent(safety.getValue() * 100.0);

            if (status == SystemStatus.NORMAL) {
                overallNoteLabel.setText("Все группировки в норме.");
            } else if (groups != null && !groups.isEmpty()) {
                SensorGroupValue worst = groups.stream()
                        .filter(g -> g != null && g.getSensorGroup() != null)
                        .max(Comparator.comparingDouble(SensorGroupValue::getValue))
                        .orElse(null);
                if (worst != null) {
                    overallNoteLabel.setText("Критическая группировка: #"
                            + worst.getSensorGroup().getId() + " " + worst.getSensorGroup().getLabel()
                            + " (" + GuiFormatters.formatPercent(worst.getValue()) + ")");
                } else {
                    overallNoteLabel.setText("Превышены пороги безопасности.");
                }
            } else {
                overallNoteLabel.setText("Зафиксировано отклонение от нормы.");
            }
        } else {
            rNumericLabel.setText("R: —");
            rScaleBar.setPercent(null);
            overallNoteLabel.setText("Ожидание данных от СХД.");
        }
    }

    private void rebuildGroups(List<SensorGroupValue> groupValues, List<SensorSystemValue> systemValues) {
        groupsBox.getChildren().clear();

        Map<Integer, SensorGroupValue> groupValById = indexLatestGroups(groupValues);
        Map<Integer, SensorSystemValue> sysValById = indexLatestSystems(systemValues);

        List<SensorGroup> groupsToRender = new ArrayList<>();
        Set<Integer> seenGroupIds = new HashSet<>();
        for (SensorGroup g : initGroups) {
            groupsToRender.add(g);
            seenGroupIds.add(g.getId());
        }
        for (SensorGroupValue gv : groupValById.values()) {
            SensorGroup g = gv.getSensorGroup();
            if (g != null && !seenGroupIds.contains(g.getId())) {
                groupsToRender.add(g);
                seenGroupIds.add(g.getId());
            }
        }

        Set<Integer> groupedSystemIds = new HashSet<>();
        for (SensorGroup g : groupsToRender) {
            if (g.getSensorSystems() != null) {
                for (SensorSystem ss : g.getSensorSystems()) {
                    if (ss != null) {
                        groupedSystemIds.add(ss.getId());
                    }
                }
            }
        }
        List<SensorSystem> orphanSystems = new ArrayList<>();
        Set<Integer> seenOrphanIds = new HashSet<>();
        for (SensorSystem ss : initSystems) {
            if (!groupedSystemIds.contains(ss.getId()) && seenOrphanIds.add(ss.getId())) {
                orphanSystems.add(ss);
            }
        }

        if (groupsToRender.isEmpty() && orphanSystems.isEmpty()) {
            groupsCountLabel.setText("0 группировок");
            showEmptyGroupsPlaceholder();
            return;
        }

        groupsCountLabel.setText(GuiFormatters.pluralize(groupsToRender.size(), "группировка", "группировки", "группировок"));

        for (SensorGroup group : groupsToRender) {
            groupsBox.getChildren().add(createGroupCard(group, groupValById.get(group.getId()), sysValById));
        }

        if (!orphanSystems.isEmpty()) {
            groupsBox.getChildren().add(createOrphanSystemsCard(orphanSystems, sysValById));
        }
    }

    private Map<Integer, SensorGroupValue> indexLatestGroups(List<SensorGroupValue> groupValues) {
        Map<Integer, SensorGroupValue> result = new LinkedHashMap<>();
        if (groupValues != null) {
            for (SensorGroupValue gv : groupValues) {
                if (gv == null || gv.getSensorGroup() == null) {
                    continue;
                }
                int id = gv.getSensorGroup().getId();
                SensorGroupValue prev = result.get(id);
                if (prev == null || isNewerOrTie(gv.getTime(), prev.getTime())) {
                    result.put(id, gv);
                }
            }
        }
        return result;
    }

    private Map<Integer, SensorSystemValue> indexLatestSystems(List<SensorSystemValue> systemValues) {
        Map<Integer, SensorSystemValue> result = new LinkedHashMap<>();
        if (systemValues != null) {
            for (SensorSystemValue ssv : systemValues) {
                if (ssv == null || ssv.getSensorSystem() == null) {
                    continue;
                }
                int id = ssv.getSensorSystem().getId();
                SensorSystemValue prev = result.get(id);
                if (prev == null || isNewerOrTie(ssv.getTime(), prev.getTime())) {
                    result.put(id, ssv);
                }
            }
        }
        return result;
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

    private VBox createGroupCard(SensorGroup group, SensorGroupValue gv, Map<Integer, SensorSystemValue> sysById) {
        SystemStatus status = gv != null ? gv.getStatus() : null;
        int groupId = group.getId();
        boolean expanded = expandedGroupIds.contains(groupId);

        VBox card = new VBox(8);
        card.getStyleClass().add("group-card");

        Rectangle dot = new Rectangle(8, 8);
        dot.getStyleClass().add(GuiFormatters.statusDotClass(status));

        Label idBadge = new Label("#" + groupId);
        idBadge.getStyleClass().add("mono-id");
        idBadge.setMinWidth(Region.USE_PREF_SIZE);

        Label nameLabel = new Label(group.getLabel() != null ? group.getLabel() : "Группа");
        nameLabel.getStyleClass().add("row-title");
        nameLabel.setWrapText(true);
        HBox.setHgrow(nameLabel, Priority.ALWAYS);

        Label statusBadge = new Label(GuiFormatters.statusLabel(status));
        statusBadge.getStyleClass().addAll("badge-pill", GuiFormatters.statusTextClass(status));

        Label chevron = new Label(expanded ? "▾" : "▸");
        chevron.getStyleClass().add("muted-text");
        chevron.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");

        HBox headerRow = new HBox(8, dot, idBadge, nameLabel, statusBadge, chevron);
        headerRow.getStyleClass().add("group-header");
        headerRow.setAlignment(Pos.CENTER_LEFT);
        headerRow.setMaxWidth(Double.MAX_VALUE);
        headerRow.setFocusTraversable(true);

        // Recommended measure box
        String instruction;
        if (status == null) {
            instruction = "Нет данных для расчёта рекомендуемых мер.";
        } else if (group.getInstructions() != null) {
            instruction = group.getInstructions().getOrDefault(status, "Инструкция не задана");
        } else {
            instruction = "Инструкция не задана";
        }
        Label measureCap = new Label("РЕКОМЕНДУЕМЫЕ МЕРЫ");
        measureCap.getStyleClass().add("section-label");
        Label measureText = new Label(instruction);
        measureText.getStyleClass().add("row-title");
        measureText.setWrapText(true);
        VBox measureBox = new VBox(2, measureCap, measureText);
        measureBox.getStyleClass().add("measure-box");
        if (status == SystemStatus.WARNING) {
            measureBox.getStyleClass().add("measure-box-warning");
        } else if (status == SystemStatus.ALERT) {
            measureBox.getStyleClass().add("measure-box-alert");
        } else if (status == null) {
            measureBox.getStyleClass().add("measure-box-unknown");
        }

        // Collapsible details block (r_Gk and member r_i)
        VBox detailsBox = new VBox(6);
        detailsBox.setPadding(new Insets(3, 0, 1, 0));

        String groupCapText = group.getWarningValue() > 0.0
                ? "Состояние группировки (G" + groupId + ") · порог " + GuiFormatters.formatPercent(group.getWarningValue())
                : "Состояние группировки (G" + groupId + ")";
        Label rGroupCap = new Label(groupCapText);
        rGroupCap.getStyleClass().add("muted-text");
        Region rSp = new Region();
        HBox.setHgrow(rSp, Priority.ALWAYS);
        Label rGroupVal = new Label(gv != null ? GuiFormatters.formatPercent(gv.getValue()) : "—");
        rGroupVal.getStyleClass().addAll("row-title", GuiFormatters.statusTextClass(status));
        HBox rGroupRow = new HBox(8, rGroupCap, rSp, rGroupVal);
        rGroupRow.setAlignment(Pos.CENTER_LEFT);

        Region groupBar = createProgressBar(gv != null ? gv.getValue() * 100.0 : null, status);
        detailsBox.getChildren().addAll(rGroupRow, groupBar);

        if (group.getSensorSystems() != null && !group.getSensorSystems().isEmpty()) {
            Label sysHeader = new Label("СИСТЕМЫ ДАТЧИКОВ");
            sysHeader.getStyleClass().add("section-label");
            sysHeader.setPadding(new Insets(3, 0, 0, 0));
            detailsBox.getChildren().add(sysHeader);

            for (SensorSystem ss : group.getSensorSystems()) {
                if (ss == null) {
                    continue;
                }
                detailsBox.getChildren().add(createSystemRow(ss, sysById.get(ss.getId())));
            }
        }

        detailsBox.setVisible(expanded);
        detailsBox.setManaged(expanded);

        Runnable toggleAction = () -> {
            boolean nowExpanded = !expandedGroupIds.contains(groupId);
            if (nowExpanded) {
                expandedGroupIds.add(groupId);
            } else {
                expandedGroupIds.remove(groupId);
            }
            detailsBox.setVisible(nowExpanded);
            detailsBox.setManaged(nowExpanded);
            chevron.setText(nowExpanded ? "▾" : "▸");
        };

        headerRow.setOnMouseClicked(e -> toggleAction.run());
        headerRow.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                toggleAction.run();
                e.consume();
            }
        });

        card.getChildren().addAll(headerRow, measureBox, detailsBox);
        return card;
    }

    private VBox createOrphanSystemsCard(List<SensorSystem> orphanSystems, Map<Integer, SensorSystemValue> sysById) {
        VBox card = new VBox(6);
        card.getStyleClass().add("group-card");

        Label title = new Label("Системы датчиков без группировки");
        title.getStyleClass().add("row-title");
        card.getChildren().add(title);

        for (SensorSystem ss : orphanSystems) {
            card.getChildren().add(createSystemRow(ss, sysById.get(ss.getId())));
        }
        return card;
    }

    private HBox createSystemRow(SensorSystem ss, SensorSystemValue ssv) {
        Label ssId = new Label("#" + ss.getId());
        ssId.getStyleClass().add("mono-id");
        ssId.setMinWidth(Region.USE_PREF_SIZE);

        Label ssName = new Label(ss.getLabel() != null ? ss.getLabel() : "Система");
        ssName.getStyleClass().add("row-sub");
        ssName.setWrapText(true);
        HBox.setHgrow(ssName, Priority.ALWAYS);

        Label ssVal = new Label(ssv != null ? GuiFormatters.formatPercent(ssv.getValue()) : "—");
        ssVal.getStyleClass().add("row-title");

        HBox ssRow = new HBox(8, ssId, ssName, ssVal);
        ssRow.setAlignment(Pos.CENTER_LEFT);
        return ssRow;
    }

    private Region createProgressBar(Double percent, SystemStatus status) {
        Pane track = new Pane();
        track.setMinHeight(6);
        track.setPrefHeight(6);
        track.setMaxHeight(6);
        track.getStyleClass().add("progress-track");

        if (percent == null || !Double.isFinite(percent)) {
            return track;
        }

        String fillClass = "progress-fill-normal";
        if (status == SystemStatus.WARNING) {
            fillClass = "progress-fill-warning";
        } else if (status == SystemStatus.ALERT) {
            fillClass = "progress-fill-alert";
        }

        Region fill = new Region();
        fill.setMinHeight(6);
        fill.setPrefHeight(6);
        fill.setMaxHeight(6);
        fill.getStyleClass().add(fillClass);
        track.getChildren().add(fill);

        double ratio = Math.max(0.02, Math.min(1.0, percent / 120.0));
        fill.prefWidthProperty().bind(track.widthProperty().multiply(ratio));
        return track;
    }

    private void showEmptyGroupsPlaceholder() {
        Label empty = new Label("Нет данных.");
        empty.getStyleClass().add("muted-text");
        empty.setPadding(new Insets(8));
        groupsBox.getChildren().setAll(empty);
    }

    public void clear() {
        initGroups = List.of();
        initSystems = List.of();
        expandedGroupIds.clear();
        updateOverall(null, null);
        groupsCountLabel.setText("0 группировок");
        showEmptyGroupsPlaceholder();
    }
}
