package io.github.glw011.ffnn.data;

import java.util.ArrayList;
import java.util.List;

/** Checks raw data before it becomes a {@link Dataset}. Errors name the line or record. */
public final class DatasetValidator {
    /** Errors listed in one message before the rest are summarized. */
    static final int MAX_LISTED = 10;

    private DatasetValidator() {}

    /**
     * @param classCount number of classes labels must fall into ({@code 0..classCount-1})
     * @throws DatasetFormatException listing what is wrong
     */
    public static void validate(RawData data, int classCount) throws DatasetFormatException {
        if (data.pixels().length == 0) throw new DatasetFormatException("The file contains no samples.");
        if (data.pixels().length != data.labels().length) {
            throw new DatasetFormatException("Found " + data.pixels().length + " samples but "
                    + data.labels().length + " labels.");
        }
        List<String> errors = new ArrayList<>();
        int expectedLength = data.pixels()[0].length;
        if (expectedLength == 0) errors.add(data.locate(0) + ": the sample has no values");
        if (data.imageShape() != null && data.imageShape().pixelCount() != expectedLength) {
            errors.add("The image size " + data.imageShape() + " needs " + data.imageShape().pixelCount()
                    + " values per sample, but samples have " + expectedLength);
        }
        for (int i = 0; i < data.pixels().length; i++) {
            if (data.pixels()[i].length != expectedLength) {
                errors.add(data.locate(i) + ": expected " + expectedLength + " values but found " + data.pixels()[i].length);
            }
            int label = data.labels()[i];
            if (label < 0 || label >= classCount) {
                errors.add(data.locate(i) + ": label " + label + " is outside 0-" + (classCount - 1));
            }
        }
        if (!errors.isEmpty()) {
            StringBuilder msg = new StringBuilder("The dataset has ").append(errors.size())
                    .append(errors.size() == 1 ? " problem:" : " problems:");
            errors.stream().limit(MAX_LISTED).forEach(e -> msg.append("\n  - ").append(e));
            if (errors.size() > MAX_LISTED) msg.append("\n  - ... and ").append(errors.size() - MAX_LISTED).append(" more");
            throw new DatasetFormatException(msg.toString());
        }
    }
}
