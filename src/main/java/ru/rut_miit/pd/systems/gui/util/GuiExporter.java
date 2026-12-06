package ru.rut_miit.pd.systems.gui.util;

import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.constant.DoubleConstant;
import ru.rut_miit.pd.model.constant.TableConstant;
import ru.rut_miit.pd.model.sensor.Sensor;
import ru.rut_miit.pd.model.sensor.SensorFunctionType;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;
import ru.rut_miit.pd.systems.gui.model.GuiHistoryStore;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Экспорт параметров моста, показаний датчиков и аналитических отчётов в файлы.
 */
public final class GuiExporter {
    static final int MAX_REPORT_HISTORY_ROWS = 10;
    private static final String UTF8_BOM = "\uFEFF";

    static String formatHistoryWindowLabel(int totalCount) {
        int shown = Math.min(totalCount, MAX_REPORT_HISTORY_ROWS);
        return totalCount > MAX_REPORT_HISTORY_ROWS
                ? "последние " + shown + " из " + totalCount
                : "последние " + shown;
    }

    private GuiExporter() {
    }

    public static void exportConstants(Path target, List<Constant<?>> constants) throws IOException {
        String fileName = target.getFileName().toString().toLowerCase();
        if (fileName.endsWith(".csv")) {
            exportConstantsCsv(target, constants);
            return;
        }
        exportConstantsJson(target, constants);
    }

