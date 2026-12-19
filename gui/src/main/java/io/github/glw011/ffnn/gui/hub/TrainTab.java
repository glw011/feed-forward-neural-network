package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.experiment.ExperimentEvent;
import io.github.glw011.ffnn.app.experiment.ExperimentResult;
import io.github.glw011.ffnn.app.experiment.ExperimentService;
import io.github.glw011.ffnn.app.experiment.TrialResult;
import io.github.glw011.ffnn.app.results.AppendStatus;
import io.github.glw011.ffnn.app.task.TaskBusyException;
import io.github.glw011.ffnn.app.task.TaskHandle;
import io.github.glw011.ffnn.app.task.TaskListener;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ProgressPanel;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;
import io.github.glw011.ffnn.gui.widgets.ValidatedField;

/** Training with repeated trials (FR-40..FR-47, FR-49): the heart of the experiment. */
public final class TrainTab implements HubTab {
    /** Choices in the "already trained" question (FR-45). */
    enum RetrainChoice { RETRAIN, COPY_FIRST, CANCEL }

    private final HubContext hub;
    private final AppContext ctx;
    private final Messages m;
    private final ExperimentService service = new ExperimentService();
    // Two equal columns while training (controls | progress); the controls use the full width otherwise (UX-2).
    private final JPanel outer = new ScrollablePanel(new java.awt.GridLayout(1, 0));
    private final JPanel panel = new JPanel(new GridBagLayout());
    private final JLabel settings = new JLabel();
    /** Which datasets it learns from and is tested on; shown only when one isn't the bundled MNIST. */
    private final JLabel datasets = new JLabel();
    private final JLabel explain = Ui.note(" ");
    private final JButton editSettings;
    private final TrainingSettingsEditor settingsEditor;
    private final JSpinner trials = new JSpinner(new SpinnerNumberModel(1, SettingsLimits.MIN_TRIALS, SettingsLimits.MAX_TRIALS, 1));
    private final ValidatedField seed;
    private final JButton start;
    private final JButton cancel;
    private final ProgressPanel progress;
    private final JLabel notice = new JLabel(" ");
    private final JLabel lastRun = new JLabel(" ");
    private TaskHandle running;
    private JScrollPane scroll;

