package ru.rut_miit.pd.systems.gui.util;

import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;
import ru.rut_miit.pd.systems.gui.model.GuiHistoryStore;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.zip.Deflater;

/**
 * Генератор делового многостраничного PDF-отчёта (формат A4, PDF 1.4, строго Ч/Б по ГОСТ).
 */
final class PdfReportWriter {
    // A4 @ 150 DPI: 1240 x 1754 px; поля ГОСТ: левое 30 мм (177), правое 15 мм (89), верх/низ 20 мм (118)
    private static final int PAGE_W = 1240;
    private static final int PAGE_H = 1754;
    private static final int MARGIN_LEFT = 177;
    private static final int MARGIN_RIGHT = 89;
    private static final int TOP_Y = 118;
    private static final int CONTENT_W = PAGE_W - MARGIN_LEFT - MARGIN_RIGHT; // 974
    private static final int MAX_CONTENT_Y = 1610;
    private static final int FOOTER_LINE_Y = 1636;

    private static final Color INK_BLACK = Color.BLACK;
    private static final Color INK_FOOTER = new Color(0x33, 0x33, 0x33);

    private static final Font ORG_FONT = new Font(Font.SERIF, Font.BOLD, 14);
    private static final Font TITLE_FONT = new Font(Font.SERIF, Font.BOLD, 24);
    private static final Font SUBTITLE_FONT = new Font(Font.SERIF, Font.PLAIN, 17);
    private static final Font SECTION_FONT = new Font(Font.SERIF, Font.BOLD, 19);
    private static final Font CAPTION_FONT = new Font(Font.SERIF, Font.PLAIN, 15);
    private static final Font BODY_FONT = new Font(Font.SERIF, Font.PLAIN, 15);
    private static final Font TABLE_FONT = new Font(Font.SERIF, Font.PLAIN, 14);
    private static final Font TABLE_BOLD_FONT = new Font(Font.SERIF, Font.BOLD, 14);
    private static final Font SMALL_FONT = new Font(Font.SERIF, Font.PLAIN, 12);
    private static final Font SMALL_BOLD_FONT = new Font(Font.SERIF, Font.BOLD, 12);
    private static final Font FOOTER_FONT = new Font(Font.SERIF, Font.PLAIN, 13);

    private PdfReportWriter() {
    }

    static void write(
            Path target,
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> filteredHistory,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast,
            BufferedImage trendChartImage,
            BufferedImage safetyChartImage
    ) throws IOException {
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }

        List<GuiHistoryStore.Snapshot> history = filteredHistory != null ? filteredHistory : List.of();
        PageCanvas canvas = new PageCanvas();
        renderDocument(canvas, latest, history, interval, trendForecast, trendChartImage, safetyChartImage);
        canvas.drawFooters();