    public static void exportConstantsJson(Path target, List<Constant<?>> constants) throws IOException {
        Map<Integer, Constant<?>> byId = new TreeMap<>();
        if (constants != null) {
            for (Constant<?> c : constants) {
                if (c != null) {
                    byId.put(c.getId(), c);
                }
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        int i = 0;
        for (Constant<?> c : byId.values()) {
            if (i > 0) {
                sb.append(",\n");
            }
            sb.append("  \"").append(c.getId()).append("\": ");
            if (c instanceof DoubleConstant dc) {
                sb.append(formatJsonNumber(dc.getValue()));
            } else if (c instanceof TableConstant tc) {
                Map<Integer, Double> sorted = tc.getValue() != null ? new TreeMap<>(tc.getValue()) : Map.of();
                sb.append("{");
                if (!sorted.isEmpty()) {
                    sb.append("\n");
                    int j = 0;
                    for (Map.Entry<Integer, Double> e : sorted.entrySet()) {
                        if (j > 0) {
                            sb.append(",\n");
                        }
                        sb.append("    \"").append(e.getKey()).append("\": ").append(formatJsonNumber(e.getValue()));
                        j++;
                    }
                    sb.append("\n  ");
                }
                sb.append("}");
            } else {
                sb.append("null");
            }
            i++;
        }
        if (!byId.isEmpty()) {
            sb.append("\n");
        }
        sb.append("}\n");

        writeUtf8(target, sb.toString());
    }

    public static void exportSensors(Path target, List<SensorValue> sensorValues) throws IOException {
        String fileName = target.getFileName().toString().toLowerCase();
        if (fileName.endsWith(".csv")) {
            exportSensorsCsv(target, sensorValues);
            return;
        }
        exportSensorsJson(target, sensorValues);
    }

    public static void exportSensorsJson(Path target, List<SensorValue> sensorValues) throws IOException {
        Map<Integer, Map<Instant, Double>> grouped = new TreeMap<>();
        if (sensorValues != null) {
            for (SensorValue sv : sensorValues) {
                if (sv == null || sv.getSensor() == null || sv.getTime() == null) {
                    continue;
                }
                grouped.computeIfAbsent(sv.getSensor().getId(), k -> new TreeMap<>())
                        .put(sv.getTime(), sv.getValue());
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<Integer, Map<Instant, Double>> sensorEntry : grouped.entrySet()) {
            if (i > 0) {
                sb.append(",\n");
            }
            sb.append("  \"").append(sensorEntry.getKey()).append("\": {");
            Map<Instant, Double> series = sensorEntry.getValue();
            if (!series.isEmpty()) {
                sb.append("\n");
                int j = 0;
                for (Map.Entry<Instant, Double> point : series.entrySet()) {
                    if (j > 0) {
                        sb.append(",\n");
                    }
                    sb.append("    \"").append(point.getKey().toString()).append("\": ")
                            .append(formatJsonNumber(point.getValue()));
                    j++;
                }
                sb.append("\n  ");
            }
            sb.append("}");
            i++;
        }
        if (!grouped.isEmpty()) {
            sb.append("\n");
        }
        sb.append("}\n");

        writeUtf8(target, sb.toString());
    }

    private static String formatJsonNumber(Double val) {
        if (val == null || !Double.isFinite(val)) {
            return "null";
        }
        double clean = (val == 0.0) ? 0.0 : val;
        return Double.toString(clean);
    }

    public static void exportConstantsCsv(Path target, List<Constant<?>> constants) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("ID;Название;Тип;Значение;Ед. изм.");

        if (constants != null) {
            for (Constant<?> c : constants) {
                if (c == null) {
                    continue;
                }
                String type;
                String valueStr;
                if (c instanceof DoubleConstant dc) {
                    type = "Числовая";
                    valueStr = dc.getValue() != null ? GuiFormatters.formatDouble(dc.getValue()) : "";
                } else if (c instanceof TableConstant tc) {
                    type = "Табличная";
                    valueStr = formatTableValue(tc.getValue());
                } else {
                    type = "Другая";
                    valueStr = String.valueOf(c.getValue());
                }

                lines.add(String.join(";",
                        String.valueOf(c.getId()),
                        csvCell(c.getLabel()),
                        csvCell(type),
                        csvCell(valueStr),
                        csvCell(c.getUnit())
                ));
            }
        }

        writeUtf8(target, UTF8_BOM + String.join(System.lineSeparator(), lines));
    }

    public static void exportSensorsCsv(Path target, List<SensorValue> sensorValues) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Метка времени;ID;Датчик;Функциональный тип;Значение;Ед. изм.;Обработано");

        if (sensorValues != null) {
            for (SensorValue sv : sensorValues) {
                if (sv == null) {
                    continue;
                }
                Sensor sensor = sv.getSensor();
                String idStr = sensor != null ? String.valueOf(sensor.getId()) : "";
                String labelStr = sensor != null ? sensor.getLabel() : "";
                SensorFunctionType func = sensor != null ? sensor.getSensorFunctionType() : null;
                String typeStr = func != null ? func.getDescription() : "";
                String unitStr = func != null ? func.getUnit() : "";

                lines.add(String.join(";",
                        csvCell(GuiFormatters.formatDateTime(sv.getTime())),
                        idStr,
                        csvCell(labelStr),
                        csvCell(typeStr),
                        csvCell(GuiFormatters.formatDouble(sv.getValue())),
                        csvCell(unitStr),
                        sv.isProcessed() ? "Да" : "Нет"
                ));
            }
        }

        writeUtf8(target, UTF8_BOM + String.join(System.lineSeparator(), lines));
    }

    public static void exportAnalyticalReport(
            Path target,
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> filteredHistory,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast
    ) throws IOException {
        exportAnalyticalReport(target, latest, filteredHistory, interval, trendForecast, null, null);
    }

    public static void exportAnalyticalReport(
            Path target,
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> filteredHistory,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast,
            BufferedImage trendChartImage,
            BufferedImage safetyChartImage
    ) throws IOException {
        String fileName = target.getFileName().toString().toLowerCase();
        if (fileName.endsWith(".docx")) {
            DocxReportWriter.write(
                    target, latest, filteredHistory, interval, trendForecast,
                    trendChartImage, safetyChartImage
            );
            return;
        }
        if (fileName.endsWith(".pdf")) {
            PdfReportWriter.write(
                    target, latest, filteredHistory, interval, trendForecast,
                    trendChartImage, safetyChartImage
            );
            return;
        }
        if (fileName.endsWith(".csv")) {
            exportReportCsv(target, filteredHistory);
            return;
        }
        exportReportText(target, latest, filteredHistory, interval, trendForecast);
    }

    private static void exportReportCsv(Path target, List<GuiHistoryStore.Snapshot> history) throws IOException {
        Map<Integer, String> groupCols = new LinkedHashMap<>();
        for (GuiHistoryStore.Snapshot snap : history) {
            for (GuiHistoryStore.GroupPoint gp : snap.groups().values()) {
                groupCols.putIfAbsent(gp.id(), gp.label());
            }
        }

        List<String> headers = new ArrayList<>(List.of("Время", "R (%)", "Статус R", "S (%)"));
        for (Map.Entry<Integer, String> e : groupCols.entrySet()) {
            headers.add(csvCell("G" + e.getKey() + " " + e.getValue() + " (%)"));
        }

        List<String> lines = new ArrayList<>();
        lines.add(String.join(";", headers));

        for (GuiHistoryStore.Snapshot snap : history) {
            List<String> row = new ArrayList<>();
            row.add(csvCell(GuiFormatters.formatDateTime(snap.time())));
            row.add(snap.safetyPercent() != null ? csvCell(GuiFormatters.formatDouble(snap.safetyPercent())) : "");
            row.add(csvCell(GuiFormatters.statusLabel(snap.safetyStatus())));
            row.add(snap.trendPercent() != null ? csvCell(GuiFormatters.formatDouble(snap.trendPercent())) : "");
            for (Integer gid : groupCols.keySet()) {
                GuiHistoryStore.GroupPoint gp = snap.groups().get(gid);
                row.add(gp != null ? csvCell(GuiFormatters.formatDouble(gp.percent())) : "");
            }
            lines.add(String.join(";", row));
        }

        writeUtf8(target, UTF8_BOM + String.join(System.lineSeparator(), lines));
    }

    private static void exportReportText(
            Path target,
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> history,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast
    ) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("АНАЛИТИЧЕСКИЙ ОТЧЁТ СИСТЕМЫ МОНИТОРИНГА МОСТА").append(System.lineSeparator());
        sb.append("=".repeat(64)).append(System.lineSeparator());
        sb.append("Сформирован: ").append(GuiFormatters.formatDateTime(Instant.now())).append(System.lineSeparator());
        sb.append("Интервал анализа: ").append(interval != null ? interval.getLabel() : "Всё время").append(System.lineSeparator());
        sb.append("Точек в интервале: ").append(history.size()).append(System.lineSeparator());
        sb.append(System.lineSeparator());

        if (latest != null) {
            SafetyValue safety = latest.safetyValue();
            sb.append("1. ТЕКУЩАЯ ОБЩАЯ ОЦЕНКА БЕЗОПАСНОСТИ").append(System.lineSeparator());
            if (safety != null) {
                sb.append("   Статус: ").append(GuiFormatters.statusLabel(safety.getStatus())).append(System.lineSeparator());
                sb.append("   R = ").append(GuiFormatters.formatPercent(safety.getValue())).append(System.lineSeparator());
                sb.append("   Время расчёта: ").append(GuiFormatters.formatDateTime(safety.getTime())).append(System.lineSeparator());
            } else {
                sb.append("   Нет данных общей оценки безопасности.").append(System.lineSeparator());
            }
            sb.append(System.lineSeparator());

            Map<Integer, SensorSystemValue> sysById = indexSystemsById(latest);
            Map<Integer, SensorGroupValue> grpById = indexGroupsById(latest);

            sb.append("2. СОСТОЯНИЕ ПО ГРУППИРОВКАМ ДАТЧИКОВ").append(System.lineSeparator());
            if (!grpById.isEmpty()) {
                for (SensorGroupValue gv : grpById.values()) {
                    if (gv == null || gv.getSensorGroup() == null) {
                        continue;
                    }
                    SensorGroup group = gv.getSensorGroup();
                    SystemStatus gStatus = gv.getStatus();
                    String instruction = resolveInstruction(group, gStatus);

                    sb.append("   - ").append(GuiFormatters.formatIdLabel(group.getId(), group.getLabel()))
                            .append(": ").append(GuiFormatters.statusLabel(gStatus))
                            .append(" (r_G = ").append(GuiFormatters.formatPercent(gv.getValue()));
                    if (group.getWarningValue() > 0.0) {
                        sb.append(", порог внимания: ").append(GuiFormatters.formatPercent(group.getWarningValue()));
                    }
                    sb.append(")").append(System.lineSeparator());
                    sb.append("     Рекомендуемая мера: ").append(instruction).append(System.lineSeparator());

                    if (group.getSensorSystems() != null) {
                        for (SensorSystem ss : group.getSensorSystems()) {
                            if (ss == null) {
                                continue;
                            }
                            SensorSystemValue ssv = sysById.get(ss.getId());
                            String valText = ssv != null ? GuiFormatters.formatPercent(ssv.getValue()) : "—";
                            sb.append("       * ").append(GuiFormatters.formatIdLabel(ss.getId(), ss.getLabel()))
                                    .append(": r_i = ").append(valText).append(System.lineSeparator());
                        }
                    }
                }
            } else {
                sb.append("   Нет данных по группировкам.").append(System.lineSeparator());
            }
            sb.append(System.lineSeparator());

            TrendValue trend = latest.trendValue();
            sb.append("3. ИНДИКАТОР ТРЕНДА S И ПРОГНОЗ").append(System.lineSeparator());
            sb.append("   Текущий S: ").append(trend != null ? GuiFormatters.formatPercent(trend.getValue()) : "—")
                    .append(System.lineSeparator());
            if (trendForecast.isPresent()) {
                GuiHistoryStore.LinearRegressionResult forecast = trendForecast.get();
                sb.append("   Линейная экстраполяция к ")
                        .append(GuiFormatters.formatDateTime(forecast.forecastEndTime()))
                        .append(": ")
                        .append(GuiFormatters.formatPercentValue(forecast.forecastEndValue()))
                        .append(System.lineSeparator());
                Optional<Instant> eta100 = computeEtaTo100(trend, forecast);
                if (eta100.isPresent()) {
                    sb.append("   Ориентировочное достижение 100%: ")
                            .append(GuiFormatters.formatDateTime(eta100.get()))
                            .append(System.lineSeparator());
                }
            } else {
                sb.append("   Прогноз: недостаточно точек для линейной экстраполяции.")
                        .append(System.lineSeparator());
            }
            sb.append(System.lineSeparator());
        }

        if (!history.isEmpty()) {
            IntervalStats stats = computeIntervalStats(history);

            sb.append("4. СТАТИСТИКА ЗА ИНТЕРВАЛ").append(System.lineSeparator());
            if (stats.rStats() != null) {
                sb.append("   R (мин / средн / макс): ")
                        .append(stats.rStats().formattedSummary())
                        .append(System.lineSeparator());
            }
            if (stats.sStats() != null) {
                sb.append("   S (мин / средн / макс): ")
                        .append(stats.sStats().formattedSummary())
                        .append(System.lineSeparator());
            }
            for (GroupIntervalStat gs : stats.groupStats()) {
                sb.append("   ").append(gs.label())
                        .append(" мин / средн / макс: ")
                        .append(gs.stats().formattedSummary())
                        .append(System.lineSeparator());
            }
            sb.append(System.lineSeparator());

            sb.append("5. ХРОНОЛОГИЯ СНИМКОВ (")
                    .append(formatHistoryWindowLabel(history.size()).toUpperCase())
                    .append(")").append(System.lineSeparator());
            int start = Math.max(0, history.size() - MAX_REPORT_HISTORY_ROWS);
            for (int i = start; i < history.size(); i++) {
                GuiHistoryStore.Snapshot snap = history.get(i);
                sb.append("   ").append(GuiFormatters.formatDateTime(snap.time()))
                        .append(" | R=").append(snap.safetyPercent() != null ? GuiFormatters.formatPercentValue(snap.safetyPercent()) : "—")
                        .append(" (").append(GuiFormatters.statusLabel(snap.safetyStatus())).append(")")
                        .append(" | S=").append(snap.trendPercent() != null ? GuiFormatters.formatPercentValue(snap.trendPercent()) : "—");
                for (GuiHistoryStore.GroupPoint gp : snap.groups().values()) {
                    sb.append(" | G").append(gp.id()).append("=").append(GuiFormatters.formatPercentValue(gp.percent()));
                }
                sb.append(System.lineSeparator());
            }
        }

        writeUtf8(target, sb.toString());
    }

