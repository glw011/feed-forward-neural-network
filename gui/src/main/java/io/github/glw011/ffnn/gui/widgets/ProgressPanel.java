package io.github.glw011.ffnn.gui.widgets;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.experiment.ExperimentEvent;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;

/** Shows how far training has got (FR-42): trial, epoch, progress bars, time, and latest score. */
public final class ProgressPanel extends JPanel {
    private final Messages m;
    private final JLabel where = new JLabel(" ");
    private final JProgressBar overall = new JProgressBar(0, 1000);
    private final JProgressBar epoch = new JProgressBar(0, 1000);
    private final JLabel times = new JLabel(" ");
    private final JLabel score = new JLabel(" ");

    public ProgressPanel(Messages m) {
        super(new GridBagLayout());
        this.m = m;
        where.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        overall.setStringPainted(true);
        overall.putClientProperty(FlatClientProperties.STYLE, "font: bold");
        epoch.setStringPainted(true);
        score.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(4, 0, 4, 0);
        add(where, c);
        add(new JLabel(m.get("progress.overall")), c);
        add(overall, c);
        add(new JLabel(m.get("progress.epoch")), c);
        add(epoch, c);
        add(times, c);
        add(score, c);
    }

    /** Clears everything, ready for a new run; {@code message} is shown while starting. */
    public void reset(String message) {
        where.setText(message);
        overall.setValue(0);
        overall.setString("0%");
        overall.setIndeterminate(true);
        epoch.setValue(0);
        epoch.setString("");
        times.setText(" ");
        score.setText(" ");
    }

    public void update(ExperimentEvent.Progress p) {
        overall.setIndeterminate(false);
        where.setText(m.get("progress.where", p.trial(), p.trials(), p.epoch(), p.epochs()));
        int all = (int) Math.round(p.overallFraction() * 1000);
        overall.setValue(all);
        overall.setString(Math.round(p.overallFraction() * 100) + "%");
        epoch.setValue((int) Math.round(p.epochFraction() * 1000));
        epoch.setString(m.get("progress.epochOf", p.epoch(), p.epochs()));
        times.setText(p.etaSeconds() == null
                ? m.get("progress.elapsed", Format.duration(p.elapsedSeconds()))
                : m.get("progress.times", Format.duration(p.elapsedSeconds()), Format.duration(p.etaSeconds())));
        score.setText(p.latestTestAccuracy() == null ? " " : m.get("progress.score", Format.percent(p.latestTestAccuracy())));
    }

    /** For tests and screenshots. */
    public String whereText() {
        return where.getText();
    }
}
