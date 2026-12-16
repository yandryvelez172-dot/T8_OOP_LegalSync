package ec.edu.espe.legalsync.utils;

import java.util.List;

/**
 * Formats aligned ASCII/UTF-8 console tables for search results, chronological
 * calendars, audit trails, user directories, and itemized client debt ledgers
 * (SRS INT-001, NFR-001).
 *
 * @author Josselyn Ulcuango, CodeLex, ESPE
 */
public final class ConsoleTableFormatter {

    private ConsoleTableFormatter() {
    }

    /**
     * Renders a formatted table with borders, headers, and auto-sized columns.
     *
     * @param headers column titles
     * @param rows data rows matching the header length
     * @param maxColWidth maximum width per cell before ellipsis truncation
     * @return formatted multi-line table string
     */
    public static String formatTable(String[] headers, List<String[]> rows, int maxColWidth) {
        if (headers == null || headers.length == 0) {
            return "";
        }
        int cols = headers.length;
        int effectiveMax = Math.max(8, maxColWidth);
        int[] widths = new int[cols];

        for (int c = 0; c < cols; c++) {
            widths[c] = Math.min(effectiveMax, safeText(headers[c]).length());
        }
        if (rows != null) {
            for (String[] row : rows) {
                if (row == null) {
                    continue;
                }
                for (int c = 0; c < cols && c < row.length; c++) {
                    int len = Math.min(effectiveMax, safeText(row[c]).length());
                    if (len > widths[c]) {
                        widths[c] = len;
                    }
                }
            }
        }

        String separator = buildSeparator(widths);
        StringBuilder sb = new StringBuilder();
        sb.append(separator).append(System.lineSeparator());
        sb.append(buildRow(headers, widths, effectiveMax)).append(System.lineSeparator());
        sb.append(separator).append(System.lineSeparator());

        if (rows == null || rows.isEmpty()) {
            sb.append("| Sin registros para mostrar.").append(System.lineSeparator());
        } else {
            for (String[] row : rows) {
                sb.append(buildRow(row, widths, effectiveMax)).append(System.lineSeparator());
            }
        }
        sb.append(separator);
        return sb.toString();
    }

    public static void printTable(String title, String[] headers, List<String[]> rows, int maxColWidth) {
        if (title != null && !title.trim().isEmpty()) {
            System.out.println("\n--- " + title.trim() + " ---");
        }
        System.out.println(formatTable(headers, rows, maxColWidth));
    }

    private static String buildSeparator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int width : widths) {
            sb.append("-".repeat(width + 2)).append("+");
        }
        return sb.toString();
    }

    private static String buildRow(String[] values, int[] widths, int maxColWidth) {
        StringBuilder sb = new StringBuilder("|");
        for (int c = 0; c < widths.length; c++) {
            String raw = (values != null && c < values.length) ? safeText(values[c]) : "";
            String cell = truncate(raw, Math.min(widths[c], maxColWidth));
            sb.append(' ').append(padRight(cell, widths[c])).append(" |");
        }
        return sb.toString();
    }

    private static String safeText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\r", " ").replace("\n", " ").trim();
    }

    private static String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        if (maxLen <= 3) {
            return text.substring(0, maxLen);
        }
        return text.substring(0, maxLen - 3) + "...";
    }

    private static String padRight(String text, int width) {
        if (text.length() >= width) {
            return text;
        }
        return text + " ".repeat(width - text.length());
    }
}