    record MetricStats(double min, double avg, double max) {
        String formattedSummary() {
            return GuiFormatters.formatPercentValue(min) + " / "
                    + GuiFormatters.formatPercentValue(avg) + " / "
                    + GuiFormatters.formatPercentValue(max);
        }
    }

    record GroupIntervalStat(int id, String label, MetricStats stats) {
    }

    record IntervalStats(MetricStats rStats, MetricStats sStats, List<GroupIntervalStat> groupStats) {
    }

    static IntervalStats computeIntervalStats(List<GuiHistoryStore.Snapshot> history) {
        double minR = Double.POSITIVE_INFINITY;
        double maxR = Double.NEGATIVE_INFINITY;
        double sumR = 0.0;
        int countR = 0;

        double minS = Double.POSITIVE_INFINITY;
        double maxS = Double.NEGATIVE_INFINITY;
        double sumS = 0.0;
        int countS = 0;

        Map<Integer, String> groupLabels = new LinkedHashMap<>();
        Map<Integer, double[]> groupAgg = new LinkedHashMap<>();

        if (history != null) {
            for (GuiHistoryStore.Snapshot snap : history) {
                if (snap.safetyPercent() != null) {
                    double v = snap.safetyPercent();
                    minR = Math.min(minR, v);
                    maxR = Math.max(maxR, v);
                    sumR += v;
                    countR++;
                }
                if (snap.trendPercent() != null) {
                    double s = snap.trendPercent();
                    minS = Math.min(minS, s);
                    maxS = Math.max(maxS, s);
                    sumS += s;
                    countS++;
                }
                for (GuiHistoryStore.GroupPoint gp : snap.groups().values()) {
                    groupLabels.put(gp.id(), gp.label());
                    double[] agg = groupAgg.computeIfAbsent(gp.id(),
                            k -> new double[]{Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0, 0.0});
                    agg[0] = Math.min(agg[0], gp.percent());
                    agg[1] = Math.max(agg[1], gp.percent());
                    agg[2] += gp.percent();
                    agg[3] += 1.0;
                }
            }
        }

        MetricStats rStats = countR > 0 ? new MetricStats(minR, sumR / countR, maxR) : null;
        MetricStats sStats = countS > 0 ? new MetricStats(minS, sumS / countS, maxS) : null;
        List<GroupIntervalStat> groups = new ArrayList<>();
        for (Map.Entry<Integer, double[]> e : groupAgg.entrySet()) {
            double[] agg = e.getValue();
            if (agg[3] > 0) {
                groups.add(new GroupIntervalStat(
                        e.getKey(),
                        "G" + e.getKey() + " — " + (groupLabels.get(e.getKey()) != null ? groupLabels.get(e.getKey()) : ""),
                        new MetricStats(agg[0], agg[2] / agg[3], agg[1])
                ));
            }
        }
        return new IntervalStats(rStats, sStats, groups);
    }

