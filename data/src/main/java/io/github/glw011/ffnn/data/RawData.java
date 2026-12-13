package io.github.glw011.ffnn.data;

/**
 * Data exactly as read from a file, before validation.
 *
 * @param pixels      {@code [sample][value]}, each value 0-255 stored as an unsigned byte
 * @param labels      class of each sample
 * @param imageShape  dimensions if the file format records them, else null
 * @param lineNumbers source line of each sample for text formats (for error messages), else null
 */
public record RawData(byte[][] pixels, int[] labels, ImageShape imageShape, int[] lineNumbers) {

    /** Human-readable location of sample {@code i}, e.g. "line 12" or "record 5". */
    public String locate(int i) {
        return lineNumbers != null ? "line " + lineNumbers[i] : "record " + (i + 1);
    }
}