        writePdfDocument(target, canvas.pages);
    }

    private static void renderDocument(
            PageCanvas canvas,
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> history,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast,
            BufferedImage trendChartImage,
            BufferedImage safetyChartImage
    ) {
        int tableNo = 1;

        canvas.drawOfficialHeader(
                "ИНФОРМАЦИОННАЯ СИСТЕМА ОЦЕНКИ И ПРОГНОЗИРОВАНИЯ ТЕХНИЧЕСКОГО СОСТОЯНИЯ "
                        + "И БЕЗОПАСНОСТИ ЖЕЛЕЗНОДОРОЖНОГО МОСТА",
                "АНАЛИТИЧЕСКИЙ ОТЧЁТ",
                "о техническом состоянии и безопасности искусственного сооружения"
        );

        // 1 Общие сведения
        canvas.drawSectionHeading("1 Общие сведения", 150);
        canvas.drawTableWithCaption(
                "Таблица " + (tableNo++) + " — Общие сведения об отчёте",
                new int[]{430, CONTENT_W - 430},
                List.of(
                        List.of(PdfCell.header("Параметр"), PdfCell.header("Значение")),
                        List.of(PdfCell.text("Дата и время формирования"),
                                PdfCell.center(GuiFormatters.formatDateTime(Instant.now()))),
                        List.of(PdfCell.text("Интервал анализа"),
                                PdfCell.text(interval != null ? interval.getLabel() : "Всё время")),
                        List.of(PdfCell.text("Количество снимков в интервале"),
                                PdfCell.right(String.valueOf(history.size()))),
                        List.of(PdfCell.text("Назначение документа"),
                                PdfCell.text("Передача статистики на вышестоящие уровни системы"))
                ),
                false
        );

        // 2 Общая оценка безопасности сооружения
        canvas.drawSectionHeading("2 Общая оценка безопасности сооружения", 150);
        if (latest != null && latest.safetyValue() != null) {
            SafetyValue safety = latest.safetyValue();
            SystemStatus st = safety.getStatus();
            canvas.drawTableWithCaption(
                    "Таблица " + (tableNo++) + " — Текущая общая оценка безопасности",
                    new int[]{430, CONTENT_W - 430},
                    List.of(
                            List.of(PdfCell.header("Показатель"), PdfCell.header("Значение")),
                            List.of(PdfCell.text("Текущая оценка состояния безопасности"),
                                    PdfCell.status(GuiFormatters.statusLabel(st), st)),
                            List.of(PdfCell.text("Главный индикатор безопасности R"),
                                    PdfCell.rightBold(GuiFormatters.formatPercent(safety.getValue()))),
                            List.of(PdfCell.text("Время последнего расчёта"),
                                    PdfCell.center(GuiFormatters.formatDateTime(safety.getTime())))
                    ),
                    false
            );
        } else {
            canvas.drawBodyParagraph("Данные текущей общей оценки безопасности отсутствуют.");
        }

        // 3 Состояние группировок и систем датчиков
        canvas.drawSectionHeading("3 Состояние группировок и систем датчиков", 160);
        Map<Integer, SensorGroupValue> grpById = GuiExporter.indexGroupsById(latest);
        if (!grpById.isEmpty()) {
            List<List<PdfCell>> groupRows = new ArrayList<>();
            groupRows.add(List.of(
                    PdfCell.header("Группировка"),
                    PdfCell.header("Оценка"),
                    PdfCell.header("Коэффициент, %"),
                    PdfCell.header("Порог «Внимание», %"),
                    PdfCell.header("Рекомендуемые меры")
            ));

            Map<Integer, SensorSystemValue> sysById = GuiExporter.indexSystemsById(latest);
            List<List<PdfCell>> sysRows = new ArrayList<>();
            sysRows.add(List.of(
                    PdfCell.header("Группировка"),
                    PdfCell.header("Система датчиков"),
                    PdfCell.header("Отклонение, %")
            ));

            for (SensorGroupValue gv : grpById.values()) {
                if (gv == null || gv.getSensorGroup() == null) {
                    continue;
                }
                SensorGroup group = gv.getSensorGroup();
                SystemStatus gStatus = gv.getStatus();
                String warnText = group.getWarningValue() > 0.0
                        ? GuiFormatters.formatDouble(group.getWarningValue() * 100.0) + " %"
                        : "—";

                groupRows.add(List.of(
                        PdfCell.text(GuiFormatters.formatIdLabel(group.getId(), group.getLabel())),
                        PdfCell.status(GuiFormatters.statusLabel(gStatus), gStatus),
                        PdfCell.right(GuiFormatters.formatPercent(gv.getValue())),
                        PdfCell.right(warnText),
                        PdfCell.text(GuiExporter.resolveInstruction(group, gStatus))
                ));

                if (group.getSensorSystems() != null) {
                    for (SensorSystem ss : group.getSensorSystems()) {
                        if (ss == null) {
                            continue;
                        }
                        SensorSystemValue ssv = sysById.get(ss.getId());
                        sysRows.add(List.of(
                                PdfCell.text(GuiFormatters.formatIdLabel(group.getId(), group.getLabel())),
                                PdfCell.text(GuiFormatters.formatIdLabel(ss.getId(), ss.getLabel())),
                                PdfCell.right(ssv != null ? GuiFormatters.formatPercent(ssv.getValue()) : "—")
                        ));
                    }
                }
            }
            canvas.drawTableWithCaption(
                    "Таблица " + (tableNo++) + " — Оценка состояния по группировкам датчиков",
                    new int[]{230, 125, 130, 145, CONTENT_W - 630},
                    groupRows,
                    false
            );

            if (sysRows.size() > 1) {
                canvas.drawTableWithCaption(
                        "Таблица " + (tableNo++) + " — Детализация по системам датчиков",
                        new int[]{320, CONTENT_W - 465, 145},
                        sysRows,
                        false
                );
            }
        } else {
            canvas.drawBodyParagraph("Данные по группировкам датчиков отсутствуют.");
        }

        // 4 Индикатор тренда и линейный прогноз
        canvas.drawSectionHeading("4 Индикатор тренда и линейный прогноз", 150);
        TrendValue trend = latest != null ? latest.trendValue() : null;
        List<List<PdfCell>> trendRows = new ArrayList<>();
        trendRows.add(List.of(PdfCell.header("Параметр прогноза"), PdfCell.header("Значение")));
        trendRows.add(List.of(
                PdfCell.text("Текущий индикатор тренда S"),
                PdfCell.rightBold(trend != null ? GuiFormatters.formatPercent(trend.getValue()) : "—")
        ));
        if (trendForecast.isPresent()) {
            GuiHistoryStore.LinearRegressionResult forecast = trendForecast.get();
            trendRows.add(List.of(
                    PdfCell.text("Линейная экстраполяция к " + GuiFormatters.formatDateTime(forecast.forecastEndTime())),
                    PdfCell.rightBold(GuiFormatters.formatPercentValue(forecast.forecastEndValue()))
            ));
            Optional<Instant> eta100 = GuiExporter.computeEtaTo100(trend, forecast);
            trendRows.add(List.of(
                    PdfCell.text("Ориентировочный срок достижения 100,0 %"),
                    PdfCell.center(eta100.map(GuiFormatters::formatDateTime)
                            .orElse("Рост до 100,0 % не прогнозируется"))
            ));
        } else {
            trendRows.add(List.of(
                    PdfCell.text("Линейная экстраполяция"),
                    PdfCell.text("Недостаточно точек для построения прогноза")
            ));
        }
        canvas.drawTableWithCaption(
                "Таблица " + (tableNo++) + " — Параметры тренда и прогноза",
                new int[]{520, CONTENT_W - 520},
                trendRows,
                false
        );

        // 5 Графические материалы
        int figNo = 1;
        if (trendChartImage != null || safetyChartImage != null) {
            BufferedImage firstImg = trendChartImage != null ? trendChartImage : safetyChartImage;
            int firstH = canvas.scaledChartHeight(firstImg);
            canvas.drawSectionHeading("5 Графические материалы", firstH + 60);
            if (trendChartImage != null) {
                canvas.drawChartBlock(
                        "Рисунок " + (figNo++) + " — Динамика индикатора тренда S и линейная экстраполяция",
                        trendChartImage
                );
            }
            if (safetyChartImage != null) {
                canvas.drawChartBlock(
                        "Рисунок " + (figNo++) + " — Оценки безопасности R и выбранных группировок",
                        safetyChartImage
                );
            }
        }

        // 6 Статистика за анализируемый период и 7 Хронология расчётных снимков
        if (!history.isEmpty()) {
            GuiExporter.IntervalStats stats = GuiExporter.computeIntervalStats(history);
            canvas.drawSectionHeading("6 Статистика за анализируемый период", 160);
            List<List<PdfCell>> statRows = new ArrayList<>();
            statRows.add(List.of(
                    PdfCell.header("Показатель"),
                    PdfCell.header("Минимум, %"),
                    PdfCell.header("Среднее, %"),
                    PdfCell.header("Максимум, %")
            ));
            if (stats.rStats() != null) {
                statRows.add(statRow("Общая оценка безопасности R", stats.rStats()));
            }
            if (stats.sStats() != null) {
                statRows.add(statRow("Индикатор тренда S", stats.sStats()));
            }
            for (GuiExporter.GroupIntervalStat gs : stats.groupStats()) {
                statRows.add(statRow(gs.label(), gs.stats()));
            }
            canvas.drawTableWithCaption(
                    "Таблица " + (tableNo++) + " — Статистические показатели за интервал",
                    new int[]{494, 160, 160, 160},
                    statRows,
                    false
            );

            int start = Math.max(0, history.size() - GuiExporter.MAX_REPORT_HISTORY_ROWS);
            canvas.drawSectionHeading("7 Хронология расчётных снимков", 160);

            Map<Integer, String> groupCols = new LinkedHashMap<>();
            for (int i = start; i < history.size(); i++) {
                for (GuiHistoryStore.GroupPoint gp : history.get(i).groups().values()) {
                    groupCols.putIfAbsent(gp.id(), gp.label());
                }
            }

            List<List<PdfCell>> histRows = new ArrayList<>();
            List<PdfCell> header = new ArrayList<>();
            header.add(PdfCell.header("Дата и время"));
            header.add(PdfCell.header("R, %"));
            header.add(PdfCell.header("Оценка"));
            header.add(PdfCell.header("S, %"));
            for (Integer gid : groupCols.keySet()) {
                header.add(PdfCell.header("G" + gid + ", %"));
            }
            histRows.add(header);

            for (int i = start; i < history.size(); i++) {
                GuiHistoryStore.Snapshot snap = history.get(i);
                List<PdfCell> row = new ArrayList<>();
                row.add(PdfCell.center(GuiFormatters.formatDateTime(snap.time())));
                row.add(PdfCell.right(snap.safetyPercent() != null
                        ? GuiFormatters.formatPercentValue(snap.safetyPercent()) : "—"));
                row.add(PdfCell.status(GuiFormatters.statusLabel(snap.safetyStatus()), snap.safetyStatus()));
                row.add(PdfCell.right(snap.trendPercent() != null
                        ? GuiFormatters.formatPercentValue(snap.trendPercent()) : "—"));
                for (Integer gid : groupCols.keySet()) {
                    GuiHistoryStore.GroupPoint gp = snap.groups().get(gid);
                    row.add(PdfCell.right(gp != null ? GuiFormatters.formatPercentValue(gp.percent()) : "—"));
                }
                histRows.add(row);
            }

            canvas.drawTableWithCaption(
                    "Таблица " + (tableNo++) + " — Хронология расчётных снимков ("
                            + GuiExporter.formatHistoryWindowLabel(history.size()) + ")",
                    computeHistoryWidths(groupCols.size()),
                    histRows,
                    true
            );
        }

        // 8 Заключение
        String conclusion = GuiExporter.buildConclusionText(latest, trendForecast);
        int conclusionNeed = canvas.measureParagraphHeight(conclusion, BODY_FONT) + 125;
        canvas.drawSectionHeading("8 Заключение", conclusionNeed);
        canvas.drawBodyParagraph(conclusion);
        canvas.drawSignatureBlock();
    }

    private static List<PdfCell> statRow(String name, GuiExporter.MetricStats ms) {
        return List.of(
                PdfCell.text(name),
                PdfCell.right(GuiFormatters.formatPercentValue(ms.min())),
                PdfCell.right(GuiFormatters.formatPercentValue(ms.avg())),
                PdfCell.right(GuiFormatters.formatPercentValue(ms.max()))
        );
    }

    private static int[] computeHistoryWidths(int groupCount) {
        int colCount = 4 + groupCount;
        int[] widths = new int[colCount];
        widths[0] = 225; // Дата и время
        widths[1] = 105; // R, %
        widths[2] = 140; // Оценка
        widths[3] = 105; // S, %
        int fixed = widths[0] + widths[1] + widths[2] + widths[3];
        if (groupCount == 0) {
            widths[0] += CONTENT_W - fixed;
            return widths;
        }
        int remaining = CONTENT_W - fixed;
        int perGroup = Math.max(76, remaining / groupCount);
        int used = fixed;
        for (int i = 0; i < groupCount; i++) {
            widths[4 + i] = perGroup;
            used += perGroup;
        }
        widths[colCount - 1] += CONTENT_W - used;
        return widths;
    }

    private static void writePdfDocument(Path target, List<BufferedImage> pages) throws IOException {
        int pageCount = pages.size();
        int totalObjects = 2 + pageCount * 3;
        long[] offsets = new long[totalObjects + 1];

        try (CountingOutputStream out = new CountingOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
            out.writeAscii("%PDF-1.4\n");
            out.writeBytes(new byte[]{'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'});

            offsets[1] = out.count;
            out.writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

            StringBuilder kids = new StringBuilder();
            for (int i = 0; i < pageCount; i++) {
                if (i > 0) {
                    kids.append(' ');
                }
                kids.append(3 + i * 3).append(" 0 R");
            }
            offsets[2] = out.count;
            out.writeAscii("2 0 obj\n<< /Type /Pages /Count " + pageCount + " /Kids [ " + kids + " ] >>\nendobj\n");

            for (int i = 0; i < pageCount; i++) {
                int pageObj = 3 + i * 3;
                int contentObj = 4 + i * 3;
                int imageObj = 5 + i * 3;
                String imgName = "Im" + (i + 1);

                offsets[pageObj] = out.count;
                out.writeAscii(pageObj + " 0 obj\n"
                        + "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595.28 841.89] "
                        + "/Resources << /XObject << /" + imgName + " " + imageObj + " 0 R >> >> "
                        + "/Contents " + contentObj + " 0 R >>\n"
                        + "endobj\n");

                byte[] contentStream = ("q 595.28 0 0 841.89 0 0 cm /" + imgName + " Do Q\n")
                        .getBytes(StandardCharsets.US_ASCII);
                offsets[contentObj] = out.count;
                out.writeAscii(contentObj + " 0 obj\n<< /Length " + contentStream.length + " >>\nstream\n");
                out.writeBytes(contentStream);
                out.writeAscii("\nendstream\nendobj\n");

                byte[] compressedRgb = encodeFlateRgb(pages.get(i));
                offsets[imageObj] = out.count;
                out.writeAscii(imageObj + " 0 obj\n"
                        + "<< /Type /XObject /Subtype /Image "
                        + "/Width " + PAGE_W + " /Height " + PAGE_H + " "
                        + "/ColorSpace /DeviceRGB /BitsPerComponent 8 "
                        + "/Filter /FlateDecode /Length " + compressedRgb.length + " >>\n"
                        + "stream\n");
                out.writeBytes(compressedRgb);
                out.writeAscii("\nendstream\nendobj\n");
            }

            long xrefOffset = out.count;
            out.writeAscii("xref\n");
            out.writeAscii("0 " + (totalObjects + 1) + "\n");
            out.writeAscii("0000000000 65535 f \n");
            for (int objId = 1; objId <= totalObjects; objId++) {
                out.writeAscii(String.format(Locale.ROOT, "%010d 00000 n \n", offsets[objId]));
            }
            out.writeAscii("trailer\n"
                    + "<< /Size " + (totalObjects + 1) + " /Root 1 0 R >>\n"
                    + "startxref\n" + xrefOffset + "\n%%EOF\n");
        }
    }

    private static byte[] encodeFlateRgb(BufferedImage image) throws IOException {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        byte[] raw = new byte[w * h * 3];
        int p = 0;
        for (int pixel : argb) {
            raw[p++] = (byte) ((pixel >> 16) & 0xFF);
            raw[p++] = (byte) ((pixel >> 8) & 0xFF);
            raw[p++] = (byte) (pixel & 0xFF);
        }

        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        deflater.setInput(raw);
        deflater.finish();
        ByteArrayOutputStream baos = new ByteArrayOutputStream(raw.length / 4);
        byte[] buf = new byte[16384];
        while (!deflater.finished()) {
            int n = deflater.deflate(buf);
            if (n > 0) {
                baos.write(buf, 0, n);
            }
        }
        deflater.end();
        return baos.toByteArray();
    }

    private static final class PageCanvas {
        final List<BufferedImage> pages = new ArrayList<>();
        Graphics2D g;
        int cursorY;

        PageCanvas() {
            newPage();
        }

        void newPage() {
            if (g != null) {
                g.dispose();
            }
            BufferedImage page = new BufferedImage(PAGE_W, PAGE_H, BufferedImage.TYPE_INT_RGB);
            g = page.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, PAGE_W, PAGE_H);
            pages.add(page);
            cursorY = TOP_Y;
        }

        void ensureSpace(int needed) {
            if (cursorY + needed > MAX_CONTENT_Y && cursorY > TOP_Y + 10) {
                newPage();
            }
        }

        int scaledChartHeight(BufferedImage chart) {
            int drawW = Math.min(CONTENT_W, 920);
            return (int) Math.round(drawW * (chart.getHeight() / (double) Math.max(1, chart.getWidth())));
        }

        void drawOfficialHeader(String orgName, String title, String subtitle) {
            g.setFont(ORG_FONT);
            g.setColor(INK_BLACK);
            FontMetrics ofm = g.getFontMetrics();
            List<String> orgLines = wrapText(orgName, ofm, CONTENT_W);
            for (String line : orgLines) {
                int lw = ofm.stringWidth(line);
                g.drawString(line, MARGIN_LEFT + (CONTENT_W - lw) / 2, cursorY + ofm.getAscent());
                cursorY += ofm.getHeight();
            }
            cursorY += 6;
            g.setColor(INK_BLACK);
            g.setStroke(new BasicStroke(1.5f));
            g.drawLine(MARGIN_LEFT, cursorY, MARGIN_LEFT + CONTENT_W, cursorY);
            cursorY += 22;

            g.setFont(TITLE_FONT);
            FontMetrics tfm = g.getFontMetrics();
            int tw = tfm.stringWidth(title);
            g.drawString(title, MARGIN_LEFT + (CONTENT_W - tw) / 2, cursorY + tfm.getAscent());
            cursorY += tfm.getHeight() + 4;

            g.setFont(SUBTITLE_FONT);
            FontMetrics sfm = g.getFontMetrics();
            int sw = sfm.stringWidth(subtitle);
            g.drawString(subtitle, MARGIN_LEFT + (CONTENT_W - sw) / 2, cursorY + sfm.getAscent());
            cursorY += sfm.getHeight() + 14;
        }

        void drawSectionHeading(String title, int keepWithNextHeight) {
            ensureSpace(50 + keepWithNextHeight);
            cursorY += 14;
            g.setFont(SECTION_FONT);
            FontMetrics fm = g.getFontMetrics();
            g.setColor(INK_BLACK);
            g.drawString(title, MARGIN_LEFT, cursorY + fm.getAscent());
            cursorY += fm.getHeight() + 4;
            g.setColor(INK_BLACK);
            g.setStroke(new BasicStroke(1.2f));
            g.drawLine(MARGIN_LEFT, cursorY, MARGIN_LEFT + CONTENT_W, cursorY);
            cursorY += 10;
        }

        int measureParagraphHeight(String text, Font font) {
            FontMetrics fm = g.getFontMetrics(font);
            List<String> lines = wrapText(text, fm, CONTENT_W);
            return lines.size() * (fm.getHeight() + 2) + 8;
        }

        void drawBodyParagraph(String text) {
            FontMetrics fm = g.getFontMetrics(BODY_FONT);
            List<String> lines = wrapText(text, fm, CONTENT_W);
            ensureSpace(lines.size() * (fm.getHeight() + 2) + 12);
            g.setFont(BODY_FONT);
            g.setColor(INK_BLACK);
            for (String line : lines) {
                g.drawString(line, MARGIN_LEFT, cursorY + fm.getAscent());
                cursorY += fm.getHeight() + 2;
            }
            cursorY += 10;
        }

        void drawSignatureBlock() {
            ensureSpace(85);
            cursorY += 14;
            g.setFont(BODY_FONT);
            g.setColor(INK_BLACK);
            FontMetrics fm = g.getFontMetrics();
            g.drawString("Ответственный оператор: ______________________ / ____________________ /",
                    MARGIN_LEFT, cursorY + fm.getAscent());
            cursorY += fm.getHeight() + 14;
            g.drawString("Дата передачи отчёта: «____» ______________ 20___ г.",
                    MARGIN_LEFT, cursorY + fm.getAscent());
            cursorY += fm.getHeight() + 10;
        }

        void drawChartBlock(String figureCaption, BufferedImage chart) {
            int drawW = Math.min(CONTENT_W, 920);
            int drawH = scaledChartHeight(chart);
            FontMetrics cfm = g.getFontMetrics(CAPTION_FONT);
            ensureSpace(drawH + cfm.getHeight() + 30);

            int x = MARGIN_LEFT + (CONTENT_W - drawW) / 2;
            g.drawImage(chart, x, cursorY, drawW, drawH, null);
            g.setColor(INK_BLACK);
            g.setStroke(new BasicStroke(1.0f));
            g.drawRect(x, cursorY, drawW, drawH);
            cursorY += drawH + 8;

            g.setFont(CAPTION_FONT);
            g.setColor(INK_BLACK);
            int cw = cfm.stringWidth(figureCaption);
            g.drawString(figureCaption, MARGIN_LEFT + (CONTENT_W - cw) / 2, cursorY + cfm.getAscent());
            cursorY += cfm.getHeight() + 18;
        }

        void drawTableWithCaption(String caption, int[] colWidths, List<List<PdfCell>> rows, boolean compact) {
            if (rows == null || rows.isEmpty()) {
                return;
            }
            int padX = compact ? 7 : 9;
            int padY = compact ? 5 : 7;
            List<PdfCell> headerRow = rows.getFirst();
            Font basePlain = compact ? SMALL_FONT : TABLE_FONT;
            Font baseBold = compact ? SMALL_BOLD_FONT : TABLE_BOLD_FONT;

            FontMetrics capFm = g.getFontMetrics(CAPTION_FONT);
            int headerH = measureRowHeight(colWidths, headerRow, padX, padY, basePlain, baseBold);
            int firstRowH = rows.size() > 1
                    ? measureRowHeight(colWidths, rows.get(1), padX, padY, basePlain, baseBold)
                    : 0;
            ensureSpace(capFm.getHeight() + 12 + headerH + firstRowH);

            cursorY += 4;
            g.setFont(CAPTION_FONT);
            g.setColor(INK_BLACK);
            g.drawString(caption, MARGIN_LEFT, cursorY + capFm.getAscent());
            cursorY += capFm.getHeight() + 6;

            drawTableRow(colWidths, headerRow, headerH, padX, padY, basePlain, baseBold, true);

            for (int r = 1; r < rows.size(); r++) {
                List<PdfCell> row = rows.get(r);
                int rowH = measureRowHeight(colWidths, row, padX, padY, basePlain, baseBold);
                if (cursorY + rowH > MAX_CONTENT_Y && cursorY > TOP_Y + 10) {
                    newPage();
                    int repH = measureRowHeight(colWidths, headerRow, padX, padY, basePlain, baseBold);
                    drawTableRow(colWidths, headerRow, repH, padX, padY, basePlain, baseBold, true);
                }
                drawTableRow(colWidths, row, rowH, padX, padY, basePlain, baseBold, false);
            }
            cursorY += 14;
        }

        private int measureRowHeight(
                int[] colWidths,
                List<PdfCell> row,
                int padX,
                int padY,
                Font basePlain,
                Font baseBold
        ) {
            int maxContentH = 0;
            for (int c = 0; c < colWidths.length; c++) {
                PdfCell cell = c < row.size() ? row.get(c) : PdfCell.text("");
                Font f = cell.bold ? baseBold : basePlain;
                FontMetrics fm = g.getFontMetrics(f);
                List<String> wrapped = wrapText(cell.text, fm, Math.max(20, colWidths[c] - 2 * padX));
                int h = wrapped.size() * fm.getHeight();
                if (h > maxContentH) {
                    maxContentH = h;
                }
            }
            return maxContentH + 2 * padY;
        }

        private void drawTableRow(
                int[] colWidths,
                List<PdfCell> row,
                int rowH,
                int padX,
                int padY,
                Font basePlain,
                Font baseBold,
                boolean isHeader
        ) {
            int x = MARGIN_LEFT;
            int totalW = 0;
            for (int c = 0; c < colWidths.length; c++) {
                int w = colWidths[c];
                totalW += w;
                PdfCell cell = c < row.size() ? row.get(c) : PdfCell.text("");

                g.setColor(Color.WHITE);
                g.fillRect(x, cursorY, w, rowH);

                g.setColor(INK_BLACK);
                g.setStroke(new BasicStroke(1.0f));
                g.drawRect(x, cursorY, w, rowH);

                Font f = cell.bold ? baseBold : basePlain;
                g.setFont(f);
                g.setColor(INK_BLACK);
                FontMetrics fm = g.getFontMetrics(f);
                List<String> lines = wrapText(cell.text, fm, Math.max(20, w - 2 * padX));
                int totalTextH = lines.size() * fm.getHeight();
                int lineY = cursorY + (rowH - totalTextH) / 2 + fm.getAscent();
                for (String line : lines) {
                    int lw = fm.stringWidth(line);
                    int textX = switch (cell.align) {
                        case CENTER -> x + Math.max(padX, (w - lw) / 2);
                        case RIGHT -> x + Math.max(padX, w - padX - lw);
                        case LEFT -> x + padX;
                    };
                    g.drawString(line, textX, lineY);
                    lineY += fm.getHeight();
                }
                x += w;
            }
            if (isHeader) {
                g.setColor(INK_BLACK);
                g.setStroke(new BasicStroke(2.0f));
                g.drawLine(MARGIN_LEFT, cursorY + rowH, MARGIN_LEFT + totalW, cursorY + rowH);
            }
            cursorY += rowH;
        }

        void drawFooters() {
            if (g != null) {
                g.dispose();
                g = null;
            }
            int total = pages.size();
            for (int i = 0; i < total; i++) {
                Graphics2D fg = pages.get(i).createGraphics();
                fg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                fg.setColor(INK_BLACK);
                fg.setStroke(new BasicStroke(1.0f));
                fg.drawLine(MARGIN_LEFT, FOOTER_LINE_Y, MARGIN_LEFT + CONTENT_W, FOOTER_LINE_Y);

                fg.setFont(FOOTER_FONT);
                fg.setColor(INK_FOOTER);
                FontMetrics fm = fg.getFontMetrics();
                int textY = FOOTER_LINE_Y + 8 + fm.getAscent();
                fg.drawString("Аналитический отчёт о техническом состоянии и безопасности моста", MARGIN_LEFT, textY);

                String pageText = "Стр. " + (i + 1) + " из " + total;
                int pageTextW = fm.stringWidth(pageText);
                fg.drawString(pageText, MARGIN_LEFT + CONTENT_W - pageTextW, textY);
                fg.dispose();
            }
        }
    }

    private static List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        if (text == null || text.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        String[] paragraphs = text.split("\\R", -1);
        for (String para : paragraphs) {
            if (para.isEmpty()) {
                lines.add("");
                continue;
            }
            String[] words = para.split(" ");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (current.isEmpty()) {
                    if (fm.stringWidth(word) <= maxWidth) {
                        current.append(word);
                    } else {
                        appendBrokenWord(word, fm, maxWidth, lines, current);
                    }
                } else {
                    String candidate = current + " " + word;
                    if (fm.stringWidth(candidate) <= maxWidth) {
                        current.setLength(0);
                        current.append(candidate);
                    } else {
                        lines.add(current.toString());
                        current.setLength(0);
                        if (fm.stringWidth(word) <= maxWidth) {
                            current.append(word);
                        } else {
                            appendBrokenWord(word, fm, maxWidth, lines, current);
                        }
                    }
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    private static void appendBrokenWord(
            String word,
            FontMetrics fm,
            int maxWidth,
            List<String> lines,
            StringBuilder current
    ) {
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            String next = current.toString() + ch;
            if (!current.isEmpty() && fm.stringWidth(next) > maxWidth) {
                lines.add(current.toString());
                current.setLength(0);
            }
            current.append(ch);
        }
    }

    private enum Align {
        LEFT, CENTER, RIGHT
    }

    private record PdfCell(String text, boolean bold, Align align) {
        static PdfCell header(String text) {
            return new PdfCell(text, true, Align.CENTER);
        }

        static PdfCell text(String text) {
            return new PdfCell(text, false, Align.LEFT);
        }

        static PdfCell center(String text) {
            return new PdfCell(text, false, Align.CENTER);
        }

        static PdfCell right(String text) {
            return new PdfCell(text, false, Align.RIGHT);
        }

        static PdfCell rightBold(String text) {
            return new PdfCell(text, true, Align.RIGHT);
        }

        static PdfCell status(String text, SystemStatus status) {
            boolean strong = (status == SystemStatus.WARNING || status == SystemStatus.ALERT);
            return new PdfCell(text, strong, Align.CENTER);
        }
    }

    private static final class CountingOutputStream extends OutputStream {
        private final OutputStream delegate;
        long count;

        CountingOutputStream(OutputStream delegate) {
            this.delegate = delegate;
        }

        void writeAscii(String s) throws IOException {
            writeBytes(s.getBytes(StandardCharsets.US_ASCII));
        }

        void writeBytes(byte[] b) throws IOException {
            delegate.write(b);
            count += b.length;
        }

        @Override
        public void write(int b) throws IOException {
            delegate.write(b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            delegate.write(b, off, len);
            count += len;
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
