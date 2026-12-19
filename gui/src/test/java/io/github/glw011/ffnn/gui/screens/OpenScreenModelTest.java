package io.github.glw011.ffnn.gui.screens;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.persist.NetworkSummary;
import io.github.glw011.ffnn.gui.support.TestAccess;

class OpenScreenModelTest {
    @Test
    void rowsShowSummariesAndProblems() {
        Properties p = new Properties();
        p.setProperty("status.TRAINED", "Trained");
        p.setProperty("format.noHidden", "none");
        OpenScreen.Model model = new OpenScreen.Model(TestAccess.messages(p, "X"));
        Instant t = Instant.parse("2026-12-13T10:00:00Z");
        model.set(List.of(
                new NetworkSummary("Deep", Path.of("Deep.nnet.json"), 2, List.of(64, 32), "784-64-32-10", "TRAINED", 0.97, t, null),
                new NetworkSummary("Flat", Path.of("Flat.nnet.json"), 0, List.of(), "784-10", "TRAINED", null, t, null),
                new NetworkSummary("Bad", Path.of("Bad.nnet.json"), 0, List.of(), "?", "?", null, t, "The file is damaged")));

        assertThat(model.getRowCount()).isEqualTo(3);
        assertThat(row(model, 0)).containsExactly("Deep", 2, "64, 32", "Trained", 0.97, t);
        assertThat(row(model, 1)).containsExactly("Flat", 0, "none", "Trained", null, t);
        assertThat(row(model, 2)).containsExactly("Bad", null, null, "The file is damaged", null, t);
        assertThat(model.getColumnClass(4)).isEqualTo(Double.class);
    }

    static Object[] row(OpenScreen.Model m, int r) {
        Object[] row = new Object[m.getColumnCount()];
        for (int c = 0; c < row.length; c++) row[c] = m.getValueAt(r, c);
        return row;
    }

    @Test
    void deleteConfirmationNamesWhatIsLost() {
        var m = io.github.glw011.ffnn.gui.support.Messages.load(io.github.glw011.ffnn.app.AppConfig.get());
        Instant t = Instant.parse("2026-12-13T10:00:00Z");
        String trained = OpenScreen.deleteMessage(m, new NetworkSummary("Deep", Path.of("Deep.nnet.json"), 2,
                List.of(64, 32), "784-64-32-10", "TRAINED", 0.9712, t, null));
        assertThat(trained).contains("\"Deep\"").contains("784-64-32-10").contains("training and test results")
                .contains(io.github.glw011.ffnn.gui.support.Format.percent(0.9712)).contains("trash");
        String fresh = OpenScreen.deleteMessage(m, new NetworkSummary("New", Path.of("New.nnet.json"), 1,
                List.of(64), "784-64-10", "UNTRAINED", null, t, null));
        assertThat(fresh).doesNotContain("best test score").doesNotContain("{");
    }
}
