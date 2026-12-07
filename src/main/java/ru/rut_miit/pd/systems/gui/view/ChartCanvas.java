package ru.rut_miit.pd.systems.gui.view;

import javafx.geometry.VPos;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import ru.rut_miit.pd.systems.gui.model.GuiHistoryStore;
import ru.rut_miit.pd.systems.gui.util.GuiFormatters;

import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Инженерный Canvas-график с рамкой, сеткой, пороговыми линиями и статусной шкалой.
 */
public class ChartCanvas extends Pane {
    public record Series(
            String label,
            Color color,
            double lineWidth,
            boolean dashed,
            List<GuiHistoryStore.TimeValuePoint> points
    ) {
    }

    private final Canvas canvas = new Canvas();
    private String yAxisTitle = "%";
    private Double warningThresholdPercent = 80.0;
    private Instant nowDivider = null;
    private List<Series> seriesList = List.of();
    private boolean darkTheme = false;

    public ChartCanvas() {
        canvas.setManaged(false);
        getChildren().add(canvas);
        setMinHeight(240);
        setPrefHeight(280);
    }

    public void setDarkTheme(boolean darkTheme) {
        this.darkTheme = darkTheme;
        redraw();
    }

    public void setChartData(
            String yAxisTitle,
            Double warningThresholdPercent,
            Instant nowDivider,
            List<Series> seriesList
    ) {
        this.yAxisTitle = yAxisTitle != null ? yAxisTitle : "%";
        this.warningThresholdPercent = warningThresholdPercent;
        this.nowDivider = nowDivider;
        this.seriesList = seriesList != null ? List.copyOf(seriesList) : List.of();
        redraw();
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        if (w > 0 && h > 0) {
            canvas.setLayoutX(0);
            canvas.setLayoutY(0);
            canvas.setWidth(w);
            canvas.setHeight(h);
            redraw();
        }
    }

    private enum RenderTheme {
        LIGHT, DARK, PRINT_MONO
    }

