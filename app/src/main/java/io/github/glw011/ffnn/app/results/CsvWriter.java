package io.github.glw011.ffnn.app.results;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * CSV formatting that opens correctly in Excel and LibreOffice without import settings (FR-64):
 * UTF-8 with a byte-order mark, comma separators, RFC 4180 quoting, CRLF line ends, {@code .}
 * decimals, and ISO-8601 local date-times ({@code 2026-12-13 15:04:05}, which Excel reads as a date).
 */
public final class CsvWriter {
    /** UTF-8 byte-order mark; Excel needs it to read the file as UTF-8. */
    public static final String BOM = "﻿";
    public static final String NEWLINE = "\r\n";
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ZoneId zone;

    public CsvWriter(ZoneId zone) {
        this.zone = zone;
    }

    /** One CSV line (without the line end). */
    public static String line(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(fields.get(i)));
        }
        return sb.toString();
    }

    /** Quotes a field if it contains a comma, quote, or line break (RFC 4180). Null becomes empty. */
    public static String escape(String field) {
        if (field == null) return "";
        if (field.indexOf(',') < 0 && field.indexOf('"') < 0 && field.indexOf('\n') < 0 && field.indexOf('\r') < 0) {
            return field;
        }
        return '"' + field.replace("\"", "\"\"") + '"';
    }

    public String timestamp(Instant t) {
        return TIMESTAMP.format(t.atZone(zone));
    }

    /** A fraction (0-1) as a percentage with 2 decimals, e.g. 0.97294 → "97.29". */
    public static String pct(double fraction) {
        return String.format(Locale.ROOT, "%.2f", fraction * 100);
    }

    /** A number with 2 decimals. */
    public static String fixed2(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** A number as written, without exponent or trailing zeros, e.g. 0.1 → "0.1", 1e-4 → "0.0001". */
    public static String plain(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
}
