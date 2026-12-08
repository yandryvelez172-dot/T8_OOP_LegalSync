package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Pure-Java PDF 1.4 document generator requiring zero external libraries.
 * Renders institutional headers, timestamps, generating user metadata,
 * word-wrapped tabular data with dynamic row heights, automatic multi-page
 * pagination, and summary totals boxes (SRS FR-009).
 *
 * @author CodeLex Team, ESPE
 */
public final class PdfReportExporter {

    private static final float PAGE_WIDTH = 842.0f;   // A4 Landscape width in pt
    private static final float PAGE_HEIGHT = 595.0f;  // A4 Landscape height in pt
    private static final float MARGIN_X = 24.0f;
    private static final float HEADER_BAND_HEIGHT = 60.0f;
    private static final float META_BAND_HEIGHT = 24.0f;
    private static final float FOOTER_SAFE_Y = 46.0f;

    private static final float HEADER_FONT_SIZE = 7.5f;
    private static final float HEADER_LINE_HEIGHT = 9.5f;
    private static final float DATA_FONT_SIZE = 7.2f;
    private static final float DATA_LINE_HEIGHT = 9.2f;
    private static final float CELL_PAD_X = 3.5f;
    private static final float CELL_PAD_Y = 4.5f;

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String WATERMARK_LOGO_CLASSPATH = "/ec/edu/espe/legalsync/view/logo_tja.png";
    private static final String WATERMARK_XOBJECT_NAME = "WatermarkLogo";
    private static final int WATERMARK_MAX_DIMENSION = 420;
    private static final double WATERMARK_INTENSITY = 0.12;

    private static volatile boolean watermarkLoadAttempted = false;
    private static volatile WatermarkImageAsset cachedWatermarkAsset = null;

    private PdfReportExporter() {
    }

    private static final class WatermarkImageAsset {

        private final byte[] jpegBytes;
        private final int width;
        private final int height;

        private WatermarkImageAsset(byte[] jpegBytes, int width, int height) {
            this.jpegBytes = jpegBytes;
            this.width = width;
            this.height = height;
        }
    }

    /**
     * Immutable key-value metadata section rendered as a two-column
     * word-wrapped grid inside a structured PDF document.
     */
    public static final class KeyValueSection {

        private final String title;
        private final List<String[]> entries;

        public KeyValueSection(String title, List<String[]> entries) {
            this.title = (title != null) ? title.trim() : "";
            this.entries = (entries != null)
                    ? Collections.unmodifiableList(new ArrayList<>(entries))
                    : Collections.emptyList();
        }

        public String getTitle() {
            return title;
        }

        public List<String[]> getEntries() {
            return entries;
        }
    }

    /**
     * Immutable tabular section rendered with a styled dark-navy header band
     * and word-wrapped data rows inside a structured PDF document.
     */
    public static final class TableSection {

        private final String title;
        private final String[] headers;
        private final List<String[]> rows;

        public TableSection(String title, String[] headers, List<String[]> rows) {
            this.title = (title != null) ? title.trim() : "";
            this.headers = (headers != null) ? headers.clone() : new String[0];
            this.rows = (rows != null)
                    ? Collections.unmodifiableList(new ArrayList<>(rows))
                    : Collections.emptyList();
        }

        public String getTitle() {
            return title;
        }

        public String[] getHeaders() {
            return headers.clone();
        }

        public List<String[]> getRows() {
            return rows;
        }
    }

    /**
     * Generates a valid PDF 1.4 tabular report at {@code outputPath}.
     *
     * @param outputPath target {@code .pdf} file path
     * @param reportTitle descriptive report title shown in the institutional header
     * @param generatedBy user name/email/role generating the report
     * @param headers column headers
     * @param rows data rows matching {@code headers.length}
     * @param summaryLines optional summary/totals lines printed at the end
     * @return resolved path to the generated PDF file
     * @throws PersistenceException if writing the PDF fails or arguments are invalid
     */
    public static Path exportTableToPdf(
            Path outputPath,
            String reportTitle,
            String generatedBy,
            String[] headers,
            List<String[]> rows,
            List<String> summaryLines) throws PersistenceException {

        if (outputPath == null) {
            throw new PersistenceException("ERR-PDF-PATH", "La ruta de destino del archivo PDF es obligatoria.");
        }
        if (headers == null || headers.length == 0) {
            throw new PersistenceException("ERR-PDF-HEADERS", "No existen columnas de tabla para exportar a PDF.");
        }

        String safeTitle = (reportTitle != null && !reportTitle.trim().isEmpty())
                ? reportTitle.trim() : "Reporte General de Sistema";
        String safeUser = (generatedBy != null && !generatedBy.trim().isEmpty())
                ? generatedBy.trim() : "Usuario del Sistema";
        List<String[]> safeRows = (rows != null) ? rows : Collections.emptyList();
        List<String> safeSummary = (summaryLines != null) ? summaryLines : Collections.emptyList();
        String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMATTER);

        float usableWidth = PAGE_WIDTH - (2.0f * MARGIN_X);
        float[] colWidths = computeColumnWidths(headers, safeRows, usableWidth);
        WatermarkImageAsset watermark = loadWatermarkAsset();

        List<String> pageStreams = buildPageStreams(
                safeTitle, safeUser, timestamp, headers, colWidths, safeRows, safeSummary, usableWidth, watermark);

        byte[] pdfBytes = assemblePdf14Document(pageStreams, watermark);

