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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Генератор делового аналитического отчёта в формате Word (.docx, OOXML) по стандарту ГОСТ (строго Ч/Б).
 */
final class DocxReportWriter {
    // A4 (11906 x 16838 dxa), поля ГОСТ: левое 30 мм (1701), правое 15 мм (850), верх/низ 20 мм (1134)
    private static final int CONTENT_WIDTH_DXA = 9355;
    private static final long IMAGE_WIDTH_EMU = 5940000L; // ~165 мм

    private DocxReportWriter() {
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
        byte[] trendPng = encodePng(trendChartImage);
        byte[] safetyPng = encodePng(safetyChartImage);

        StringBuilder docRels = new StringBuilder();
        docRels.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
        docRels.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n");
        docRels.append("  <Relationship Id=\"rId1\" ")
                .append("Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" ")
                .append("Target=\"styles.xml\"/>\n");
        docRels.append("  <Relationship Id=\"rIdF1\" ")
                .append("Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer\" ")
                .append("Target=\"footer1.xml\"/>\n");

        int nextRelId = 2;
        String trendRelId = null;
        String safetyRelId = null;
        if (trendPng != null) {
            trendRelId = "rId" + (nextRelId++);
            docRels.append("  <Relationship Id=\"").append(trendRelId).append("\" ")
                    .append("Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" ")
                    .append("Target=\"media/trend.png\"/>\n");
        }
        if (safetyPng != null) {
            safetyRelId = "rId" + (nextRelId++);
            docRels.append("  <Relationship Id=\"").append(safetyRelId).append("\" ")
                    .append("Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" ")
                    .append("Target=\"media/safety.png\"/>\n");
        }
        docRels.append("</Relationships>");

        String documentXml = buildDocumentXml(
                latest, history, interval, trendForecast,
                trendRelId, trendChartImage,
                safetyRelId, safetyChartImage
        );

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(target), StandardCharsets.UTF_8)) {
            writeZipText(zos, "[Content_Types].xml", buildContentTypesXml(trendPng != null || safetyPng != null));
            writeZipText(zos, "_rels/.rels", buildRootRelsXml());
            writeZipText(zos, "word/_rels/document.xml.rels", docRels.toString());
            writeZipText(zos, "word/styles.xml", buildStylesXml());
            writeZipText(zos, "word/footer1.xml", buildFooterXml());
            writeZipText(zos, "word/document.xml", documentXml);
            if (trendPng != null) {
                writeZipBytes(zos, "word/media/trend.png", trendPng);
            }
            if (safetyPng != null) {
                writeZipBytes(zos, "word/media/safety.png", safetyPng);
            }
        }
    }

    private static String buildDocumentXml(
            FullSystemData latest,
            List<GuiHistoryStore.Snapshot> history,
            GuiHistoryStore.TimeInterval interval,
            Optional<GuiHistoryStore.LinearRegressionResult> trendForecast,
            String trendRelId,
            BufferedImage trendImage,
            String safetyRelId,
            BufferedImage safetyImage
    ) {
        StringBuilder body = new StringBuilder();
        int tableNo = 1;

        // Официальная шапка документа (Ч/Б, по центру)
        body.append(headerOrgParagraph(
                "ИНФОРМАЦИОННАЯ СИСТЕМА ОЦЕНКИ И ПРОГНОЗИРОВАНИЯ ТЕХНИЧЕСКОГО СОСТОЯНИЯ "
                        + "И БЕЗОПАСНОСТИ ЖЕЛЕЗНОДОРОЖНОГО МОСТА"
        ));
        body.append(paragraph("АНАЛИТИЧЕСКИЙ ОТЧЁТ", 30, true, Align.CENTER, 160, 40, false));
        body.append(paragraph(
                "о техническом состоянии и безопасности искусственного сооружения",
                22, false, Align.CENTER, 0, 180, false
        ));

        // 1 Общие сведения
        body.append(sectionHeading("1 Общие сведения"));
        body.append(tableCaption("Таблица " + (tableNo++) + " — Общие сведения об отчёте"));
        List<List<CellSpec>> metaRows = List.of(
                List.of(CellSpec.header("Параметр"), CellSpec.header("Значение")),
                List.of(CellSpec.text("Дата и время формирования"),
                        CellSpec.center(GuiFormatters.formatDateTime(Instant.now()))),
                List.of(CellSpec.text("Интервал анализа"),
                        CellSpec.text(interval != null ? interval.getLabel() : "Всё время")),
                List.of(CellSpec.text("Количество снимков в интервале"),
                        CellSpec.right(String.valueOf(history.size()))),
                List.of(CellSpec.text("Назначение документа"),
                        CellSpec.text("Передача статистики на вышестоящие уровни системы"))
        );
        body.append(buildTable(new int[]{4200, CONTENT_WIDTH_DXA - 4200}, metaRows));

        // 2 Общая оценка безопасности сооружения
        body.append(sectionHeading("2 Общая оценка безопасности сооружения"));
        if (latest != null && latest.safetyValue() != null) {
            SafetyValue safety = latest.safetyValue();
            SystemStatus st = safety.getStatus();
            body.append(tableCaption("Таблица " + (tableNo++) + " — Текущая общая оценка безопасности"));
            List<List<CellSpec>> rows = List.of(
                    List.of(CellSpec.header("Показатель"), CellSpec.header("Значение")),
                    List.of(CellSpec.text("Текущая оценка состояния безопасности"),
                            CellSpec.status(GuiFormatters.statusLabel(st), st)),
                    List.of(CellSpec.text("Главный индикатор безопасности R"),
                            CellSpec.rightBold(GuiFormatters.formatPercent(safety.getValue()))),
                    List.of(CellSpec.text("Время последнего расчёта"),
                            CellSpec.center(GuiFormatters.formatDateTime(safety.getTime())))
            );
            body.append(buildTable(new int[]{4200, CONTENT_WIDTH_DXA - 4200}, rows));
        } else {
            body.append(paragraph("Данные текущей общей оценки безопасности отсутствуют.",
                    21, false, Align.LEFT, 40, 120, false));
        }

        // 3 Состояние группировок и систем датчиков
        body.append(sectionHeading("3 Состояние группировок и систем датчиков"));
        Map<Integer, SensorGroupValue> grpById = GuiExporter.indexGroupsById(latest);
        if (!grpById.isEmpty()) {
            List<List<CellSpec>> groupRows = new ArrayList<>();
            groupRows.add(List.of(
                    CellSpec.header("Группировка"),
                    CellSpec.header("Оценка"),
                    CellSpec.header("Коэффициент, %"),
                    CellSpec.header("Порог «Внимание», %"),
                    CellSpec.header("Рекомендуемые меры")
            ));

            Map<Integer, SensorSystemValue> sysById = GuiExporter.indexSystemsById(latest);
            List<List<CellSpec>> sysRows = new ArrayList<>();
            sysRows.add(List.of(
                    CellSpec.header("Группировка"),
                    CellSpec.header("Система датчиков"),
                    CellSpec.header("Отклонение, %")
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
                String instruction = GuiExporter.resolveInstruction(group, gStatus);

                groupRows.add(List.of(
                        CellSpec.text(GuiFormatters.formatIdLabel(group.getId(), group.getLabel())),
                        CellSpec.status(GuiFormatters.statusLabel(gStatus), gStatus),
                        CellSpec.right(GuiFormatters.formatPercent(gv.getValue())),
                        CellSpec.right(warnText),
                        CellSpec.text(instruction)
                ));

                if (group.getSensorSystems() != null) {
                    for (SensorSystem ss : group.getSensorSystems()) {
                        if (ss == null) {
                            continue;
                        }
                        SensorSystemValue ssv = sysById.get(ss.getId());
                        sysRows.add(List.of(
                                CellSpec.text(GuiFormatters.formatIdLabel(group.getId(), group.getLabel())),
                                CellSpec.text(GuiFormatters.formatIdLabel(ss.getId(), ss.getLabel())),
                                CellSpec.right(ssv != null ? GuiFormatters.formatPercent(ssv.getValue()) : "—")
                        ));
                    }
                }
            }
            body.append(tableCaption("Таблица " + (tableNo++) + " — Оценка состояния по группировкам датчиков"));
            body.append(buildTable(new int[]{2250, 1150, 1250, 1350, CONTENT_WIDTH_DXA - 6000}, groupRows));

            if (sysRows.size() > 1) {
                body.append(tableCaption("Таблица " + (tableNo++) + " — Детализация по системам датчиков"));
                body.append(buildTable(new int[]{3200, CONTENT_WIDTH_DXA - 4600, 1400}, sysRows));
            }
        } else {
            body.append(paragraph("Данные по группировкам датчиков отсутствуют.",
                    21, false, Align.LEFT, 40, 120, false));
        }

        // 4 Индикатор тренда и линейный прогноз
        body.append(sectionHeading("4 Индикатор тренда и линейный прогноз"));
        TrendValue trend = latest != null ? latest.trendValue() : null;
        List<List<CellSpec>> trendRows = new ArrayList<>();
        trendRows.add(List.of(CellSpec.header("Параметр прогноза"), CellSpec.header("Значение")));
        trendRows.add(List.of(
                CellSpec.text("Текущий индикатор тренда S"),
                CellSpec.rightBold(trend != null ? GuiFormatters.formatPercent(trend.getValue()) : "—")
        ));
        if (trendForecast.isPresent()) {
            GuiHistoryStore.LinearRegressionResult forecast = trendForecast.get();
            trendRows.add(List.of(
                    CellSpec.text("Линейная экстраполяция к " + GuiFormatters.formatDateTime(forecast.forecastEndTime())),
                    CellSpec.rightBold(GuiFormatters.formatPercentValue(forecast.forecastEndValue()))
            ));
            Optional<Instant> eta100 = GuiExporter.computeEtaTo100(trend, forecast);
            trendRows.add(List.of(
                    CellSpec.text("Ориентировочный срок достижения 100,0 %"),
                    CellSpec.center(eta100.map(GuiFormatters::formatDateTime)
                            .orElse("Рост до 100,0 % не прогнозируется"))
            ));
        } else {
            trendRows.add(List.of(
                    CellSpec.text("Линейная экстраполяция"),
                    CellSpec.text("Недостаточно точек для построения прогноза")
            ));
        }
        body.append(tableCaption("Таблица " + (tableNo++) + " — Параметры тренда и прогноза"));
        body.append(buildTable(new int[]{5100, CONTENT_WIDTH_DXA - 5100}, trendRows));

        // 5 Графические материалы
        int drawingId = 1;
        int figNo = 1;
        if (trendRelId != null || safetyRelId != null) {
            body.append(sectionHeading("5 Графические материалы"));
            if (trendRelId != null && trendImage != null) {
                body.append(drawingParagraph(trendRelId, trendImage.getWidth(), trendImage.getHeight(),
                        drawingId++, "TrendChart"));
                body.append(paragraph(
                        "Рисунок " + (figNo++) + " — Динамика индикатора тренда S и линейная экстраполяция",
                        20, false, Align.CENTER, 40, 140, false
                ));
            }
            if (safetyRelId != null && safetyImage != null) {
                body.append(drawingParagraph(safetyRelId, safetyImage.getWidth(), safetyImage.getHeight(),
                        drawingId++, "SafetyChart"));
                body.append(paragraph(
                        "Рисунок " + (figNo++) + " — Оценки безопасности R и выбранных группировок",
                        20, false, Align.CENTER, 40, 140, false
                ));
            }
        }

        // 6 Статистика за анализируемый период и 7 Хронология расчётных снимков
        if (!history.isEmpty()) {
            GuiExporter.IntervalStats stats = GuiExporter.computeIntervalStats(history);
            body.append(sectionHeading("6 Статистика за анализируемый период"));
            List<List<CellSpec>> statRows = new ArrayList<>();
            statRows.add(List.of(
                    CellSpec.header("Показатель"),
                    CellSpec.header("Минимум, %"),
                    CellSpec.header("Среднее, %"),
                    CellSpec.header("Максимум, %")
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
            body.append(tableCaption("Таблица " + (tableNo++) + " — Статистические показатели за интервал"));
            body.append(buildTable(new int[]{4555, 1600, 1600, 1600}, statRows));

            int start = Math.max(0, history.size() - GuiExporter.MAX_REPORT_HISTORY_ROWS);
            body.append(sectionHeading("7 Хронология расчётных снимков"));

            Map<Integer, String> groupCols = new LinkedHashMap<>();
            for (int i = start; i < history.size(); i++) {
                for (GuiHistoryStore.GroupPoint gp : history.get(i).groups().values()) {
                    groupCols.putIfAbsent(gp.id(), gp.label());
                }
            }

            List<List<CellSpec>> histRows = new ArrayList<>();
            List<CellSpec> header = new ArrayList<>();
            header.add(CellSpec.header("Дата и время"));
            header.add(CellSpec.header("R, %"));
            header.add(CellSpec.header("Оценка"));
            header.add(CellSpec.header("S, %"));
            for (Integer gid : groupCols.keySet()) {
                header.add(CellSpec.header("G" + gid + ", %"));
            }
            histRows.add(header);

            for (int i = start; i < history.size(); i++) {
                GuiHistoryStore.Snapshot snap = history.get(i);
                List<CellSpec> row = new ArrayList<>();
                row.add(CellSpec.center(GuiFormatters.formatDateTime(snap.time())));
                row.add(CellSpec.right(snap.safetyPercent() != null
                        ? GuiFormatters.formatPercentValue(snap.safetyPercent()) : "—"));
                row.add(CellSpec.status(GuiFormatters.statusLabel(snap.safetyStatus()), snap.safetyStatus()));
                row.add(CellSpec.right(snap.trendPercent() != null
                        ? GuiFormatters.formatPercentValue(snap.trendPercent()) : "—"));
                for (Integer gid : groupCols.keySet()) {
                    GuiHistoryStore.GroupPoint gp = snap.groups().get(gid);
                    row.add(CellSpec.right(gp != null ? GuiFormatters.formatPercentValue(gp.percent()) : "—"));
                }
                histRows.add(row);
            }

            body.append(tableCaption("Таблица " + (tableNo++) + " — Хронология расчётных снимков ("
                    + GuiExporter.formatHistoryWindowLabel(history.size()) + ")"));
            body.append(buildTable(computeHistoryColumnWidths(groupCols.size()), histRows));
        }

        // 8 Заключение
        body.append(sectionHeading("8 Заключение"));
        body.append(paragraph(
                GuiExporter.buildConclusionText(latest, trendForecast),
                21, false, Align.LEFT, 40, 200, true
        ));
        body.append(paragraph(
                "Ответственный оператор: ______________________ / ____________________ /",
                21, false, Align.LEFT, 120, 80, true
        ));
        body.append(paragraph(
                "Дата передачи отчёта: «____» ______________ 20___ г.",
                21, false, Align.LEFT, 0, 80, false
        ));

        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" "
                + "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" "
                + "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" "
                + "xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">\n"
                + "  <w:body>\n"
                + body
                + "    <w:sectPr>\n"
                + "      <w:footerReference w:type=\"default\" r:id=\"rIdF1\"/>\n"
                + "      <w:pgSz w:w=\"11906\" w:h=\"16838\"/>\n"
                + "      <w:pgMar w:top=\"1134\" w:right=\"850\" w:bottom=\"1134\" w:left=\"1701\" "
                + "w:header=\"450\" w:footer=\"567\" w:gutter=\"0\"/>\n"
                + "    </w:sectPr>\n"
                + "  </w:body>\n"
                + "</w:document>";
    }

    private static List<CellSpec> statRow(String name, GuiExporter.MetricStats ms) {
        return List.of(
                CellSpec.text(name),
                CellSpec.right(GuiFormatters.formatPercentValue(ms.min())),
                CellSpec.right(GuiFormatters.formatPercentValue(ms.avg())),
                CellSpec.right(GuiFormatters.formatPercentValue(ms.max()))
        );
    }

    private static int[] computeHistoryColumnWidths(int groupCount) {
        int colCount = 4 + groupCount;
        int[] widths = new int[colCount];
        widths[0] = 2150; // Дата и время
        widths[1] = 1000; // R
        widths[2] = 1350; // Оценка
        widths[3] = 1000; // S
        int fixed = widths[0] + widths[1] + widths[2] + widths[3];
        if (groupCount == 0) {
            widths[0] += CONTENT_WIDTH_DXA - fixed;
            return widths;
        }
        int remaining = CONTENT_WIDTH_DXA - fixed;
        int perGroup = Math.max(700, remaining / groupCount);
        int used = fixed;
        for (int i = 0; i < groupCount; i++) {
            widths[4 + i] = perGroup;
            used += perGroup;
        }
        widths[colCount - 1] += CONTENT_WIDTH_DXA - used;
        return widths;
    }

    private static String headerOrgParagraph(String text) {
        return "    <w:p>\n"
                + "      <w:pPr>"
                + "<w:spacing w:before=\"0\" w:after=\"100\"/>"
                + "<w:pBdr><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"6\" w:color=\"000000\"/></w:pBdr>"
                + "<w:jc w:val=\"center\"/>"
                + "</w:pPr>\n"
                + "      <w:r><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                + "<w:b/><w:color w:val=\"000000\"/><w:sz w:val=\"18\"/><w:szCs w:val=\"18\"/>"
                + "</w:rPr><w:t xml:space=\"preserve\">" + escapeXml(text) + "</w:t></w:r>\n"
                + "    </w:p>\n";
    }

    private static String sectionHeading(String title) {
        return "    <w:p>\n"
                + "      <w:pPr>"
                + "<w:keepNext/>"
                + "<w:spacing w:before=\"220\" w:after=\"80\"/>"
                + "<w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"4\" w:color=\"000000\"/></w:pBdr>"
                + "</w:pPr>\n"
                + "      <w:r><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                + "<w:b/><w:color w:val=\"000000\"/><w:sz w:val=\"24\"/><w:szCs w:val=\"24\"/></w:rPr>"
                + "<w:t>" + escapeXml(title) + "</w:t></w:r>\n"
                + "    </w:p>\n";
    }

    private static String tableCaption(String caption) {
        return paragraph(caption, 21, false, Align.LEFT, 100, 60, true);
    }

    private static String paragraph(
            String text,
            int halfPoints,
            boolean bold,
            Align align,
            int spaceBefore,
            int spaceAfter,
            boolean keepNext
    ) {
        return "    <w:p>\n"
                + "      <w:pPr>"
                + (keepNext ? "<w:keepNext/>" : "")
                + "<w:spacing w:before=\"" + spaceBefore + "\" w:after=\"" + spaceAfter + "\"/>"
                + "<w:jc w:val=\"" + align.wordVal + "\"/>"
                + "</w:pPr>\n"
                + "      <w:r><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                + (bold ? "<w:b/>" : "")
                + "<w:color w:val=\"000000\"/>"
                + "<w:sz w:val=\"" + halfPoints + "\"/><w:szCs w:val=\"" + halfPoints + "\"/>"
                + "</w:rPr><w:t xml:space=\"preserve\">" + escapeXml(text) + "</w:t></w:r>\n"
                + "    </w:p>\n";
    }

    private static String drawingParagraph(String relId, int imgW, int imgH, int id, String name) {
        long cx = IMAGE_WIDTH_EMU;
        long cy = Math.max(100000L, Math.round(IMAGE_WIDTH_EMU * ((double) imgH / Math.max(1, imgW))));
        return "    <w:p>\n"
                + "      <w:pPr><w:keepNext/><w:spacing w:before=\"60\" w:after=\"40\"/><w:jc w:val=\"center\"/></w:pPr>\n"
                + "      <w:r>\n"
                + "        <w:drawing>\n"
                + "          <wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">\n"
                + "            <wp:extent cx=\"" + cx + "\" cy=\"" + cy + "\"/>\n"
                + "            <wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>\n"
                + "            <wp:docPr id=\"" + id + "\" name=\"" + escapeXml(name) + "\"/>\n"
                + "            <wp:cNvGraphicFramePr>"
                + "<a:graphicFrameLocks noChangeAspect=\"1\"/>"
                + "</wp:cNvGraphicFramePr>\n"
                + "            <a:graphic>\n"
                + "              <a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">\n"
                + "                <pic:pic>\n"
                + "                  <pic:nvPicPr>"
                + "<pic:cNvPr id=\"" + id + "\" name=\"" + escapeXml(name) + ".png\"/>"
                + "<pic:cNvPicPr/>"
                + "</pic:nvPicPr>\n"
                + "                  <pic:blipFill>"
                + "<a:blip r:embed=\"" + escapeXml(relId) + "\"/>"
                + "<a:stretch><a:fillRect/></a:stretch>"
                + "</pic:blipFill>\n"
                + "                  <pic:spPr>"
                + "<a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></a:xfrm>"
                + "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom>"
                + "</pic:spPr>\n"
                + "                </pic:pic>\n"
                + "              </a:graphicData>\n"
                + "            </a:graphic>\n"
                + "          </wp:inline>\n"
                + "        </w:drawing>\n"
                + "      </w:r>\n"
                + "    </w:p>\n";
    }

    private static String buildTable(int[] colWidths, List<List<CellSpec>> rows) {
        int totalWidth = 0;
        for (int w : colWidths) {
            totalWidth += w;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("    <w:tbl>\n");
        sb.append("      <w:tblPr>\n");
        sb.append("        <w:tblW w:w=\"").append(totalWidth).append("\" w:type=\"dxa\"/>\n");
        sb.append("        <w:tblBorders>\n");
        sb.append("          <w:top w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("          <w:left w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("          <w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("          <w:right w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("          <w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("          <w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"000000\"/>\n");
        sb.append("        </w:tblBorders>\n");
        sb.append("        <w:tblLayout w:type=\"fixed\"/>\n");
        sb.append("        <w:tblCellMar>"
                + "<w:top w:w=\"70\" w:type=\"dxa\"/>"
                + "<w:left w:w=\"100\" w:type=\"dxa\"/>"
                + "<w:bottom w:w=\"70\" w:type=\"dxa\"/>"
                + "<w:right w:w=\"100\" w:type=\"dxa\"/>"
                + "</w:tblCellMar>\n");
        sb.append("      </w:tblPr>\n");

        sb.append("      <w:tblGrid>\n");
        for (int w : colWidths) {
            sb.append("        <w:gridCol w:w=\"").append(w).append("\"/>\n");
        }
        sb.append("      </w:tblGrid>\n");

        for (int rIdx = 0; rIdx < rows.size(); rIdx++) {
            List<CellSpec> row = rows.get(rIdx);
            boolean isHeader = (rIdx == 0);
            sb.append("      <w:tr>\n");
            sb.append("        <w:trPr><w:cantSplit/>").append(isHeader ? "<w:tblHeader/>" : "").append("</w:trPr>\n");
            for (int cIdx = 0; cIdx < colWidths.length; cIdx++) {
                CellSpec cell = cIdx < row.size() ? row.get(cIdx) : CellSpec.text("");
                int w = colWidths[cIdx];
                sb.append("        <w:tc>\n");
                sb.append("          <w:tcPr>\n");
                sb.append("            <w:tcW w:w=\"").append(w).append("\" w:type=\"dxa\"/>\n");
                if (isHeader) {
                    sb.append("            <w:tcBorders><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"000000\"/></w:tcBorders>\n");
                }
                sb.append("            <w:vAlign w:val=\"center\"/>\n");
                sb.append("          </w:tcPr>\n");
                sb.append("          <w:p>\n");
                sb.append("            <w:pPr><w:spacing w:before=\"0\" w:after=\"0\"/><w:jc w:val=\"")
                        .append(cell.align.wordVal).append("\"/></w:pPr>\n");
                sb.append("            <w:r><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>");
                if (cell.bold) {
                    sb.append("<w:b/>");
                }
                sb.append("<w:color w:val=\"000000\"/>");
                sb.append("<w:sz w:val=\"").append(cell.halfPoints)
                        .append("\"/><w:szCs w:val=\"").append(cell.halfPoints).append("\"/>");
                sb.append("</w:rPr><w:t xml:space=\"preserve\">")
                        .append(escapeXml(cell.text)).append("</w:t></w:r>\n");
                sb.append("          </w:p>\n");
                sb.append("        </w:tc>\n");
            }
            sb.append("      </w:tr>\n");
        }
        sb.append("    </w:tbl>\n");
        return sb.toString();
    }

    private static String buildContentTypesXml(boolean hasImages) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">\n"
                + "  <Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>\n"
                + "  <Default Extension=\"xml\" ContentType=\"application/xml\"/>\n"
                + (hasImages ? "  <Default Extension=\"png\" ContentType=\"image/png\"/>\n" : "")
                + "  <Override PartName=\"/word/document.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>\n"
                + "  <Override PartName=\"/word/styles.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>\n"
                + "  <Override PartName=\"/word/footer1.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml\"/>\n"
                + "</Types>";
    }

    private static String buildRootRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n"
                + "  <Relationship Id=\"rId1\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" "
                + "Target=\"word/document.xml\"/>\n"
                + "</Relationships>";
    }

    private static String buildStylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">\n"
                + "  <w:docDefaults>\n"
                + "    <w:rPrDefault><w:rPr>\n"
                + "      <w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>\n"
                + "      <w:sz w:val=\"20\"/><w:szCs w:val=\"20\"/>\n"
                + "      <w:color w:val=\"000000\"/>\n"
                + "    </w:rPr></w:rPrDefault>\n"
                + "  </w:docDefaults>\n"
                + "  <w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\">\n"
                + "    <w:name w:val=\"Normal\"/>\n"
                + "  </w:style>\n"
                + "</w:styles>";
    }

    private static String buildFooterXml() {
        String rPr = "<w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                + "<w:color w:val=\"333333\"/><w:sz w:val=\"17\"/><w:szCs w:val=\"17\"/></w:rPr>";
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<w:ftr xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">\n"
                + "  <w:p>\n"
                + "    <w:pPr>\n"
                + "      <w:pBdr><w:top w:val=\"single\" w:sz=\"4\" w:space=\"4\" w:color=\"000000\"/></w:pBdr>\n"
                + "      <w:tabs><w:tab w:val=\"right\" w:pos=\"" + CONTENT_WIDTH_DXA + "\"/></w:tabs>\n"
                + "      <w:spacing w:before=\"0\" w:after=\"0\"/>\n"
                + "    </w:pPr>\n"
                + "    <w:r>" + rPr + "<w:t xml:space=\"preserve\">Аналитический отчёт о техническом состоянии и безопасности моста</w:t></w:r>\n"
                + "    <w:r>" + rPr + "<w:tab/></w:r>\n"
                + "    <w:r>" + rPr + "<w:t xml:space=\"preserve\">Стр. </w:t></w:r>\n"
                + "    <w:fldSimple w:instr=\" PAGE \"><w:r>" + rPr + "<w:t>1</w:t></w:r></w:fldSimple>\n"
                + "    <w:r>" + rPr + "<w:t xml:space=\"preserve\"> из </w:t></w:r>\n"
                + "    <w:fldSimple w:instr=\" NUMPAGES \"><w:r>" + rPr + "<w:t>1</w:t></w:r></w:fldSimple>\n"
                + "  </w:p>\n"
                + "</w:ftr>";
    }

    private static byte[] encodePng(BufferedImage img) throws IOException {
        if (img == null) {
            return null;
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        byte[] bytes = baos.toByteArray();
        return bytes.length > 0 ? bytes : null;
    }

    private static void writeZipText(ZipOutputStream zos, String entryName, String content) throws IOException {
        writeZipBytes(zos, entryName, content.getBytes(StandardCharsets.UTF_8));
    }

    private static void writeZipBytes(ZipOutputStream zos, String entryName, byte[] data) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        zos.write(data);
        zos.closeEntry();
    }

    private static String escapeXml(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '<') {
                sb.append("&lt;");
            } else if (c == '>') {
                sb.append("&gt;");
            } else if (c == '&') {
                sb.append("&amp;");
            } else if (c == '"') {
                sb.append("&quot;");
            } else if (c == '\'') {
                sb.append("&apos;");
            } else if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private enum Align {
        LEFT("left"),
        CENTER("center"),
        RIGHT("right");

        final String wordVal;

        Align(String wordVal) {
            this.wordVal = wordVal;
        }
    }

    private record CellSpec(String text, boolean bold, Align align, int halfPoints) {
        static CellSpec header(String text) {
            return new CellSpec(text, true, Align.CENTER, 19);
        }

        static CellSpec text(String text) {
            return new CellSpec(text, false, Align.LEFT, 19);
        }

        static CellSpec center(String text) {
            return new CellSpec(text, false, Align.CENTER, 19);
        }

        static CellSpec right(String text) {
            return new CellSpec(text, false, Align.RIGHT, 19);
        }

        static CellSpec rightBold(String text) {
            return new CellSpec(text, true, Align.RIGHT, 19);
        }

        static CellSpec status(String text, SystemStatus status) {
            boolean strong = (status == SystemStatus.WARNING || status == SystemStatus.ALERT);
            return new CellSpec(text, strong, Align.CENTER, 19);
        }
    }
}
