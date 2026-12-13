package io.github.glw011.ffnn.app.export;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.WeightsOrigin;

/** File names of SPEC §6.2/§6.3: {@code <network>_<run_id>_trial<k>_<kind>.csv}. */
final class FileNames {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private FileNames() {}

    static String forOrigin(String network, WeightsOrigin origin, String kind) {
        return network + "_" + origin.runId() + "_trial" + origin.trial() + "_" + kind + ".csv";
    }

    /**
     * A test right after training is named after its trial. A later test of the same weights also gets its own
     * time so that re-tests don't share a name; a test of imported weights only has the time.
     */
    static String forTest(String network, TestRecord test, ZoneId zone, String kind) {
        String when = "test-" + STAMP.format(test.timestamp().atZone(zone));
        if (test.origin() == null) return network + "_" + when + "_" + kind + ".csv";
        String base = network + "_" + test.origin().runId() + "_trial" + test.origin().trial();
        return (test.trial() != null ? base : base + "_" + when) + "_" + kind + ".csv";
    }
}