    private void redraw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 20 || h <= 20) {
            return;
        }
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);
        draw(gc, w, h, darkTheme ? RenderTheme.DARK : RenderTheme.LIGHT, seriesList, false);
    }

    /**
     * Рендерит график в строго чёрно-белой полиграфической палитре для вставки в отчёт (DOCX/PDF).
     */
    public BufferedImage renderPrintSnapshot(int width, int height, List<Series> printSeries) {
        if (width <= 20 || height <= 20) {
            return null;
        }
        Canvas offscreen = new Canvas(width, height);
        GraphicsContext gc = offscreen.getGraphicsContext2D();
        List<Series> toRender = printSeries != null ? printSeries : this.seriesList;
        draw(gc, width, height, RenderTheme.PRINT_MONO, toRender, true);

        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.WHITE);
        WritableImage fxImage = offscreen.snapshot(params, new WritableImage(width, height));

        int[] pixels = new int[width * height];
        fxImage.getPixelReader().getPixels(
                0, 0, width, height,
                PixelFormat.getIntArgbInstance(),
                pixels, 0, width
        );
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        return image;
    }

    private void draw(
            GraphicsContext gc,
            double w,
            double h,
            RenderTheme theme,
            List<Series> renderSeries,
            boolean drawLegend
    ) {
        boolean dark = (theme == RenderTheme.DARK);
        boolean mono = (theme == RenderTheme.PRINT_MONO);

        Color bgColor = dark ? Color.web("#15181e") : Color.web("#ffffff");
        Color borderColor = mono ? Color.web("#000000") : (dark ? Color.web("#323946") : Color.web("#c5ccd4"));
        Color gridColor = mono ? Color.web("#e2e2e2") : (dark ? Color.web("#20252e") : Color.web("#eef1f4"));
        Color frameColor = mono ? Color.web("#000000") : (dark ? Color.web("#414b5c") : Color.web("#aeb7c2"));
        Color textMuted = mono ? Color.web("#222222") : (dark ? Color.web("#98a2b0") : Color.web("#5a6573"));
        Color normalColor = mono ? Color.web("#8a8a8a") : (dark ? Color.web("#34b36d") : Color.web("#1e7e49"));
        Color warningColor = mono ? Color.web("#4d4d4d") : (dark ? Color.web("#d99b26") : Color.web("#b37700"));
        Color alertColor = mono ? Color.web("#000000") : (dark ? Color.web("#e05248") : Color.web("#c0352b"));
        Color normalTextColor = mono ? Color.web("#444444") : normalColor;
        Color warningTextColor = mono ? Color.web("#222222") : warningColor;
        Color alertTextColor = mono ? Color.web("#111111") : alertColor;

        // Flat canvas background + 1px outer border
        gc.setFill(bgColor);
        gc.fillRect(0, 0, w, h);
        gc.setStroke(borderColor);
        gc.setLineWidth(1);
        gc.strokeRect(0.5, 0.5, w - 1, h - 1);

        boolean showWarningRail = warningThresholdPercent != null
                && Double.isFinite(warningThresholdPercent)
                && warningThresholdPercent > 0.0
                && warningThresholdPercent < 100.0;

        Instant minTime = null;
        Instant maxTime = null;
        double maxDataY = 0.0;
        int totalPoints = 0;

        if (renderSeries != null) {
            for (Series s : renderSeries) {
                if (s.points() == null) {
                    continue;
                }
                for (GuiHistoryStore.TimeValuePoint p : s.points()) {
                    totalPoints++;
                    if (minTime == null || p.time().isBefore(minTime)) {
                        minTime = p.time();
                    }
                    if (maxTime == null || p.time().isAfter(maxTime)) {
                        maxTime = p.time();
                    }
                    if (Double.isFinite(p.value())) {
                        maxDataY = Math.max(maxDataY, p.value());
                    }
                }
            }
        }

        double rawMax = Math.max(120.0, maxDataY + 10.0);
        double step = chooseYStep(rawMax);
        double maxY = Math.ceil(rawMax / step) * step;

        int maxYDigits = String.valueOf(Math.round(maxY)).length();
        double left = Math.max(48.0, 26.0 + maxYDigits * 6.5);
        double right = showWarningRail ? 80 : 18;
        double top = drawLegend ? 36 : 22;
        double bottom = 30;
        double plotW = Math.max(40, w - left - right);
        double plotH = Math.max(40, h - top - bottom);

        if (drawLegend && renderSeries != null && !renderSeries.isEmpty()) {
            drawInlineLegend(gc, left, plotW, renderSeries, textMuted);
        }

        // Horizontal solid subtle gridlines + left tick marks + monospace Y labels
        Font monoTickFont = Font.font("Monospaced", 10);
        gc.setFont(monoTickFont);
        gc.setTextBaseline(VPos.CENTER);
        for (double v = 0; v <= maxY + 0.001; v += step) {
            double y = yCoord(v, top, plotH, maxY);
            if (v > 0 && v < maxY) {
                gc.setStroke(gridColor);
                gc.setLineWidth(1);
                gc.strokeLine(left, y, left + plotW, y);
            }
            gc.setStroke(frameColor);
            gc.setLineWidth(1);
            gc.strokeLine(left - 4, y, left, y);

            gc.setFill(textMuted);
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.fillText(String.valueOf(Math.round(v)), left - 7, y);
        }

        // Compute X span early so vertical gridlines align with X ticks
        long spanMillis = (minTime != null && maxTime != null)
                ? Math.max(0L, Duration.between(minTime, maxTime).toMillis())
                : 0L;
        Duration span = Duration.ofMillis(spanMillis);

        if (totalPoints > 0 && spanMillis > 0L) {
            int ticks = 5;
            for (int i = 0; i < ticks; i++) {
                double frac = i / (double) (ticks - 1);
                double tx = left + frac * plotW;
                if (i > 0 && i < ticks - 1) {
                    gc.setStroke(gridColor);
                    gc.setLineWidth(1);
                    gc.strokeLine(tx, top, tx, top + plotH);
                }
                gc.setStroke(frameColor);
                gc.setLineWidth(1);
                gc.strokeLine(tx, top + plotH, tx, top + plotH + 4);
            }
        }

        // Crisp 100% alert reference line + compact label
        if (maxY > 100.0) {
            double y100 = yCoord(100.0, top, plotH, maxY);
            gc.setStroke(Color.color(alertColor.getRed(), alertColor.getGreen(), alertColor.getBlue(), 0.72));
            gc.setLineWidth(1);
            gc.setLineDashes(6, 4);
            gc.strokeLine(left, y100, left + plotW, y100);
            gc.setLineDashes((double[]) null);

            gc.setFill(alertTextColor);
            gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 9.5));
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setTextBaseline(VPos.BOTTOM);
            gc.fillText("Авария 100%", left + 6, y100 - 3);
        }

        // Warning reference line + slim right-edge 4px status rail (only when threshold is uniform)
        if (showWarningRail) {
            double warn = warningThresholdPercent;
            double yWarn = yCoord(warn, top, plotH, maxY);
            double y100 = yCoord(100.0, top, plotH, maxY);
            gc.setStroke(Color.color(warningColor.getRed(), warningColor.getGreen(), warningColor.getBlue(), 0.72));
            gc.setLineWidth(1);
            gc.setLineDashes(6, 4);
            gc.strokeLine(left, yWarn, left + plotW, yWarn);
            gc.setLineDashes((double[]) null);

            if (maxY <= 100.0 || (yWarn - y100) >= 13.0) {
                gc.setFill(warningTextColor);
                gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 9.5));
                gc.setTextAlign(TextAlignment.LEFT);
                gc.setTextBaseline(VPos.BOTTOM);
                gc.fillText("Внимание " + GuiFormatters.formatDouble(warn) + "%", left + 6, yWarn - 3);
            }

            double railX = left + plotW + 2;
            double railW = 4;
            drawRailSegment(gc, railX, railW, top, plotH, 0.0, warn, maxY, normalColor, normalTextColor, "НОРМА");
            drawRailSegment(gc, railX, railW, top, plotH, warn, 100.0, maxY, warningColor, warningTextColor, "ВНИМАНИЕ");
            drawRailSegment(gc, railX, railW, top, plotH, 100.0, maxY, maxY, alertColor, alertTextColor, "АВАРИЯ");
        }

        // Full 4-sided 1px plot frame
        gc.setStroke(frameColor);
        gc.setLineWidth(1);
        gc.strokeRect(left, top, plotW, plotH);

        // Y-axis title
        gc.save();
        gc.translate(12, top + plotH / 2.0);
        gc.rotate(-90);
        gc.setFill(textMuted);
        gc.setFont(Font.font("SansSerif", 10));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(yAxisTitle, 0, 0);
        gc.restore();

        if (totalPoints == 0 || minTime == null || maxTime == null) {
            gc.setFill(textMuted);
            gc.setFont(Font.font("SansSerif", 12));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.CENTER);
            gc.fillText("Нет данных", left + plotW / 2.0, top + plotH / 2.0);
            return;
        }

        // Now divider line (no tinted background wash)
        if (nowDivider != null && spanMillis > 0 && !nowDivider.isBefore(minTime) && nowDivider.isBefore(maxTime)) {
            double nowX = xCoord(nowDivider, minTime, spanMillis, left, plotW);
            gc.setStroke(textMuted);
            gc.setLineWidth(1);
            gc.setLineDashes(3, 3);
            gc.strokeLine(nowX, top, nowX, top + plotH);
            gc.setLineDashes((double[]) null);

            gc.setFill(textMuted);
            gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 9.5));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.BOTTOM);
            gc.fillText("сейчас", nowX, top - 4);
        }

        // X-axis monospace tick labels
        gc.setFill(textMuted);
        gc.setFont(monoTickFont);
        gc.setTextBaseline(VPos.TOP);
        gc.setTextAlign(TextAlignment.CENTER);
        if (spanMillis == 0L) {
            double cx = left + plotW / 2.0;
            gc.strokeLine(cx, top + plotH, cx, top + plotH + 4);
            gc.fillText(GuiFormatters.formatAxisTime(minTime, span), cx, top + plotH + 6);
        } else {
            int ticks = 5;
            for (int i = 0; i < ticks; i++) {
                double frac = i / (double) (ticks - 1);
                Instant tickTime = minTime.plusMillis(Math.round(spanMillis * frac));
                double tx = left + frac * plotW;
                gc.fillText(GuiFormatters.formatAxisTime(tickTime, span), tx, top + plotH + 6);
            }
        }

        // Draw series polylines + crisp square point markers
        for (Series s : renderSeries) {
            List<GuiHistoryStore.TimeValuePoint> pts = s.points();
            if (pts == null || pts.isEmpty()) {
                continue;
            }

            double[] xs = new double[pts.size()];
            double[] ys = new double[pts.size()];
            for (int i = 0; i < pts.size(); i++) {
                GuiHistoryStore.TimeValuePoint p = pts.get(i);
                xs[i] = spanMillis == 0L
                        ? left + plotW / 2.0
                        : xCoord(p.time(), minTime, spanMillis, left, plotW);
                ys[i] = yCoord(Math.max(0.0, p.value()), top, plotH, maxY);
            }

            if (pts.size() >= 2) {
                gc.setStroke(s.color());
                gc.setLineWidth(s.lineWidth());
                if (s.dashed()) {
                    gc.setLineDashes(6, 4);
                } else {
                    gc.setLineDashes((double[]) null);
                }
                gc.strokePolyline(xs, ys, pts.size());
                gc.setLineDashes((double[]) null);
            }

            // Draw discrete square markers on points (or endpoints when dense)
            boolean drawAllMarkers = pts.size() <= 40;
            for (int i = 0; i < pts.size(); i++) {
                if (!drawAllMarkers && i != 0 && i != pts.size() - 1) {
                    continue;
                }
                double size = (i == pts.size() - 1) ? 5.5 : 4.0;
                double half = size / 2.0;
                gc.setFill(s.color());
                gc.fillRect(xs[i] - half, ys[i] - half, size, size);
                if (i == pts.size() - 1) {
                    gc.setStroke(bgColor);
                    gc.setLineWidth(1.0);
                    gc.strokeRect(xs[i] - half, ys[i] - half, size, size);
                }
            }
        }
    }

    private void drawRailSegment(
            GraphicsContext gc,
            double railX,
            double railW,
            double top,
            double plotH,
            double from,
            double to,
            double maxY,
            Color railColor,
            Color textColor,
            String label
    ) {
        if (to <= from) {
            return;
        }
        double yTop = yCoord(to, top, plotH, maxY);
        double yBottom = yCoord(from, top, plotH, maxY);
        double segH = Math.max(0.0, yBottom - yTop);
        if (segH <= 0.5) {
            return;
        }
        gc.setFill(railColor);
        gc.fillRect(railX, yTop, railW, segH);

        if (segH >= 12.0) {
            gc.setFill(textColor);
            gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 9.0));
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setTextBaseline(VPos.CENTER);
            gc.fillText(label, railX + railW + 6, yTop + segH / 2.0);
        }
    }

    private void drawInlineLegend(
            GraphicsContext gc,
            double left,
            double plotW,
            List<Series> renderSeries,
            Color textMuted
    ) {
        double cursorX = left + plotW;
        double y = 9.0;
        gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 9.5));
        gc.setTextBaseline(VPos.CENTER);
        gc.setTextAlign(TextAlignment.RIGHT);

        for (int i = renderSeries.size() - 1; i >= 0; i--) {
            Series s = renderSeries.get(i);
            String label = s.label() != null ? s.label() : "";
            double textWidth = Math.max(12.0, label.length() * 6.0);
            if (cursorX - textWidth - 24.0 < left) {
                break;
            }
            gc.setFill(textMuted);
            gc.fillText(label, cursorX, y);
            double lineEnd = cursorX - textWidth - 4.0;
            double lineStart = lineEnd - 14.0;
            gc.setStroke(s.color());
            gc.setLineWidth(Math.max(1.6, s.lineWidth()));
            if (s.dashed()) {
                gc.setLineDashes(4, 3);
            } else {
                gc.setLineDashes((double[]) null);
            }
            gc.strokeLine(lineStart, y, lineEnd, y);
            gc.setLineDashes((double[]) null);
            cursorX = lineStart - 12.0;
        }
    }

    private static double chooseYStep(double rawMax) {
        double[] multipliers = {1.0, 2.0, 2.5, 5.0};
        double scale = 10.0;
        while (scale < 1e9) {
            for (double m : multipliers) {
                double candidate = scale * m;
                if (candidate >= 20.0 && Math.ceil(rawMax / candidate) <= 8.0) {
                    return candidate;
                }
            }
            scale *= 10.0;
        }
        return Math.ceil(rawMax / 8.0);
    }

    private double yCoord(double value, double top, double plotH, double maxY) {
        double clamped = Math.max(0.0, Math.min(maxY, value));
        return top + (1.0 - clamped / maxY) * plotH;
    }

    private double xCoord(Instant time, Instant minTime, long spanMillis, double left, double plotW) {
        double ratio = Duration.between(minTime, time).toMillis() / (double) spanMillis;
        return left + Math.max(0.0, Math.min(1.0, ratio)) * plotW;
    }
}