        try {
            Path parent = outputPath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            Files.write(outputPath, pdfBytes);
            return outputPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-PDF-WRITE",
                    "No se pudo escribir el archivo PDF en: " + outputPath, e);
        }
    }

    /**
     * Generates a structured pure-Java PDF 1.4 report combining corporate
     * header metadata, key-value detail sections, word-wrapped tables, and a
     * highlighted summary box with automatic multi-page pagination.
     *
     * @param outputPath target {@code .pdf} file path
     * @param reportTitle descriptive document title
     * @param generatedBy user name/email generating the PDF
     * @param metaRightLabel trailing metadata segment (e.g. case reference or count)
     * @param infoSections ordered key-value information blocks
     * @param tableSections ordered tabular sections
     * @param summaryTitle title for the closing summary box
     * @param summaryLines summary/totals lines shown at the end
     * @return resolved path to the generated PDF file
     * @throws PersistenceException if writing the PDF fails or arguments are invalid
     */
    public static Path exportStructuredPdf(
            Path outputPath,
            String reportTitle,
            String generatedBy,
            String metaRightLabel,
            List<KeyValueSection> infoSections,
            List<TableSection> tableSections,
            String summaryTitle,
            List<String> summaryLines) throws PersistenceException {

        if (outputPath == null) {
            throw new PersistenceException("ERR-PDF-PATH", "La ruta de destino del archivo PDF es obligatoria.");
        }

        String safeTitle = (reportTitle != null && !reportTitle.trim().isEmpty())
                ? reportTitle.trim() : "Reporte Oficial";
        String safeUser = (generatedBy != null && !generatedBy.trim().isEmpty())
                ? generatedBy.trim() : "Usuario del Sistema";
        String safeMetaRight = (metaRightLabel != null && !metaRightLabel.trim().isEmpty())
                ? metaRightLabel.trim() : "Documento Individual";
        List<KeyValueSection> safeInfo = (infoSections != null) ? infoSections : Collections.emptyList();
        List<TableSection> safeTables = (tableSections != null) ? tableSections : Collections.emptyList();
        String safeSummaryTitle = (summaryTitle != null && !summaryTitle.trim().isEmpty())
                ? summaryTitle.trim() : "Resumen Ejecutivo y Totales";
        List<String> safeSummary = (summaryLines != null) ? summaryLines : Collections.emptyList();
        String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMATTER);

        float usableWidth = PAGE_WIDTH - (2.0f * MARGIN_X);
        WatermarkImageAsset watermark = loadWatermarkAsset();
        List<String> pageStreams = buildStructuredPageStreams(
                safeTitle, safeUser, timestamp, safeMetaRight,
                safeInfo, safeTables, safeSummaryTitle, safeSummary, usableWidth, watermark);

        byte[] pdfBytes = assemblePdf14Document(pageStreams, watermark);
        try {
            Path parent = outputPath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            Files.write(outputPath, pdfBytes);
            return outputPath;
        } catch (IOException e) {
            throw new PersistenceException("ERR-PDF-WRITE",
                    "No se pudo escribir el archivo PDF en: " + outputPath, e);
        }
    }

    private static List<String> buildStructuredPageStreams(
            String reportTitle,
            String generatedBy,
            String timestamp,
            String metaRightLabel,
            List<KeyValueSection> infoSections,
            List<TableSection> tableSections,
            String summaryTitle,
            List<String> summaryLines,
            float usableWidth,
            WatermarkImageAsset watermark) {

        List<StringBuilder> pageBuffers = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        pageBuffers.add(current);

        float yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);

        final float kvFontSize = 8.0f;
        final float kvLineHeight = 10.4f;
        final float colGap = 14.0f;
        final float halfWidth = (usableWidth - colGap) / 2.0f;
        final float labelWidth = 102.0f;
        final float valueWidth = Math.max(80.0f, halfWidth - labelWidth - 8.0f);

        for (KeyValueSection section : infoSections) {
            if (section == null || section.getEntries().isEmpty()) {
                continue;
            }
            if (yCursor - 42.0f < FOOTER_SAFE_Y) {
                current = new StringBuilder();
                pageBuffers.add(current);
                yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);
            }
            yCursor = drawSectionBanner(current, yCursor, usableWidth, section.getTitle());

            List<String[]> entries = section.getEntries();
            for (int i = 0; i < entries.size(); i += 2) {
                String[] left = entries.get(i);
                String[] right = (i + 1 < entries.size()) ? entries.get(i + 1) : null;

                String leftLabel = (left != null && left.length > 0 && left[0] != null) ? left[0] : "";
                String leftVal = (left != null && left.length > 1 && left[1] != null) ? left[1] : "";
                String rightLabel = (right != null && right.length > 0 && right[0] != null) ? right[0] : "";
                String rightVal = (right != null && right.length > 1 && right[1] != null) ? right[1] : "";

                float effectiveLeftValWidth = (right == null) ? (usableWidth - labelWidth - 12.0f) : valueWidth;
                List<String> leftLines = wrapText(leftVal, effectiveLeftValWidth, kvFontSize, false);
                List<String> rightLines = (right != null)
                        ? wrapText(rightVal, valueWidth, kvFontSize, false)
                        : Collections.emptyList();

                int maxLines = Math.max(1, Math.max(leftLines.size(), rightLines.size()));
                float rowHeight = Math.max(16.0f, (maxLines * kvLineHeight) + 6.0f);

                if (yCursor - rowHeight < FOOTER_SAFE_Y) {
                    current = new StringBuilder();
                    pageBuffers.add(current);
                    yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);
                    yCursor = drawSectionBanner(current, yCursor, usableWidth, section.getTitle() + " (cont.)");
                }

                float rowBottomY = yCursor - rowHeight;
                current.append("0.89 0.90 0.93 RG 0.35 w ")
                       .append(fmt(MARGIN_X)).append(' ').append(fmt(rowBottomY)).append(" m ")
                       .append(fmt(MARGIN_X + usableWidth)).append(' ').append(fmt(rowBottomY)).append(" l S\n");

                float firstBaselineY = yCursor - 3.5f - kvFontSize;
                drawText(current, "/F2", kvFontSize, 0.20f, 0.24f, 0.32f,
                        MARGIN_X + 4.0f, firstBaselineY, truncateText(leftLabel, 24));
                for (int l = 0; l < leftLines.size(); l++) {
                    drawText(current, "/F1", kvFontSize, 0.12f, 0.14f, 0.18f,
                            MARGIN_X + labelWidth + 4.0f, firstBaselineY - (l * kvLineHeight), leftLines.get(l));
                }

                if (right != null) {
                    float rightStartX = MARGIN_X + halfWidth + colGap;
                    drawText(current, "/F2", kvFontSize, 0.20f, 0.24f, 0.32f,
                            rightStartX, firstBaselineY, truncateText(rightLabel, 24));
                    for (int l = 0; l < rightLines.size(); l++) {
                        drawText(current, "/F1", kvFontSize, 0.12f, 0.14f, 0.18f,
                                rightStartX + labelWidth, firstBaselineY - (l * kvLineHeight), rightLines.get(l));
                    }
                }
                yCursor = rowBottomY;
            }
            yCursor -= 10.0f;
        }

        for (TableSection table : tableSections) {
            if (table == null || table.getHeaders().length == 0) {
                continue;
            }
            String[] headers = table.getHeaders();
            List<String[]> rows = table.getRows();
            float[] colWidths = computeColumnWidths(headers, rows, usableWidth);

            if (yCursor - 64.0f < FOOTER_SAFE_Y) {
                current = new StringBuilder();
                pageBuffers.add(current);
                yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);
            }
            if (!table.getTitle().isEmpty()) {
                yCursor = drawSectionBanner(current, yCursor, usableWidth, table.getTitle());
            }
            yCursor = drawTableHeaderBand(current, yCursor, headers, colWidths, usableWidth);

            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                String[] rowValues = rows.get(rowIndex);
                List<List<String>> wrappedCells = wrapRowCells(rowValues, colWidths, DATA_FONT_SIZE, false);
                int maxLines = 1;
                for (List<String> cellLines : wrappedCells) {
                    maxLines = Math.max(maxLines, cellLines.size());
                }
                float dynamicRowHeight = Math.max(18.0f, (maxLines * DATA_LINE_HEIGHT) + (2.0f * CELL_PAD_Y));

                if (yCursor - dynamicRowHeight < FOOTER_SAFE_Y) {
                    current = new StringBuilder();
                    pageBuffers.add(current);
                    yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);
                    if (!table.getTitle().isEmpty()) {
                        yCursor = drawSectionBanner(current, yCursor, usableWidth, table.getTitle() + " (cont.)");
                    }
                    yCursor = drawTableHeaderBand(current, yCursor, headers, colWidths, usableWidth);
                }

                drawDataRow(current, yCursor, dynamicRowHeight, colWidths, rowValues, wrappedCells,
                        (rowIndex % 2) == 1, usableWidth);
                yCursor -= dynamicRowHeight;
            }
            yCursor -= 10.0f;
        }

        if (!summaryLines.isEmpty()) {
            List<String> wrappedSummary = new ArrayList<>();
            float summaryTextWidth = usableWidth - 24.0f;
            for (String line : summaryLines) {
                wrappedSummary.addAll(wrapText(line, summaryTextWidth, 8.5f, false));
            }
            float summaryBoxHeight = 24.0f + (wrappedSummary.size() * 13.5f) + 8.0f;
            if (yCursor - summaryBoxHeight - 8.0f < FOOTER_SAFE_Y) {
                current = new StringBuilder();
                pageBuffers.add(current);
                yCursor = startHeaderOnlyWithMeta(current, reportTitle, generatedBy, timestamp, metaRightLabel, watermark);
            }
            drawSummaryBoxWithTitle(current, yCursor - 6.0f, summaryBoxHeight, usableWidth,
                    summaryTitle, wrappedSummary);
        }

        int totalPages = pageBuffers.size();
        List<String> finalizedStreams = new ArrayList<>(totalPages);
        for (int i = 0; i < totalPages; i++) {
            StringBuilder buf = pageBuffers.get(i);
            drawFooter(buf, i + 1, totalPages, usableWidth);
            finalizedStreams.add(buf.toString());
        }
        return finalizedStreams;
    }

    private static float drawSectionBanner(StringBuilder sb, float topY, float usableWidth, String title) {
        float bannerHeight = 19.0f;
        float bottomY = topY - bannerHeight;

        sb.append("0.935 0.945 0.965 rg\n");
        sb.append(fmt(MARGIN_X)).append(' ').append(fmt(bottomY)).append(' ')
          .append(fmt(usableWidth)).append(' ').append(fmt(bannerHeight)).append(" re f\n");

        // Gold left accent bar
        sb.append("0.831 0.686 0.216 rg\n");
        sb.append(fmt(MARGIN_X)).append(' ').append(fmt(bottomY)).append(" 3.5 ")
          .append(fmt(bannerHeight)).append(" re f\n");

        drawText(sb, "/F2", 9.0f, 0.106f, 0.165f, 0.290f,
                MARGIN_X + 10.0f, bottomY + 6.0f, truncateText(title, 100));

        return bottomY - 2.0f;
    }

    private static List<String> buildPageStreams(
            String reportTitle,
            String generatedBy,
            String timestamp,
            String[] headers,
            float[] colWidths,
            List<String[]> rows,
            List<String> summaryLines,
            float usableWidth,
            WatermarkImageAsset watermark) {

        List<StringBuilder> pageBuffers = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        pageBuffers.add(current);

        float yCursor = startNewPage(current, reportTitle, generatedBy, timestamp, rows.size(),
                headers, colWidths, usableWidth, watermark);

        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            String[] rowValues = rows.get(rowIndex);
            List<List<String>> wrappedCells = wrapRowCells(rowValues, colWidths, DATA_FONT_SIZE, false);
            int maxLines = 1;
            for (List<String> cellLines : wrappedCells) {
                maxLines = Math.max(maxLines, cellLines.size());
            }
            float dynamicRowHeight = Math.max(18.0f, (maxLines * DATA_LINE_HEIGHT) + (2.0f * CELL_PAD_Y));

            if (yCursor - dynamicRowHeight < FOOTER_SAFE_Y) {
                current = new StringBuilder();
                pageBuffers.add(current);
                yCursor = startNewPage(current, reportTitle, generatedBy, timestamp, rows.size(),
                        headers, colWidths, usableWidth, watermark);
            }

            drawDataRow(current, yCursor, dynamicRowHeight, colWidths, rowValues, wrappedCells,
                    (rowIndex % 2) == 1, usableWidth);
            yCursor -= dynamicRowHeight;
        }

        if (!summaryLines.isEmpty()) {
            List<String> wrappedSummary = new ArrayList<>();
            float summaryTextWidth = usableWidth - 24.0f;
            for (String line : summaryLines) {
                wrappedSummary.addAll(wrapText(line, summaryTextWidth, 8.5f, false));
            }
            float summaryBoxHeight = 24.0f + (wrappedSummary.size() * 13.5f) + 8.0f;
            if (yCursor - summaryBoxHeight - 10.0f < FOOTER_SAFE_Y) {
                current = new StringBuilder();
                pageBuffers.add(current);
                yCursor = startHeaderOnly(current, reportTitle, generatedBy, timestamp, rows.size(), watermark);
            }
            drawSummaryBox(current, yCursor - 10.0f, summaryBoxHeight, usableWidth, wrappedSummary);
        }

        int totalPages = pageBuffers.size();
        List<String> finalizedStreams = new ArrayList<>(totalPages);
        for (int i = 0; i < totalPages; i++) {
            StringBuilder buf = pageBuffers.get(i);
            drawFooter(buf, i + 1, totalPages, usableWidth);
            finalizedStreams.add(buf.toString());
        }
        return finalizedStreams;
    }

    private static float startHeaderOnly(
            StringBuilder sb,
            String reportTitle,
            String generatedBy,
            String timestamp,
            int totalRecords,
            WatermarkImageAsset watermark) {
        return startHeaderOnlyWithMeta(sb, reportTitle, generatedBy, timestamp,
                "Total de registros: " + totalRecords, watermark);
    }

    private static float startHeaderOnlyWithMeta(
            StringBuilder sb,
            String reportTitle,
            String generatedBy,
            String timestamp,
            String metaRightSegment,
            WatermarkImageAsset watermark) {

        appendPageWatermark(sb, watermark);

        float headerBottomY = PAGE_HEIGHT - HEADER_BAND_HEIGHT;

        // Executive dark banner (#181A1F)
        sb.append("0.094 0.102 0.122 rg\n");
        sb.append(fmt(0)).append(' ').append(fmt(headerBottomY)).append(' ')
          .append(fmt(PAGE_WIDTH)).append(' ').append(fmt(HEADER_BAND_HEIGHT)).append(" re f\n");

        // Gold accent stripe (#D4AF37)
        sb.append("0.831 0.686 0.216 rg\n");
        sb.append(fmt(0)).append(' ').append(fmt(headerBottomY)).append(' ')
          .append(fmt(PAGE_WIDTH)).append(" 3.0 re f\n");

        // Header title (left)
        drawText(sb, "/F2", 15.0f, 0.831f, 0.686f, 0.216f,
                MARGIN_X, PAGE_HEIGHT - 26.0f, "LegalSync — Reporte Oficial");
        drawText(sb, "/F1", 10.5f, 0.925f, 0.937f, 0.957f,
                MARGIN_X, PAGE_HEIGHT - 44.0f, truncateText(reportTitle, 95));

        // Firm label (right)
        String firmLabel = "Torres Jiménez & Asociados — Gestión Legal";
        float firmWidth = estimateTextWidth(firmLabel, 9.5f, true);
        float firmX = Math.max(MARGIN_X + 340.0f, PAGE_WIDTH - MARGIN_X - firmWidth);
        drawText(sb, "/F2", 9.5f, 0.831f, 0.686f, 0.216f, firmX, PAGE_HEIGHT - 26.0f, firmLabel);

        // Metadata strip (full width, no unnecessary truncation)
        float metaY = headerBottomY - 16.0f;
        String meta = "Generado: " + timestamp
                + "   |   Usuario: " + truncateText(generatedBy, 90)
                + "   |   " + truncateText(metaRightSegment, 55);
        drawText(sb, "/F1", 8.5f, 0.25f, 0.29f, 0.36f, MARGIN_X, metaY, meta);

        // Subtle divider line below metadata
        float lineY = headerBottomY - META_BAND_HEIGHT;
        sb.append("0.80 0.82 0.86 RG 0.6 w ")
          .append(fmt(MARGIN_X)).append(' ').append(fmt(lineY)).append(" m ")
          .append(fmt(PAGE_WIDTH - MARGIN_X)).append(' ').append(fmt(lineY)).append(" l S\n");

        return lineY - 8.0f;
    }

    private static float startNewPage(
            StringBuilder sb,
            String reportTitle,
            String generatedBy,
            String timestamp,
            int totalRecords,
            String[] headers,
            float[] colWidths,
            float usableWidth,
            WatermarkImageAsset watermark) {

        float cursorY = startHeaderOnly(sb, reportTitle, generatedBy, timestamp, totalRecords, watermark);
        return drawTableHeaderBand(sb, cursorY, headers, colWidths, usableWidth);
    }

    private static float drawTableHeaderBand(
            StringBuilder sb,
            float headerTop,
            String[] headers,
            float[] colWidths,
            float usableWidth) {

        List<List<String>> wrappedHeaders = wrapRowCells(headers, colWidths, HEADER_FONT_SIZE, true);
        int maxHeaderLines = 1;
        for (List<String> lines : wrappedHeaders) {
            maxHeaderLines = Math.max(maxHeaderLines, lines.size());
        }
        float tableHeaderHeight = Math.max(22.0f, (maxHeaderLines * HEADER_LINE_HEIGHT) + (2.0f * CELL_PAD_Y));

        // Table header band (#1B2A4A)
        float headerBottom = headerTop - tableHeaderHeight;
        sb.append("0.106 0.165 0.290 rg\n");
        sb.append(fmt(MARGIN_X)).append(' ').append(fmt(headerBottom)).append(' ')
          .append(fmt(usableWidth)).append(' ').append(fmt(tableHeaderHeight)).append(" re f\n");

        float x = MARGIN_X;
        for (int c = 0; c < headers.length; c++) {
            float colW = colWidths[c];
            List<String> lines = wrappedHeaders.get(c);
            float blockHeight = lines.size() * HEADER_LINE_HEIGHT;
            float firstBaselineY = headerTop - ((tableHeaderHeight - blockHeight) / 2.0f) - HEADER_FONT_SIZE + 1.0f;
            for (int l = 0; l < lines.size(); l++) {
                float lineY = firstBaselineY - (l * HEADER_LINE_HEIGHT);
                drawText(sb, "/F2", HEADER_FONT_SIZE, 0.831f, 0.686f, 0.216f, x + CELL_PAD_X, lineY, lines.get(l));
            }
            x += colW;
        }

        return headerBottom;
    }

    private static void drawDataRow(
            StringBuilder sb,
            float rowTopY,
            float rowHeight,
            float[] colWidths,
            String[] rowValues,
            List<List<String>> wrappedCells,
            boolean alternateRow,
            float usableWidth) {

        float rowBottomY = rowTopY - rowHeight;
        if (alternateRow) {
            sb.append("0.955 0.965 0.980 rg\n");
            sb.append(fmt(MARGIN_X)).append(' ').append(fmt(rowBottomY)).append(' ')
              .append(fmt(usableWidth)).append(' ').append(fmt(rowHeight)).append(" re f\n");
        }

        // Bottom row grid line
        sb.append("0.84 0.86 0.90 RG 0.4 w ")
          .append(fmt(MARGIN_X)).append(' ').append(fmt(rowBottomY)).append(" m ")
          .append(fmt(MARGIN_X + usableWidth)).append(' ').append(fmt(rowBottomY)).append(" l S\n");

        float x = MARGIN_X;
        for (int c = 0; c < colWidths.length; c++) {
            float colW = colWidths[c];
            String raw = (rowValues != null && c < rowValues.length && rowValues[c] != null) ? rowValues[c] : "";

            float r = 0.12f;
            float g = 0.14f;
            float b = 0.18f;
            String fontRef = "/F1";
            String upper = raw.trim().toUpperCase(Locale.ROOT);
            if ("ACTIVO".equals(upper) || "PAGADO".equals(upper)
                    || "PAGADO EN SU TOTALIDAD".equals(upper) || "COMPLETADA".equals(upper)) {
                r = 0.08f; g = 0.48f; b = 0.24f;
                fontRef = "/F2";
            } else if ("PENDIENTE".equals(upper) || "ALTA".equals(upper)) {
                r = 0.76f; g = 0.44f; b = 0.04f;
                fontRef = "/F2";
            } else if ("VENCIDA".equals(upper)) {
                r = 0.72f; g = 0.11f; b = 0.11f;
                fontRef = "/F2";
            } else if ("PASIVO".equals(upper)) {
                r = 0.38f; g = 0.42f; b = 0.48f;
                fontRef = "/F2";
            }

            List<String> lines = wrappedCells.get(c);
            float firstBaselineY = rowTopY - CELL_PAD_Y - DATA_FONT_SIZE;
            for (int l = 0; l < lines.size(); l++) {
                float lineY = firstBaselineY - (l * DATA_LINE_HEIGHT);
                drawText(sb, fontRef, DATA_FONT_SIZE, r, g, b, x + CELL_PAD_X, lineY, lines.get(l));
            }
            x += colW;
        }
    }

    private static void drawSummaryBox(
            StringBuilder sb,
            float boxTopY,
            float boxHeight,
            float usableWidth,
            List<String> summaryLines) {
        drawSummaryBoxWithTitle(sb, boxTopY, boxHeight, usableWidth,
                "Resumen Ejecutivo y Totales", summaryLines);
    }

    private static void drawSummaryBoxWithTitle(
            StringBuilder sb,
            float boxTopY,
            float boxHeight,
            float usableWidth,
            String boxTitle,
            List<String> summaryLines) {

        float boxBottomY = boxTopY - boxHeight;

        sb.append("0.96 0.97 0.98 rg\n");
        sb.append(fmt(MARGIN_X)).append(' ').append(fmt(boxBottomY)).append(' ')
          .append(fmt(usableWidth)).append(' ').append(fmt(boxHeight)).append(" re f\n");

        sb.append("0.831 0.686 0.216 RG 1.0 w ")
          .append(fmt(MARGIN_X)).append(' ').append(fmt(boxBottomY)).append(' ')
          .append(fmt(usableWidth)).append(' ').append(fmt(boxHeight)).append(" re S\n");

        float textY = boxTopY - 16.0f;
        drawText(sb, "/F2", 9.0f, 0.106f, 0.165f, 0.290f,
                MARGIN_X + 10.0f, textY, boxTitle);
        textY -= 15.0f;

        for (String line : summaryLines) {
            drawText(sb, "/F1", 8.5f, 0.14f, 0.16f, 0.20f,
                    MARGIN_X + 12.0f, textY, line);
            textY -= 13.5f;
        }
    }

    private static void drawFooter(StringBuilder sb, int pageNumber, int totalPages, float usableWidth) {
        float lineY = 34.0f;
        sb.append("0.80 0.82 0.86 RG 0.5 w ")
          .append(fmt(MARGIN_X)).append(' ').append(fmt(lineY)).append(" m ")
          .append(fmt(MARGIN_X + usableWidth)).append(' ').append(fmt(lineY)).append(" l S\n");

        drawText(sb, "/F1", 8.0f, 0.38f, 0.42f, 0.48f,
                MARGIN_X, 22.0f, "LegalSync — Documento Oficial Generado Automáticamente");

        String pageLabel = "Página " + pageNumber + " de " + totalPages;
        float pageX = PAGE_WIDTH - MARGIN_X - estimateTextWidth(pageLabel, 8.0f, true);
        drawText(sb, "/F2", 8.0f, 0.20f, 0.24f, 0.30f, pageX, 22.0f, pageLabel);
    }

    private static void drawText(StringBuilder sb, String fontRef, float fontSize,
            float r, float g, float b, float x, float y, String text) {
        sb.append("BT ")
          .append(fontRef).append(' ').append(fmt(fontSize)).append(" Tf ")
          .append(fmt3(r)).append(' ').append(fmt3(g)).append(' ').append(fmt3(b)).append(" rg ")
          .append(fmt(x)).append(' ').append(fmt(y)).append(" Td (")
          .append(escapePdfLiteral(text)).append(") Tj ET\n");
    }

    private static float[] computeColumnWidths(String[] headers, List<String[]> rows, float usableWidth) {
        int colCount = headers.length;
        float[] minWidths = new float[colCount];
        float[] flexWeights = new float[colCount];
        float totalMin = 0.0f;
        float totalFlex = 0.0f;

        for (int c = 0; c < colCount; c++) {
            String header = (headers[c] != null) ? headers[c].trim() : "";
            String lower = header.toLowerCase(Locale.ROOT);

            int maxDataLen = header.length();
            for (String[] row : rows) {
                if (row != null && c < row.length && row[c] != null) {
                    maxDataLen = Math.max(maxDataLen, row[c].trim().length());
                }
            }

            float minW;
            float flexW;
            if (lower.equals("id") || lower.startsWith("id ")) {
                minW = 28.0f;
                flexW = 0.5f;
            } else if (lower.contains("prioridad")) {
                minW = 44.0f;
                flexW = 1.0f;
            } else if (lower.equals("estado")) {
                minW = 48.0f;
                flexW = 1.2f;
            } else if (lower.contains("fecha")) {
                minW = 54.0f;
                flexW = 1.5f;
            } else if (lower.contains("código") || lower.contains("codigo") || lower.contains("juicio")) {
                minW = 74.0f;
                flexW = 3.0f;
            } else if (lower.contains("deuda") || lower.contains("monto")
                    || lower.contains("total") || lower.contains("pagado") || lower.contains("facturado")) {
                minW = 58.0f;
                flexW = 2.5f;
            } else if (lower.contains("abogado")) {
                minW = 72.0f;
                flexW = Math.max(10.0f, Math.min(32.0f, maxDataLen));
            } else {
                minW = 48.0f;
                flexW = Math.max(6.0f, Math.min(28.0f, maxDataLen));
            }

            minWidths[c] = minW;
            flexWeights[c] = flexW;
            totalMin += minW;
            totalFlex += flexW;
        }

        float[] widths = new float[colCount];
        if (totalMin >= usableWidth) {
            for (int c = 0; c < colCount; c++) {
                widths[c] = (minWidths[c] / totalMin) * usableWidth;
            }
            return widths;
        }

        float extraWidth = usableWidth - totalMin;
        for (int c = 0; c < colCount; c++) {
            widths[c] = minWidths[c] + ((flexWeights[c] / totalFlex) * extraWidth);
        }
        return widths;
    }

    private static List<List<String>> wrapRowCells(
            String[] values, float[] colWidths, float fontSize, boolean bold) {
        List<List<String>> wrapped = new ArrayList<>(colWidths.length);
        for (int c = 0; c < colWidths.length; c++) {
            String raw = (values != null && c < values.length && values[c] != null) ? values[c] : "";
            float maxTextWidth = Math.max(12.0f, colWidths[c] - (2.0f * CELL_PAD_X));
            wrapped.add(wrapText(raw, maxTextWidth, fontSize, bold));
        }
        return wrapped;
    }

    private static List<String> wrapText(String text, float maxWidthPt, float fontSize, boolean bold) {
        List<String> lines = new ArrayList<>();
        if (text == null) {
            lines.add("");
            return lines;
        }
        String normalized = text.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        if (normalized.isEmpty()) {
            lines.add("");
            return lines;
        }
        if (estimateTextWidth(normalized, fontSize, bold) <= maxWidthPt) {
            lines.add(normalized);
            return lines;
        }

        String[] words = normalized.split("\\s+");
        StringBuilder currentLine = new StringBuilder();

        for (String word : words) {
            if (currentLine.length() == 0) {
                if (estimateTextWidth(word, fontSize, bold) <= maxWidthPt) {
                    currentLine.append(word);
                } else {
                    appendSplitWord(lines, currentLine, word, maxWidthPt, fontSize, bold);
                }
            } else {
                String candidate = currentLine + " " + word;
                if (estimateTextWidth(candidate, fontSize, bold) <= maxWidthPt) {
                    currentLine.append(' ').append(word);
                } else {
                    lines.add(currentLine.toString());
                    currentLine.setLength(0);
                    if (estimateTextWidth(word, fontSize, bold) <= maxWidthPt) {
                        currentLine.append(word);
                    } else {
                        appendSplitWord(lines, currentLine, word, maxWidthPt, fontSize, bold);
                    }
                }
            }
        }

        if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
        }
        if (lines.isEmpty()) {
            lines.add("");
        }
        return lines;
    }

    private static void appendSplitWord(
            List<String> lines,
            StringBuilder currentLine,
            String word,
            float maxWidthPt,
            float fontSize,
            boolean bold) {
        StringBuilder chunk = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            String candidate = chunk.toString() + ch;
            if (chunk.length() > 0 && estimateTextWidth(candidate, fontSize, bold) > maxWidthPt) {
                lines.add(chunk.toString());
                chunk.setLength(0);
            }
            chunk.append(ch);
        }
        currentLine.append(chunk);
    }

    private static float estimateTextWidth(String text, float fontSize, boolean bold) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        float units = 0.0f;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ' ' || ch == '.' || ch == ',' || ch == ':' || ch == ';' || ch == '!' || ch == '|') {
                units += 0.28f;
            } else if (ch == 'i' || ch == 'l' || ch == 'I' || ch == 'j' || ch == 't' || ch == 'f'
                    || ch == 'r' || ch == '-' || ch == '/' || ch == '(' || ch == ')') {
                units += 0.34f;
            } else if (ch == 'm' || ch == 'w' || ch == 'M' || ch == 'W' || ch == '@' || ch == '%') {
                units += 0.82f;
            } else if (Character.isUpperCase(ch)) {
                units += 0.66f;
            } else {
                units += 0.54f;
            }
        }
        float boldFactor = bold ? 1.07f : 1.0f;
        return units * fontSize * boldFactor;
    }

    private static String truncateText(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        String normalized = text.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        if (normalized.length() <= maxChars) {
            return normalized;
        }
        if (maxChars <= 3) {
            return normalized.substring(0, Math.max(0, maxChars));
        }
        return normalized.substring(0, maxChars - 3) + "...";
    }

    private static String escapePdfLiteral(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '—' || ch == '–') {
                ch = '-';
            } else if (ch == '•') {
                ch = '*';
            } else if (ch == '“' || ch == '”') {
                ch = '"';
            } else if (ch == '‘' || ch == '’') {
                ch = '\'';
            } else if (ch > 0xFF) {
                ch = '?';
            }

            if (ch == '\\') {
                out.append("\\\\");
            } else if (ch == '(') {
                out.append("\\(");
            } else if (ch == ')') {
                out.append("\\)");
            } else if (ch >= 0x20) {
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static void appendPageWatermark(StringBuilder sb, WatermarkImageAsset watermark) {
        if (watermark == null || watermark.width <= 0 || watermark.height <= 0) {
            return;
        }
        float bodyHeight = Math.max(100.0f, PAGE_HEIGHT - HEADER_BAND_HEIGHT - FOOTER_SAFE_Y);
        float maxBoxW = PAGE_WIDTH * 0.44f;
        float maxBoxH = bodyHeight * 0.68f;
        float scale = Math.min(maxBoxW / watermark.width, maxBoxH / watermark.height);
        float drawW = watermark.width * scale;
        float drawH = watermark.height * scale;
        float drawX = (PAGE_WIDTH - drawW) / 2.0f;
        float drawY = FOOTER_SAFE_Y + ((bodyHeight - drawH) / 2.0f);
        sb.append("q ")
          .append(fmt(drawW)).append(" 0 0 ").append(fmt(drawH)).append(' ')
          .append(fmt(drawX)).append(' ').append(fmt(drawY)).append(" cm /")
          .append(WATERMARK_XOBJECT_NAME).append(" Do Q\n");
    }

    private static WatermarkImageAsset loadWatermarkAsset() {
        if (watermarkLoadAttempted) {
            return cachedWatermarkAsset;
        }
        synchronized (PdfReportExporter.class) {
            if (watermarkLoadAttempted) {
                return cachedWatermarkAsset;
            }
            watermarkLoadAttempted = true;
            BufferedImage rawImage = null;
            try (InputStream stream = PdfReportExporter.class.getResourceAsStream(WATERMARK_LOGO_CLASSPATH)) {
                if (stream != null) {
                    rawImage = ImageIO.read(stream);
                }
            } catch (Exception ignored) {
                rawImage = null;
            }
            if (rawImage == null) {
                Path fallbackPath = Path.of("src", "ec", "edu", "espe", "legalsync", "view", "logo_tja.png");
                if (Files.exists(fallbackPath)) {
                    try {
                        rawImage = ImageIO.read(fallbackPath.toFile());
                    } catch (Exception ignored) {
                        rawImage = null;
                    }
                }
            }
            if (rawImage != null && rawImage.getWidth() > 0 && rawImage.getHeight() > 0) {
                cachedWatermarkAsset = buildShadedRgbJpegWatermark(rawImage);
            }
            return cachedWatermarkAsset;
        }
    }

    private static WatermarkImageAsset buildShadedRgbJpegWatermark(BufferedImage rawImage) {
        try {
            int pixel00 = rawImage.getRGB(0, 0);
            int bgR = (pixel00 >> 16) & 0xFF;
            int bgG = (pixel00 >> 8) & 0xFF;
            int bgB = pixel00 & 0xFF;

            BufferedImage cropped = cropToArtworkBounds(rawImage, bgR, bgG, bgB);
            BufferedImage scaled = scaleDownProgressive(cropped, WATERMARK_MAX_DIMENSION);
            int w = scaled.getWidth();
            int h = scaled.getHeight();

            final double lowDist = 12.0;
            final double highDist = 48.0;
            final double span = highDist - lowDist;

            BufferedImage rgbWatermark = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = scaled.getRGB(x, y);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;

                    double dr = r - bgR;
                    double dg = g - bgG;
                    double db = b - bgB;
                    double dist = Math.sqrt(dr * dr + dg * dg + db * db);

                    double mask;
                    if (dist <= lowDist) {
                        mask = 0.0;
                    } else if (dist >= highDist) {
                        mask = 1.0;
                    } else {
                        double t = (dist - lowDist) / span;
                        mask = t * t * (3.0 - 2.0 * t);
                    }

                    double alpha = mask * WATERMARK_INTENSITY;
                    double inkR = 55.0 + ((r / 255.0) * 55.0);
                    double inkG = 50.0 + ((g / 255.0) * 50.0);
                    double inkB = 45.0 + ((b / 255.0) * 35.0);

                    int outR = clampByte(Math.round((255.0 * (1.0 - alpha)) + (inkR * alpha)));
                    int outG = clampByte(Math.round((255.0 * (1.0 - alpha)) + (inkG * alpha)));
                    int outB = clampByte(Math.round((255.0 * (1.0 - alpha)) + (inkB * alpha)));
                    rgbWatermark.setRGB(x, y, (outR << 16) | (outG << 8) | outB);
                }
            }

            ByteArrayOutputStream jpegOut = new ByteArrayOutputStream(16384);
            if (!ImageIO.write(rgbWatermark, "jpg", jpegOut)) {
                return null;
            }
            byte[] bytes = jpegOut.toByteArray();
            return bytes.length > 0 ? new WatermarkImageAsset(bytes, w, h) : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static BufferedImage cropToArtworkBounds(BufferedImage src, int bgR, int bgG, int bgB) {
        int w = src.getWidth();
        int h = src.getHeight();
        int minX = w;
        int minY = h;
        int maxX = -1;
        int maxY = -1;
        int stride = (w > 600 || h > 600) ? 4 : 1;

        for (int y = 0; y < h; y += stride) {
            for (int x = 0; x < w; x += stride) {
                int rgb = src.getRGB(x, y);
                int dr = ((rgb >> 16) & 0xFF) - bgR;
                int dg = ((rgb >> 8) & 0xFF) - bgG;
                int db = (rgb & 0xFF) - bgB;
                if ((dr * dr + dg * dg + db * db) > 324) {
                    if (x < minX) {
                        minX = x;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                    if (x > maxX) {
                        maxX = x;
                    }
                    if (y > maxY) {
                        maxY = y;
                    }
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            return src;
        }
        int pad = Math.max(8, stride * 2);
        int cropX = Math.max(0, minX - pad);
        int cropY = Math.max(0, minY - pad);
        int cropW = Math.min(w - cropX, (maxX - minX) + 1 + (2 * pad));
        int cropH = Math.min(h - cropY, (maxY - minY) + 1 + (2 * pad));
        return src.getSubimage(cropX, cropY, cropW, cropH);
    }

    private static BufferedImage scaleDownProgressive(BufferedImage src, int maxDim) {
        double ratio = Math.min((double) maxDim / src.getWidth(), (double) maxDim / src.getHeight());
        int targetW = Math.max(1, (int) Math.round(src.getWidth() * ratio));
        int targetH = Math.max(1, (int) Math.round(src.getHeight() * ratio));

        BufferedImage current = src;
        int curW = src.getWidth();
        int curH = src.getHeight();
        while (curW > targetW * 2 || curH > targetH * 2) {
            if (curW > targetW * 2) {
                curW = Math.max(targetW, curW / 2);
            }
            if (curH > targetH * 2) {
                curH = Math.max(targetH, curH / 2);
            }
            current = renderScaledRgbStep(current, curW, curH);
        }
        if (curW != targetW || curH != targetH || current == src) {
            current = renderScaledRgbStep(current, targetW, targetH);
        }
        return current;
    }

    private static BufferedImage renderScaledRgbStep(BufferedImage source, int width, int height) {
        BufferedImage dest = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = dest.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(source, 0, 0, width, height, null);
        } finally {
            g2.dispose();
        }
        return dest;
    }

    private static int clampByte(long value) {
        if (value < 0) {
            return 0;
        }
        return (value > 255) ? 255 : (int) value;
    }

    private static byte[] assemblePdf14Document(List<String> pageStreams, WatermarkImageAsset watermark) {
        int pageCount = pageStreams.size();
        boolean hasWatermark = watermark != null && watermark.jpegBytes != null && watermark.jpegBytes.length > 0;
        int watermarkObjId = hasWatermark ? 5 : -1;
        int firstPageObjId = hasWatermark ? 6 : 5;
        int totalObjects = (firstPageObjId - 1) + (pageCount * 2);
        List<Integer> offsets = new ArrayList<>(totalObjects);
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);

        writeLatin1(out, "%PDF-1.4\n");
        out.write(new byte[]{'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'}, 0, 6);

        // Object 1: Catalog
        offsets.add(out.size());
        writeLatin1(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        // Object 2: Pages
        StringBuilder kidsBuilder = new StringBuilder();
        for (int i = 0; i < pageCount; i++) {
            if (i > 0) {
                kidsBuilder.append(' ');
            }
            kidsBuilder.append(firstPageObjId + (i * 2)).append(" 0 R");
        }
        offsets.add(out.size());
        writeLatin1(out, "2 0 obj\n<< /Type /Pages /Kids [" + kidsBuilder + "] /Count "
                + pageCount + " >>\nendobj\n");

        // Object 3: Font F1 (Helvetica)
        offsets.add(out.size());
        writeLatin1(out, "3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica "
                + "/Encoding /WinAnsiEncoding >>\nendobj\n");

        // Object 4: Font F2 (Helvetica-Bold)
        offsets.add(out.size());
        writeLatin1(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold "
                + "/Encoding /WinAnsiEncoding >>\nendobj\n");

        // Optional Object 5: Watermark JPEG Image XObject
        String pageResourcesDict = "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> ";
        if (hasWatermark) {
            offsets.add(out.size());
            writeLatin1(out, watermarkObjId + " 0 obj\n"
                    + "<< /Type /XObject /Subtype /Image /Width " + watermark.width
                    + " /Height " + watermark.height
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length "
                    + watermark.jpegBytes.length + " >>\nstream\n");
            out.write(watermark.jpegBytes, 0, watermark.jpegBytes.length);
            writeLatin1(out, "\nendstream\nendobj\n");
            pageResourcesDict = "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> /XObject << /"
                    + WATERMARK_XOBJECT_NAME + " " + watermarkObjId + " 0 R >> >> ";
        }

        // Pages & Content Streams
        for (int i = 0; i < pageCount; i++) {
            int pageObjId = firstPageObjId + (i * 2);
            int contentObjId = pageObjId + 1;
            byte[] streamBytes = pageStreams.get(i).getBytes(StandardCharsets.ISO_8859_1);

            offsets.add(out.size());
            writeLatin1(out, pageObjId + " 0 obj\n"
                    + "<< /Type /Page /Parent 2 0 R "
                    + "/MediaBox [0 0 " + fmt(PAGE_WIDTH) + " " + fmt(PAGE_HEIGHT) + "] "
                    + pageResourcesDict
                    + "/Contents " + contentObjId + " 0 R >>\n"
                    + "endobj\n");

            offsets.add(out.size());
            writeLatin1(out, contentObjId + " 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
            out.write(streamBytes, 0, streamBytes.length);
            writeLatin1(out, "\nendstream\nendobj\n");
        }

        // Cross-reference table
        int xrefOffset = out.size();
        writeLatin1(out, "xref\n0 " + (totalObjects + 1) + "\n");
        writeLatin1(out, "0000000000 65535 f \n");
        for (int offset : offsets) {
            writeLatin1(out, String.format(Locale.US, "%010d 00000 n \n", offset));
        }

        // Trailer
        writeLatin1(out, "trailer\n<< /Size " + (totalObjects + 1) + " /Root 1 0 R >>\n"
                + "startxref\n" + xrefOffset + "\n%%EOF\n");

        return out.toByteArray();
    }

    private static void writeLatin1(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        out.write(bytes, 0, bytes.length);
    }

    private static String fmt(float val) {
        return String.format(Locale.US, "%.2f", val);
    }

    private static String fmt3(float val) {
        return String.format(Locale.US, "%.3f", val);
    }
}