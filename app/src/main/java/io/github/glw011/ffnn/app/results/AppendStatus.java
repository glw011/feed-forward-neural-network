package io.github.glw011.ffnn.app.results;

/**
 * What happened to rows sent to the {@link ResultsLog}.
 *
 * @param state   the outcome
 * @param message a friendly message to show the student, or null when there's nothing to say
 */
public record AppendStatus(State state, String message) {
    public enum State {
        /** The rows (and any earlier queued rows) are in the file. */
        WRITTEN,
        /** The file couldn't be written (e.g. open in Excel); the rows are kept and will be written later. */
        QUEUED,
        /** Automatic results logging is switched off in Settings. */
        OFF,
        /** Nothing to write (e.g. a cancelled run gets no summary row). */
        NOTHING
    }

    static final AppendStatus WRITTEN = new AppendStatus(State.WRITTEN, null);
    static final AppendStatus OFF = new AppendStatus(State.OFF, null);
    static final AppendStatus NOTHING = new AppendStatus(State.NOTHING, null);
}
