package ru.rut_miit.pd.systems.gui.util;

import javafx.scene.paint.Color;
import ru.rut_miit.pd.model.SystemStatus;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Утилиты форматирования и парсинга значений для ГПИ на русском языке.
 */
public final class GuiFormatters {
    public static final Locale RU_LOCALE = Locale.forLanguageTag("ru-RU");

    private static final DateTimeFormatter CLOCK_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter LOCAL_DATETIME_SECONDS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter LOCAL_DATETIME_MINUTES =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter AXIS_SEC_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter AXIS_MIN_FMT =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter AXIS_DAY_TIME_FMT =
            DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter AXIS_DAY_FMT =
            DateTimeFormatter.ofPattern("dd.MM").withZone(ZoneId.systemDefault());

    public static final Color COLOR_INK = Color.web("#1f1e1b");
    public static final Color COLOR_NORMAL = Color.web("#1f6b43");
    public static final Color COLOR_WARNING = Color.web("#8a5a00");
    public static final Color COLOR_ALERT = Color.web("#a62e24");
    public static final Color COLOR_UNKNOWN = Color.web("#9b968e");

    private GuiFormatters() {
    }

    /**
     * Форматирует коэффициент в долях единицы как проценты (умножение на 100).
     */
    public static String formatPercent(double fraction) {
        if (!Double.isFinite(fraction)) {
            return "—";
        }
        return formatPercentValue(fraction * 100.0);
    }

    /**
     * Форматирует значение, уже переведённое в проценты.
     */
    public static String formatPercentValue(double percent) {
        if (!Double.isFinite(percent)) {
            return "—";
        }
        return String.format(RU_LOCALE, "%.1f %%", percent);
    }

    /**
     * Компактно форматирует вещественное число (до 4 знаков после запятой).
     */
    public static String formatDouble(double value) {
        if (!Double.isFinite(value)) {
            return "—";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(RU_LOCALE);
        DecimalFormat df = new DecimalFormat("0.####", symbols);
        return df.format(value);
    }

    /**
     * Форматирует число для редактируемых полей ввода (с точкой для однозначности).
     */
    public static String formatInputDouble(double value) {
        if (!Double.isFinite(value)) {
            return "";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        DecimalFormat df = new DecimalFormat("0.######", symbols);
        return df.format(value);
    }

    /**
     * Парсит вещественное число, допуская запятую и точку.
     */
    public static OptionalDouble parseDouble(String raw) {
        if (raw == null) {
            return OptionalDouble.empty();
        }
        String normalized = raw.trim().replace(',', '.');
        if (normalized.isEmpty()) {
            return OptionalDouble.empty();
        }
        try {
            double parsed = Double.parseDouble(normalized);
            return Double.isFinite(parsed) ? OptionalDouble.of(parsed) : OptionalDouble.empty();
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
    }

    public static String formatClock(Instant instant) {
        return instant != null ? CLOCK_FMT.format(instant) : "—";
    }

    public static String formatDateTime(Instant instant) {
        return instant != null ? DATETIME_FMT.format(instant) : "—";
    }

    public static Optional<Instant> parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        try {
            return Optional.of(Instant.parse(trimmed));
        } catch (DateTimeParseException ignored) {
            // Try local date-time formats below
        }
        for (DateTimeFormatter formatter : new DateTimeFormatter[]{LOCAL_DATETIME_SECONDS, LOCAL_DATETIME_MINUTES}) {
            try {
                LocalDateTime ldt = LocalDateTime.parse(trimmed, formatter);
                return Optional.of(ldt.atZone(ZoneId.systemDefault()).toInstant());
            } catch (DateTimeParseException ignored) {
                // Continue trying
            }
        }
        return Optional.empty();
    }

    public static String formatAxisTime(Instant instant, Duration span) {
        if (instant == null) {
            return "";
        }
        long seconds = span != null ? Math.abs(span.getSeconds()) : 0L;
        if (seconds < 7200L) {
            return AXIS_SEC_FMT.format(instant);
        }
        if (seconds <= 36L * 3600L) {
            return AXIS_MIN_FMT.format(instant);
        }
        if (seconds <= 10L * 24L * 3600L) {
            return AXIS_DAY_TIME_FMT.format(instant);
        }
        return AXIS_DAY_FMT.format(instant);
    }

    public static String formatIdLabel(int id, String label) {
        String safeLabel = (label == null || label.isBlank()) ? "Без названия" : label.trim();
        return id + " — " + safeLabel;
    }

    public static String pluralize(int count, String one, String few, String many) {
        int abs = Math.abs(count) % 100;
        int last = abs % 10;
        if (abs > 10 && abs < 20) {
            return count + " " + many;
        }
        if (last > 1 && last < 5) {
            return count + " " + few;
        }
        if (last == 1) {
            return count + " " + one;
        }
        return count + " " + many;
    }

    public static String statusLabel(SystemStatus status) {
        return status != null ? status.getName() : "НЕТ ДАННЫХ";
    }

    public static String statusBoxClass(SystemStatus status) {
        if (status == null) {
            return "status-unknown";
        }
        return switch (status) {
            case NORMAL -> "status-normal";
            case WARNING -> "status-warning";
            case ALERT -> "status-alert";
        };
    }

    public static String statusTitleClass(SystemStatus status) {
        if (status == null) {
            return "status-title-unknown";
        }
        return switch (status) {
            case NORMAL -> "status-title-normal";
            case WARNING -> "status-title-warning";
            case ALERT -> "status-title-alert";
        };
    }

    public static String statusTextClass(SystemStatus status) {
        if (status == null) {
            return "text-unknown";
        }
        return switch (status) {
            case NORMAL -> "text-normal";
            case WARNING -> "text-warning";
            case ALERT -> "text-alert";
        };
    }

    public static String statusDotClass(SystemStatus status) {
        if (status == null) {
            return "dot-unknown";
        }
        return switch (status) {
            case NORMAL -> "dot-normal";
            case WARNING -> "dot-warning";
            case ALERT -> "dot-alert";
        };
    }

    public static Color statusColor(SystemStatus status) {
        if (status == null) {
            return COLOR_UNKNOWN;
        }
        return switch (status) {
            case NORMAL -> COLOR_NORMAL;
            case WARNING -> COLOR_WARNING;
            case ALERT -> COLOR_ALERT;
        };
    }
}