    static Map<Integer, SensorSystemValue> indexSystemsById(FullSystemData latest) {
        Map<Integer, SensorSystemValue> sysById = new LinkedHashMap<>();
        if (latest != null && latest.sensorSystemValues() != null) {
            for (SensorSystemValue ssv : latest.sensorSystemValues()) {
                if (ssv != null && ssv.getSensorSystem() != null) {
                    int id = ssv.getSensorSystem().getId();
                    SensorSystemValue prev = sysById.get(id);
                    if (prev == null || isNewerOrTie(ssv.getTime(), prev.getTime())) {
                        sysById.put(id, ssv);
                    }
                }
            }
        }
        return sysById;
    }

    static Map<Integer, SensorGroupValue> indexGroupsById(FullSystemData latest) {
        Map<Integer, SensorGroupValue> grpById = new LinkedHashMap<>();
        if (latest != null && latest.sensorGroupValues() != null) {
            for (SensorGroupValue gv : latest.sensorGroupValues()) {
                if (gv != null && gv.getSensorGroup() != null) {
                    int id = gv.getSensorGroup().getId();
                    SensorGroupValue prev = grpById.get(id);
                    if (prev == null || isNewerOrTie(gv.getTime(), prev.getTime())) {
                        grpById.put(id, gv);
                    }
                }
            }
        }
        return grpById;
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

    static String resolveInstruction(SensorGroup group, SystemStatus status) {
        if (group == null || group.getInstructions() == null || status == null) {
            return "Инструкция не задана";
        }
        return group.getInstructions().getOrDefault(status, "Инструкция не задана");
    }

    static Optional<Instant> computeEtaTo100(
            TrendValue trend,
            GuiHistoryStore.LinearRegressionResult forecast
    ) {
        if (trend == null || trend.getTime() == null || forecast == null || forecast.slopePerSecond() <= 1e-9) {
            return Optional.empty();
        }
        double currentSPercent = trend.getValue() * 100.0;
        if (currentSPercent >= 100.0) {
            return Optional.empty();
        }
        long secondsTo100 = Math.round((100.0 - currentSPercent) / forecast.slopePerSecond());
        if (secondsTo100 <= 0 || secondsTo100 > 3650L * 86400L) {
            return Optional.empty();
        }
        return Optional.of(trend.getTime().plusSeconds(secondsTo100));
    }

    static String buildConclusionText(
            FullSystemData latest,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast
    ) {
        if (latest == null || latest.safetyValue() == null) {
            return "На момент формирования отчёта расчётные данные о состоянии сооружения отсутствуют.";
        }
        SafetyValue safety = latest.safetyValue();
        StringBuilder sb = new StringBuilder();
        sb.append("На момент формирования отчёта общее состояние сооружения оценивается как «")
                .append(GuiFormatters.statusLabel(safety.getStatus()))
                .append("» при значении главного индикатора безопасности R = ")
                .append(GuiFormatters.formatPercent(safety.getValue()))
                .append(" (порог «Внимание» — 80,0 %, порог «Авария» — 100,0 %).");

        SensorGroupValue worstGroup = null;
        for (SensorGroupValue gv : indexGroupsById(latest).values()) {
            if (worstGroup == null || gv.getValue() > worstGroup.getValue()) {
                worstGroup = gv;
            }
        }
        if (worstGroup != null) {
            SensorGroup g = worstGroup.getSensorGroup();
            sb.append(" Наибольшая нагрузка зафиксирована по группировке «")
                    .append(GuiFormatters.formatIdLabel(g.getId(), g.getLabel()))
                    .append("»: коэффициент ")
                    .append(GuiFormatters.formatPercent(worstGroup.getValue()))
                    .append(" (оценка «")
                    .append(GuiFormatters.statusLabel(worstGroup.getStatus()))
                    .append("»). Рекомендуемая мера: ")
                    .append(resolveInstruction(g, worstGroup.getStatus()))
                    .append(".");
        }

        TrendValue trend = latest.trendValue();
        if (trendForecast != null && trendForecast.isPresent()) {
            GuiHistoryStore.LinearRegressionResult forecast = trendForecast.get();
            sb.append(" По результатам линейной экстраполяции индикатора тренда S к ")
                    .append(GuiFormatters.formatDateTime(forecast.forecastEndTime()))
                    .append(" прогнозируется значение ")
                    .append(GuiFormatters.formatPercentValue(forecast.forecastEndValue()))
                    .append(".");
            Optional<Instant> eta100 = computeEtaTo100(trend, forecast);
            if (eta100.isPresent()) {
                sb.append(" При сохранении текущей динамики ориентировочный срок достижения критического уровня 100,0 % — ")
                        .append(GuiFormatters.formatDateTime(eta100.get()))
                        .append(".");
            }
        }
        return sb.toString();
    }

    private static String formatTableValue(Map<Integer, Double> table) {
        if (table == null || table.isEmpty()) {
            return "";
        }
        Map<Integer, Double> sorted = new TreeMap<>(table);
        List<String> parts = new ArrayList<>();
        for (Map.Entry<Integer, Double> entry : sorted.entrySet()) {
            parts.add(entry.getKey() + "=" + GuiFormatters.formatDouble(entry.getValue()));
        }
        return String.join("; ", parts);
    }

    private static String csvCell(String raw) {
        String safe = raw == null ? "" : raw;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static void writeUtf8(Path target, String content) throws IOException {
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }
}
