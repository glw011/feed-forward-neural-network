package io.github.glw011.ffnn.gui.support;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import io.github.glw011.ffnn.app.document.TrainingStatus;

/** How numbers, dates, and statuses are shown in the GUI. */
public final class Format {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT);

    private Format() {}

    /** 0.97294 → "97.29%". */
    public static String percent(double fraction) {
        return String.format(Locale.getDefault(), "%.2f%%", fraction * 100);
    }

    public static String dateTime(Instant t) {
        return t == null ? "" : DATE_TIME.format(t.atZone(ZoneId.systemDefault()));
    }

    /** [64, 64] → "64, 64"; [] → none-text. */
    public static String layerSizes(List<Integer> sizes, Messages m) {
        return sizes.isEmpty() ? m.get("format.noHidden") : sizes.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    public static String status(TrainingStatus s, Messages m) {
        return m.get("status." + s.name());
    }

    /** For a status read from a file summary (may be unknown). */
    public static String status(String name, Messages m) {
        try {
            return status(TrainingStatus.valueOf(name), m);
        } catch (IllegalArgumentException | NullPointerException e) {
            return name == null ? "" : name;
        }
    }

    /** A decimal as typed: 0.1 → "0.1", 0.05 → "0.05". */
    public static String decimal(double v) {
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    public static String number(long n) {
        return String.format(Locale.getDefault(), "%,d", n);
    }
}