    public TrainTab(HubContext hub) {
        this.hub = hub;
        this.ctx = hub.app();
        this.m = ctx.messages();
        settingsEditor = new TrainingSettingsEditor(m);

        seed = new ValidatedField(14, s -> {
            if (s.isBlank()) return Optional.empty();
            try {
                return Long.parseLong(s.trim()) < 0 ? Optional.of(m.get("train.seed.invalid")) : Optional.empty();
            } catch (NumberFormatException e) {
                return Optional.of(m.get("train.seed.invalid"));
            }
        });
        seed.field().setToolTipText(m.get("train.seed.tip"));
        seed.addChangeListener(this::updateStart);
        trials.setToolTipText(m.get("train.trials.tip"));
        trials.setName("trials");

        start = Ui.primaryButton(m.get("train.start"));
        start.setMnemonic(KeyEvent.VK_S);
        start.setToolTipText(m.get("train.start.tip"));
        start.addActionListener(e -> startClicked());
        cancel = Ui.bigButton(m.get("train.cancel"));
        cancel.setToolTipText(m.get("train.cancel.tip"));
        cancel.addActionListener(e -> {
            if (running != null) {
                running.cancel();
                cancel.setEnabled(false);
                cancel.setText(m.get("train.cancelling"));
            }
        });
        cancel.setVisible(false);
        progress = new ProgressPanel(m);
        progress.setVisible(false);

        panel.setBorder(Ui.padding(Ui.GAP));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 3;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(4, 0, 4, 0);
        explain.setText("<html>" + m.get("train.explain", Format.number(BundledDatasets.MNIST_TRAINING_SIZE)) + "</html>");
        panel.add(explain, c);
        JPanel info = new JPanel(new BorderLayout(0, 4));
        info.add(settings, BorderLayout.NORTH);
        info.add(datasets, BorderLayout.SOUTH);
        datasets.setVisible(false);
        datasets.setToolTipText(m.get("train.data.tip"));
        hub.onTestDatasetChanged(this::showData);
        panel.add(info, c);
        settings.setToolTipText(m.get("hub.settings.tip"));
        editSettings = new JButton(m.get("train.editSettings"));
        editSettings.setToolTipText(m.get("train.editSettings.tip"));
        editSettings.addActionListener(e -> {
            NetworkDocument doc = hub.doc();
            if (doc != null && !hub.isBusy()) settingsEditor.open(panel, doc);
        });
        hub.changesNetwork(editSettings);
        c.fill = GridBagConstraints.NONE;
        panel.add(ctx.advanced().register(editSettings), c);
        c.fill = GridBagConstraints.HORIZONTAL;

        // Seed (advanced), then the number of trials with the Start button at the end of its row, so the
        // main action is still in view on a 1280×720 screen (UX-2).
        c.gridwidth = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(10, 0, 4, Ui.GAP);
        c.gridy = 3;
        c.anchor = GridBagConstraints.WEST;
        panel.add(ctx.advanced().register(new JLabel(m.get("train.seed"))), c);
        c.gridx = 1;
        c.gridwidth = 2;
        panel.add(ctx.advanced().register(seed), c);
        c.gridwidth = 1;
        // Tops within a few pixels of the (taller) Start button's, so Tab visits trials before Start.
        int lift = Math.max(0, (start.getPreferredSize().height - trials.getPreferredSize().height) / 2);
        lift = Math.min(lift, 8);
        c.gridx = 0;
        c.gridy = 4;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(10 + lift, 0, 4, Ui.GAP);
        panel.add(new JLabel(m.get("train.trials")), c);
        c.gridx = 1;
        panel.add(trials, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(start);
        buttons.add(cancel);
        c.gridx = 2;
        c.weightx = 1;
        c.insets = new Insets(10, Ui.GAP, 4, 0);
        panel.add(buttons, c);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridwidth = 3;

        c.gridy = GridBagConstraints.RELATIVE;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(4, 0, 4, 0);
        panel.add(notice, c);
        panel.add(lastRun, c);
        c.weighty = 1;
        panel.add(new JLabel(), c);

        outer.add(panel);
        progress.setBorder(BorderFactory.createEmptyBorder(0, Ui.GAP * 2, 0, 0));
        JPanel right = new JPanel(new BorderLayout());
        right.add(progress, BorderLayout.NORTH);
        progress.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) { showColumn(right, true); }
            @Override public void componentHidden(java.awt.event.ComponentEvent e) { showColumn(right, false); }
        });
    }

    private void showColumn(JComponent column, boolean show) {
        if (show == (column.getParent() == outer)) return;
        if (show) outer.add(column); else outer.remove(column);
        outer.revalidate();
        outer.repaint();
    }

    @Override public String title() { return m.get("train.tab"); }

    @Override public JButton defaultButton() { return start; }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(outer);
            scroll.setBorder(BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void onSelected() {
        showData();
    }

    /** The datasets line, when a custom dataset is involved. */
    private void showData() {
        if (hub.doc() == null) return;
        Optional<DatasetInfo> training = hub.trainingDataset();
        int practiceSize = training.map(d -> d.meta().size()).orElse(BundledDatasets.MNIST_TRAINING_SIZE);
        explain.setText("<html>" + m.get("train.explain", Format.number(practiceSize)) + "</html>");
        DatasetInfo test = hub.testDataset();
        boolean custom = training.isEmpty() || !training.get().bundled() || test == null || !test.bundled();
        datasets.setVisible(custom);
        if (custom) {
            String learn = training.map(DatasetInfo::name).orElse(m.get("train.data.missing"));
            String testName = test == null ? m.get("train.data.noTest") : test.name();
            datasets.setText("<html>" + m.get("train.data", esc(learn), esc(testName)) + "</html>");
        }
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override public void documentChanged(NetworkDocument doc) {
        showData();
        TrainingSettings t = doc.settings();
        settings.setText("<html>" + m.get("hub.settings", t.epochs(), t.batchSize(), Format.decimal(t.learningRate())) + "</html>");
        if (running == null) {
            notice.setText(" ");
        }
    }

    private void updateStart() {
        start.setEnabled(running == null && seed.isValueValid());
    }

    private void startClicked() {
        NetworkDocument doc = hub.doc();
        if (doc == null || running != null) return;
        if (needsRetrainQuestion(doc)) {
            switch (askRetrain(doc)) {
                case CANCEL -> { return; }
                case COPY_FIRST -> { if (!saveCopy(doc)) return; }
                case RETRAIN -> { }
            }
        }
        int trialCount = (Integer) trials.getValue();
        Long seedValue = ctx.advanced().enabled() && !seed.text().isBlank() ? Long.parseLong(seed.text().trim()) : null;
        if (hub.trainingDataset().isEmpty()) {
            ctx.errors().show(panel, m.get("train.data.missing.what"), m.get("train.data.missing.todo"), null);
            return;
        }
        DatasetInfo test = hub.testDataset();
        if (test == null) {
            ctx.errors().show(panel, m.get("test.noneFits.what"), m.get("test.noneFits.todo"), null);
            return;
        }
        try {
            running = ctx.tasks().submit(service.task(doc, trialCount, seedValue, ctx.datasets(), test), new Listener(doc, test));
        } catch (TaskBusyException e) {
            ctx.errors().show(panel, m.get("busy.what"), m.get("busy.todo"), null);
            return;
        }
        hub.setBusy(true);
        start.setVisible(false);
        cancel.setText(m.get("train.cancel"));
        cancel.setEnabled(true);
        cancel.setVisible(true);
        trials.setEnabled(false);
        seed.setEditable(false);
        notice.setText(" ");
        lastRun.setText(" ");
        progress.reset(m.get("train.loading"));
        progress.setVisible(true);
    }

    /**
     * FR-45: a network that has learned asks first (its weights would be replaced), except when the
     * student already agreed by changing its settings (needs retraining). An untrained network has
     * nothing to lose (its history is always kept), so it doesn't ask, even with unsaved changes.
     */
    static boolean needsRetrainQuestion(NetworkDocument doc) {
        if (doc.status() == TrainingStatus.NEEDS_RETRAINING) return false;
        return doc.status().hasLearnedWeights();
    }

    private RetrainChoice askRetrain(NetworkDocument doc) {
        String message = m.get("train.retrain.trained", doc.name(), WeightsTab.currentWeights(m, doc));
        String[] options = {m.get("train.retrain.yes"), m.get("train.retrain.copy"), m.get("unsaved.cancel")};
        int answer = JOptionPane.showOptionDialog(panel, message, m.get("train.retrain.title"), JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, options[2]);
        return switch (answer) {
            case 0 -> RetrainChoice.RETRAIN;
            case 1 -> RetrainChoice.COPY_FIRST;
            default -> RetrainChoice.CANCEL;
        };
    }

    /** Saves the network as it is now under a new name; the open network is the one that retrains. */
    private boolean saveCopy(NetworkDocument doc) {
        Optional<String> copy = NetworkCopies.saveCopy(panel, ctx, doc);
        copy.ifPresent(name -> notice.setText(m.get("train.copy.saved", name)));
        return copy.isPresent();
    }

    private void finished() {
        running = null;
        hub.setBusy(false);
        cancel.setVisible(false);
        start.setVisible(true);
        trials.setEnabled(true);
        seed.setEditable(true);
        updateStart();
        refocusStart();
    }

    /** Cancel (which may have had the focus) is hidden again, so keep the keyboard on this tab (UX-3). */
    private void refocusStart() {
        if (start.isShowing() && start.isEnabled()) start.requestFocusInWindow();
    }

    private void showLogStatus(AppendStatus s) {
        if (s.state() == AppendStatus.State.QUEUED) notice.setText("<html>" + s.message() + "</html>");
    }

    /** Receives the run's events on the event thread. */
    private final class Listener implements TaskListener<ExperimentEvent, ExperimentResult> {
        private final NetworkDocument doc;
        private final DatasetInfo data;

        Listener(NetworkDocument doc, DatasetInfo data) {
            this.doc = doc;
            this.data = data;
        }

        @Override public void onProgress(ExperimentEvent event) {
            if (event instanceof ExperimentEvent.Progress p) {
                progress.update(p);
            } else if (event instanceof ExperimentEvent.TrialFinished f) {
                showLogStatus(ctx.results().appendTrial(doc.name(), doc.structure(), data.name(), f.result()));
            }
        }

        @Override public void onSuccess(ExperimentResult result) {
            finished();
            result.applyTo(doc);
            showLogStatus(ctx.results().appendRun(doc.name(), doc.structure(), data.name(), result));
            progress.setVisible(false);
            lastRun.setText("<html>" + shortSummary(result) + "</html>");
            Toolkit.getDefaultToolkit().beep();
            JOptionPane.showMessageDialog(panel, new JLabel(TrainSummary.html(m, result)),
                    m.get(result.cancelled() ? "train.summary.stoppedTitle" : "train.summary.title"),
                    result.completed().isEmpty() && !result.cancelled() ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
            refocusStart();
        }

        @Override public void onCancelled() {
            finished();
            progress.setVisible(false);
            lastRun.setText(m.get("train.summary.stoppedNone"));
        }

        @Override public void onFailure(Throwable error) {
            finished();
            progress.setVisible(false);
            ctx.errors().show(panel, m.get("train.failed"), m.get("train.failed.todo"), error);
        }
    }

    private String shortSummary(ExperimentResult r) {
        Optional<TrialResult> kept = r.keptTrial();
        if (r.cancelled()) return m.get("train.last.stopped", r.trials().size(), r.trialsAsked());
        if (kept.isEmpty()) return m.get("train.last.allUnstable", r.trials().size());
        return m.get("train.last", r.trials().size(), Format.percent(kept.get().accuracy()), kept.get().trial());
    }

    /** For tests: the Advanced-only Edit training settings button. */
    JButton editSettingsButton() {
        return editSettings;
    }
}
