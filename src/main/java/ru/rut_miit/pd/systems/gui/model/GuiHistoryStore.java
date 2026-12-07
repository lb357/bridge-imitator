package ru.rut_miit.pd.systems.gui.model;

import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.dto.InitData;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Локальное хранилище временных рядов ГПИ для графиков и аналитических отчётов.
 * Наполняется по событиям DssUpdatedEvent и очищается при GuiResetEvent.
 */
public class GuiHistoryStore {
    private static final int MAX_HISTORY_POINTS = 5000;

    public enum TimeInterval {
        ALL("Всё время", null),
        MINUTES_5("5 минут", Duration.ofMinutes(5)),
        HOUR_1("1 час", Duration.ofHours(1)),
        HOURS_24("24 часа", Duration.ofHours(24)),
        DAYS_7("7 дней", Duration.ofDays(7)),
        DAYS_30("30 дней", Duration.ofDays(30));

        private final String label;
        private final Duration duration;

        TimeInterval(String label, Duration duration) {
            this.label = label;
            this.duration = duration;
        }

        public String getLabel() {
            return label;
        }

        public Duration getDuration() {
            return duration;
        }

        public Duration getForecastHorizon() {
            if (duration == null) {
                return Duration.ofDays(7);
            }
            long horizonMillis = Math.max(1000L, Math.round(duration.toMillis() * 0.25));
            return Duration.ofMillis(horizonMillis);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record GroupPoint(int id, String label, double percent, double warningPercent, SystemStatus status) {
    }

    public record Snapshot(
            Instant time,
            Double safetyPercent,
            SystemStatus safetyStatus,
            Double trendPercent,
            Map<Integer, GroupPoint> groups
    ) {
    }

    public record TimeValuePoint(Instant time, double value) {
    }

    public record LinearRegressionResult(
            double slopePerSecond,
            Instant forecastEndTime,
            double forecastEndValue,
            List<TimeValuePoint> forecastPoints,
            Duration horizon
    ) {
    }

    private final TreeMap<Instant, Snapshot> history = new TreeMap<>();
    private final Map<Integer, String> knownGroups = new LinkedHashMap<>();
    private final Map<Integer, Double> groupWarningPercents = new LinkedHashMap<>();
    private InitData initData;
    private FullSystemData latestData;
    private Instant lastUpdatedAt;

    public void applyInitData(InitData data) {
        this.initData = data;
        if (data == null || data.sensorGroups() == null) {
            return;
        }
        for (SensorGroup group : data.sensorGroups()) {
            if (group == null) {
                continue;
            }
            String label = group.getLabel() != null ? group.getLabel() : ("Группа " + group.getId());
            double warningPercent = group.getWarningValue() * 100.0;
            knownGroups.put(group.getId(), label);
            groupWarningPercents.put(group.getId(), warningPercent);
        }
    }

    public void recordUpdate(FullSystemData data) {
        if (data == null) {
            return;
        }
        this.latestData = data;
        this.lastUpdatedAt = Instant.now();

        Instant timestamp = extractTimestamp(data);
        SafetyValue safety = data.safetyValue();
        TrendValue trend = data.trendValue();
        List<SensorGroupValue> groupValues = data.sensorGroupValues();

        boolean hasAnalyticsData = safety != null
                || trend != null
                || (groupValues != null && !groupValues.isEmpty());
        if (!hasAnalyticsData) {
            return;
        }
        if (timestamp == null) {
            timestamp = Instant.now();
        }

        Map<Integer, SensorGroupValue> latestGroupValues = new LinkedHashMap<>();
        if (groupValues != null) {
            for (SensorGroupValue gv : groupValues) {
                if (gv == null || gv.getSensorGroup() == null) {
                    continue;
                }
                int gid = gv.getSensorGroup().getId();
                SensorGroupValue prev = latestGroupValues.get(gid);
                if (isNewerOrTie(gv.getTime(), prev != null ? prev.getTime() : null, prev == null)) {
                    latestGroupValues.put(gid, gv);
                }
            }
        }

        Map<Integer, GroupPoint> groupMap = new LinkedHashMap<>();
        for (SensorGroupValue gv : latestGroupValues.values()) {
            SensorGroup group = gv.getSensorGroup();
            String label = group.getLabel() != null ? group.getLabel() : ("Группа " + group.getId());
            double warningPercent = group.getWarningValue() * 100.0;
            knownGroups.put(group.getId(), label);
            groupWarningPercents.put(group.getId(), warningPercent);
            groupMap.put(
                    group.getId(),
                    new GroupPoint(group.getId(), label, gv.getValue() * 100.0, warningPercent, gv.getStatus())
            );
        }

        Double safetyPercent = safety != null ? safety.getValue() * 100.0 : null;
        SystemStatus safetyStatus = safety != null ? safety.getStatus() : null;
        Double trendPercent = trend != null ? trend.getValue() * 100.0 : null;

        Snapshot snapshot = new Snapshot(
                timestamp,
                safetyPercent,
                safetyStatus,
                trendPercent,
                Collections.unmodifiableMap(groupMap)
        );
        history.put(timestamp, snapshot);
        while (history.size() > MAX_HISTORY_POINTS) {
            history.remove(history.firstKey());
        }
    }

    private Instant extractTimestamp(FullSystemData data) {
        if (data.safetyValue() != null && data.safetyValue().getTime() != null) {
            return data.safetyValue().getTime();
        }
        if (data.trendValue() != null && data.trendValue().getTime() != null) {
            return data.trendValue().getTime();
        }
        if (data.sensorGroupValues() != null) {
            Instant latest = null;
            for (SensorGroupValue gv : data.sensorGroupValues()) {
                if (gv != null && gv.getTime() != null) {
                    if (latest == null || gv.getTime().isAfter(latest)) {
                        latest = gv.getTime();
                    }
                }
            }
            if (latest != null) {
                return latest;
            }
        }
        return null;
    }

    private static boolean isNewerOrTie(Instant candidate, Instant current, boolean noCurrent) {
        if (noCurrent) {
            return true;
        }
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

    public void clear() {
        history.clear();
        knownGroups.clear();
        groupWarningPercents.clear();
        initData = null;
        latestData = null;
        lastUpdatedAt = null;
    }

    public InitData getInitData() {
        return initData;
    }

    public FullSystemData getLatestData() {
        return latestData;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public Map<Integer, String> getKnownGroups() {
        return Collections.unmodifiableMap(knownGroups);
    }

    public Map<Integer, Double> getGroupWarningPercents() {
        return Collections.unmodifiableMap(groupWarningPercents);
    }

    /**
     * Фильтрует историю относительно последней зафиксированной точки в истории,
     * чтобы исторические данные постобработки корректно отображались в любом интервале.
     */
    public List<Snapshot> getFilteredSnapshots(TimeInterval interval) {
        if (history.isEmpty()) {
            return List.of();
        }
        if (interval == null || interval.getDuration() == null) {
            return List.copyOf(history.values());
        }
        Instant latestTime = history.lastKey();
        Instant cutoff = latestTime.minus(interval.getDuration());
        return List.copyOf(history.tailMap(cutoff, true).values());
    }

    public List<TimeValuePoint> getTrendSeries(List<Snapshot> snapshots) {
        List<TimeValuePoint> result = new ArrayList<>();
        for (Snapshot s : snapshots) {
            if (s.trendPercent() != null && Double.isFinite(s.trendPercent())) {
                result.add(new TimeValuePoint(s.time(), s.trendPercent()));
            }
        }
        return result;
    }

    public List<TimeValuePoint> getSafetySeries(List<Snapshot> snapshots) {
        List<TimeValuePoint> result = new ArrayList<>();
        for (Snapshot s : snapshots) {
            if (s.safetyPercent() != null && Double.isFinite(s.safetyPercent())) {
                result.add(new TimeValuePoint(s.time(), s.safetyPercent()));
            }
        }
        return result;
    }

    public List<TimeValuePoint> getGroupSeries(List<Snapshot> snapshots, int groupId) {
        List<TimeValuePoint> result = new ArrayList<>();
        for (Snapshot s : snapshots) {
            GroupPoint gp = s.groups().get(groupId);
            if (gp != null && Double.isFinite(gp.percent())) {
                result.add(new TimeValuePoint(s.time(), gp.percent()));
            }
        }
        return result;
    }

    /**
     * Взвешенная линейная регрессия (с экспоненциальным приоритетом недавних точек)
     * по точкам тренда S и построение непрерывного прогноза от текущего значения.
     */
    public Optional<LinearRegressionResult> computeLinearExtrapolation(List<TimeValuePoint> points) {
        return computeLinearExtrapolation(points, TimeInterval.ALL);
    }

    /**
     * Взвешенная линейная регрессия (с экспоненциальным приоритетом недавних точек)
     * по точкам тренда S и построение непрерывного прогноза на горизонт, зависящий от интервала.
     */
    public Optional<LinearRegressionResult> computeLinearExtrapolation(
            List<TimeValuePoint> points,
            TimeInterval interval
    ) {
        if (points == null || points.size() < 2) {
            return Optional.empty();
        }

        Instant t0 = points.getFirst().time();
        Instant lastTime = points.getLast().time();
        long spanMillis = Duration.between(t0, lastTime).toMillis();
        if (spanMillis <= 0L) {
            return Optional.empty();
        }
        double spanSeconds = spanMillis / 1000.0;

        int n = points.size();
        double[] xs = new double[n];
        double[] ys = new double[n];
        double[] ws = new double[n];
        double weightSum = 0.0;
        double weightedSumX = 0.0;
        double weightedSumY = 0.0;
        final double decayLambda = 2.0;

        for (int i = 0; i < n; i++) {
            TimeValuePoint p = points.get(i);
            xs[i] = Duration.between(t0, p.time()).toMillis() / 1000.0;
            ys[i] = p.value();
            double ageFraction = Math.max(0.0, (spanSeconds - xs[i]) / spanSeconds);
            ws[i] = Math.exp(-decayLambda * ageFraction);
            weightSum += ws[i];
            weightedSumX += ws[i] * xs[i];
            weightedSumY += ws[i] * ys[i];
        }

        if (weightSum <= 0.0) {
            return Optional.empty();
        }

        double meanX = weightedSumX / weightSum;
        double meanY = weightedSumY / weightSum;
        double sxx = 0.0;
        double sxy = 0.0;
        for (int i = 0; i < n; i++) {
            double dx = xs[i] - meanX;
            sxx += ws[i] * dx * dx;
            sxy += ws[i] * dx * (ys[i] - meanY);
        }
        if (sxx <= 1e-9) {
            return Optional.empty();
        }

        double slope = sxy / sxx;
        double yLast = Math.max(0.0, ys[n - 1]);

        TimeInterval effectiveInterval = interval != null ? interval : TimeInterval.ALL;
        Duration horizon = effectiveInterval.getForecastHorizon();
        long horizonMillis = Math.max(1000L, horizon.toMillis());
        double horizonSeconds = horizonMillis / 1000.0;
        Instant endTime = lastTime.plusMillis(horizonMillis);
        double rawEndValue = yLast + slope * horizonSeconds;
        double endValue = Math.max(0.0, rawEndValue);

        List<TimeValuePoint> forecast = new ArrayList<>();
        forecast.add(new TimeValuePoint(lastTime, yLast));
        if (slope < -1e-12 && yLast > 0.0 && rawEndValue < 0.0) {
            long zeroMillis = Math.round((-yLast / slope) * 1000.0);
            if (zeroMillis > 0L && zeroMillis < horizonMillis) {
                forecast.add(new TimeValuePoint(lastTime.plusMillis(zeroMillis), 0.0));
            }
        }
        forecast.add(new TimeValuePoint(endTime, endValue));

        return Optional.of(new LinearRegressionResult(slope, endTime, endValue, List.copyOf(forecast), horizon));
    }
}
