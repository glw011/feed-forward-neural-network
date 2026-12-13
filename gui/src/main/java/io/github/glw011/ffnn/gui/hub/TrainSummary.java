package io.github.glw011.ffnn.gui.hub;

import io.github.glw011.ffnn.app.experiment.ExperimentResult;
import io.github.glw011.ffnn.app.experiment.TrialResult;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;

/** The text of the "training done" dialog (FR-44, FR-49, EN-10). */
final class TrainSummary {
    private TrainSummary() {}

    static String html(Messages m, ExperimentResult r) {
        StringBuilder sb = new StringBuilder("<html><body style='width: 420px'>");
        var kept = r.keptTrial();
        if (r.cancelled()) {
            sb.append("<h2>").append(m.get("train.summary.stopped", r.trials().size())).append("</h2>");
        } else if (kept.isEmpty()) {
            sb.append("<h2>").append(m.get("train.summary.allUnstable")).append("</h2>")
              .append("<p>").append(m.get("train.unstable.explain")).append("</p>");
        } else {
            sb.append("<h2>").append(m.get("train.summary.done", Format.percent(kept.get().accuracy()))).append("</h2>");
        }
        if (!r.trials().isEmpty()) {
            sb.append("<table cellpadding='3'><tr><th align='left'>").append(m.get("train.col.trial"))
              .append("</th><th align='left'>").append(m.get("train.col.seed"))
              .append("</th><th align='left'>").append(m.get("train.col.score")).append("</th><th></th></tr>");
            for (TrialResult t : r.trials()) {
                sb.append("<tr><td>").append(t.trial()).append("</td><td>").append(t.run().seed()).append("</td><td>");
                sb.append(t.completed() ? Format.percent(t.accuracy()) : m.get("train.col.unstable", t.unstableAtEpoch()));
                sb.append("</td><td>");
                if (kept.isPresent() && kept.get() == t && !r.cancelled()) sb.append("★ ").append(m.get("train.col.kept"));
                sb.append("</td></tr>");
            }
            sb.append("</table>");
        }
        if (r.completed().size() > 1) {
            sb.append("<p>").append(m.get("train.summary.stats", Format.percent(r.averageAccuracy().orElseThrow()),
                    Format.percent(r.minAccuracy().orElseThrow()), Format.percent(r.maxAccuracy().orElseThrow()))).append("</p>");
        }
        if (!r.cancelled() && kept.isPresent()) {
            sb.append("<p>").append(m.get("train.summary.kept", kept.get().trial())).append("</p>");
        }
        if (!r.unstable().isEmpty() && kept.isPresent()) {
            sb.append("<p>").append(m.get("train.summary.someUnstable", r.unstable().size())).append(' ')
              .append(m.get("train.unstable.explain")).append("</p>");
        }
        if (r.cancelled()) sb.append("<p>").append(m.get("train.summary.stoppedKept")).append("</p>");
        else sb.append("<p>").append(m.get("train.summary.logged")).append("</p>");
        return sb.append("</body></html>").toString();
    }
}
