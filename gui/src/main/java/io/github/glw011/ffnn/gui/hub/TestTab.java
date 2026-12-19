package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.experiment.TestService;
import io.github.glw011.ffnn.app.export.ExportSource;
import io.github.glw011.ffnn.app.export.TestDetailsExporter;
import io.github.glw011.ffnn.app.results.AppendStatus;
import io.github.glw011.ffnn.app.task.TaskBusyException;
import io.github.glw011.ffnn.app.task.TaskListener;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.datasets.DatasetText;
import io.github.glw011.ffnn.gui.datasets.ImportDatasetDialog;
import io.github.glw011.ffnn.gui.digits.DigitEntries;
import io.github.glw011.ffnn.gui.digits.DigitViewer;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.AccuracyBars;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** Testing a trained network on pictures it never practiced on (FR-50..FR-54). */
public final class TestTab implements HubTab {
    private final HubContext hub;
    private final AppContext ctx;
    private final Messages m;
    private final TestService service = new TestService();
    private final JPanel panel = new ScrollablePanel(new BorderLayout(0, Ui.GAP));
    private final JComboBox<HubContext.TestChoice> dataset = new JComboBox<>();
    private final JLabel noFit = new JLabel(" ");
    private boolean reloading;
    private final JButton run;
    private final JProgressBar progress = new JProgressBar();
    private final JLabel headline = new JLabel();
    private final JLabel counts = new JLabel(" ");
    private final JLabel when = new JLabel(" ");
    private final JLabel notice = new JLabel(" ");
    private final AccuracyBars bars = new AccuracyBars();
    private final io.github.glw011.ffnn.gui.widgets.ConfusionGrid grid = new io.github.glw011.ffnn.gui.widgets.ConfusionGrid();
    private final PerDigitModel table;
    private final JPanel results = new JPanel(new BorderLayout(Ui.GAP, Ui.GAP));
    private final JButton export;
    private final ExportFlow exportFlow;
    private JScrollPane scroll;
    private boolean running;
    private TestRecord shown;

    public TestTab(HubContext hub) {
        this.hub = hub;
        this.ctx = hub.app();
        this.m = ctx.messages();
        table = new PerDigitModel(m);
        panel.setBorder(Ui.padding(Ui.GAP));

        dataset.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                                                                             int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                if (value instanceof HubContext.TestChoice c) {
                    String label = DatasetText.label(m, "test.dataset", c.dataset());
                    if (c.fit().ok()) {
                        setText(label);
                    } else {
                        setText(index < 0 ? label : "<html>" + esc(label) + "<br><small>" + esc(m.get("dataset.noFit", DatasetText.reason(m, c.fit())))
                                + "</small></html>");
                        if (!sel) setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
                    }
                }
                return this;
            }
        });
        dataset.setToolTipText(m.get("test.dataset.tip"));
        dataset.setName("testDataset");
        dataset.addActionListener(e -> datasetPicked());
        hub.onTestDatasetChanged(this::reloadDatasets);
        JButton importDataset = new JButton(m.get("import.button"));
        importDataset.setToolTipText(m.get("import.button.tip"));
        importDataset.addActionListener(e -> ImportDatasetDialog.open(panel, ctx, DatasetRole.TEST, imported -> {
            hub.datasetsChanged();
            HubContext.TestChoice c = choiceFor(imported.id());
            if (c != null && c.fit().ok()) hub.chooseTestDataset(imported);
            else if (c != null) noFit.setText("<html>" + m.get("import.importedNoFit", esc(imported.name()),
                    esc(DatasetText.reason(m, c.fit()))) + "</html>");
        }));
        ctx.advanced().register(importDataset);
        hub.changesNetwork(importDataset);
        run = Ui.primaryButton(m.get("test.run"));
        run.setToolTipText(m.get("test.run.tip"));
        run.setMnemonic(KeyEvent.VK_R);
        run.addActionListener(e -> runTest());
        hub.requireTrained(run);
        progress.setStringPainted(true);
        progress.setVisible(false);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.GAP, 0));
        controls.add(new JLabel(m.get("test.dataset")));
        controls.add(dataset);
        controls.add(importDataset);
        controls.add(run);
        controls.add(progress);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(Ui.note("<html>" + m.get("test.explain") + "</html>"), BorderLayout.NORTH);
        top.add(controls, BorderLayout.CENTER);
        JPanel notes = new JPanel(new java.awt.GridLayout(0, 1));
        notes.add(noFit);
        notes.add(notice);
        top.add(notes, BorderLayout.SOUTH);

        headline.putClientProperty(FlatClientProperties.STYLE, "font: +16 bold");
        JPanel summary = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.anchor = GridBagConstraints.WEST;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 4, 0);
        summary.add(headline, c);
        counts.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        summary.add(counts, c);
        summary.add(when, c);
        export = new JButton(m.get("test.export"));
        export.setToolTipText(m.get("test.export.tip"));
        exportFlow = new ExportFlow(ctx);
        export.addActionListener(e -> exportDetails());
        JButton viewMistakes = new JButton(m.get("test.viewMistakes"));
        viewMistakes.setToolTipText(m.get("test.viewMistakes.tip"));
        viewMistakes.addActionListener(e -> {
            if (hub.doc() != null && shown != null) DigitViewer.open(panel, m, ctx.datasets(), hub.doc(), shown);
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(viewMistakes);
        actions.add(export);
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(4, 0, 4, 0);
        summary.add(actions, c);
        when.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");

        JTable digits = Ui.tabLeaves(new JTable(table));
        digits.setRowHeight(digits.getRowHeight() + 4);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(DefaultTableCellRenderer.RIGHT);
        for (int i = 1; i < 4; i++) digits.getColumnModel().getColumn(i).setCellRenderer(right);
        JScrollPane digitsScroll = new JScrollPane(digits);
        digitsScroll.setPreferredSize(new java.awt.Dimension(380, digits.getRowHeight() * 11 + 30));

        JPanel barsBox = new JPanel(new BorderLayout(0, 4));
        barsBox.add(Ui.subheading(m.get("test.bars")), BorderLayout.NORTH);
        barsBox.add(bars, BorderLayout.CENTER);

        JPanel detail = new JPanel(new java.awt.GridLayout(1, 2, Ui.GAP * 2, 0));
        detail.add(digitsScroll);
        detail.add(barsBox);
        grid.setTitles(m.get("test.grid.real"), m.get("test.grid.guessed"), m.get("test.grid.tip"));
        grid.setToolTipText(m.get("test.grid.tip.general"));
        grid.onCellClicked((real, guessed) -> {
            if (hub.doc() == null || shown == null) return;
            DigitEntries.Filter f = real.equals(guessed) ? new DigitEntries.Filter(real, null, true)
                    : new DigitEntries.Filter(real, guessed, false);
            DigitViewer.open(panel, m, ctx.datasets(), hub.doc(), shown, f);
        });
        JPanel gridBox = new JPanel(new BorderLayout(0, 4));
        gridBox.add(Ui.subheading(m.get("test.grid")), BorderLayout.NORTH);
        gridBox.add(Ui.note(m.get("test.grid.explain")), BorderLayout.CENTER);
        JPanel gridLeft = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        gridLeft.add(grid);
        gridBox.add(gridLeft, BorderLayout.SOUTH);
        gridBox.setBorder(BorderFactory.createEmptyBorder(Ui.GAP, 0, 0, 0));

        results.add(summary, BorderLayout.NORTH);
        results.add(detail, BorderLayout.CENTER);
        results.add(gridBox, BorderLayout.SOUTH);
        results.setVisible(false);

        panel.add(top, BorderLayout.NORTH);
        panel.add(results, BorderLayout.CENTER);
    }

    @Override public String title() { return m.get("test.tab"); }

    @Override public JButton defaultButton() { return run; }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(panel);
            scroll.setBorder(BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void onSelected() {
        reloadDatasets();
    }

    /** Refills the picker: every test dataset, the chosen one selected; ones that don't fit are greyed out. */
    void reloadDatasets() {
        reloading = true;
        try {
            dataset.removeAllItems();
            DatasetInfo chosen = hub.testDataset();
            for (HubContext.TestChoice c : hub.testChoices()) {
                dataset.addItem(c);
                if (chosen != null && c.dataset().id().equals(chosen.id())) dataset.setSelectedItem(c);
            }
            if (chosen == null) dataset.setSelectedIndex(-1);
        } finally {
            reloading = false;
        }
        noFit.setText(hub.testDataset() == null && hub.doc() != null ? "<html>" + m.get("test.noneFits") + "</html>" : " ");
    }

    private HubContext.TestChoice choiceFor(String id) {
        return hub.testChoices().stream().filter(c -> c.dataset().id().equals(id)).findFirst().orElse(null);
    }

    /** A dataset that doesn't fit can't be picked: say why and go back to the one in use. */
    private void datasetPicked() {
        if (reloading) return;
        HubContext.TestChoice c = (HubContext.TestChoice) dataset.getSelectedItem();
        if (c == null) return;
        if (c.fit().ok()) {
            noFit.setText(" ");
            hub.chooseTestDataset(c.dataset());
        } else {
            String why = "<html>" + m.get("test.cantUse", esc(c.dataset().name()), esc(DatasetText.reason(m, c.fit()))) + "</html>";
            reloadDatasets();
            noFit.setText(why);
        }
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override public void documentChanged(NetworkDocument doc) {
        reloadDatasets();
        if (running) return;
        Optional<TestRecord> current = doc.currentScore();
        if (current.isPresent()) show(current.get());
        else {
            shown = null;
            results.setVisible(false);
        }
    }

    private void runTest() {
        NetworkDocument doc = hub.doc();
        if (doc == null || running) return;
        DatasetInfo data = hub.testDataset();
        if (data == null) {
            ctx.errors().show(panel, m.get("test.noneFits.what"), m.get("test.noneFits.todo"), null);
            return;
        }
        try {
            ctx.tasks().submit(service.task(doc, ctx.datasets(), data), new TaskListener<TestService.Progress, TestRecord>() {
                @Override public void onProgress(TestService.Progress p) {
                    progress.setIndeterminate(false);
                    progress.setMaximum(p.total());
                    progress.setValue(p.done());
                    progress.setString(m.get("test.progress", Format.number(p.done()), Format.number(p.total())));
                }

                @Override public void onSuccess(TestRecord record) {
                    done();
                    doc.recordTest(record);
                    AppendStatus s = ctx.results().appendTest(doc.name(), doc.structure(), record);
                    notice.setText(s.state() == AppendStatus.State.QUEUED ? "<html>" + s.message() + "</html>" : " ");
                    show(record);
                    revealResults();
                }

                @Override public void onCancelled() {
                    done();
                }

                @Override public void onFailure(Throwable error) {
                    done();
                    ctx.errors().show(panel, m.get("test.failed"), m.get("test.failed.todo"), error);
                }
            });
        } catch (TaskBusyException e) {
            ctx.errors().show(panel, m.get("busy.what"), m.get("busy.todo"), null);
            return;
        }
        running = true;
        hub.setBusy(true);
        progress.setIndeterminate(true);
        progress.setString(m.get("test.loading"));
        progress.setVisible(true);
        notice.setText(" ");
    }

    /** On a short screen the new score would be below the fold, so bring its headline into view (UX-2). */
    private void revealResults() {
        SwingUtilities.invokeLater(() -> {
            java.awt.Rectangle r = SwingUtilities.convertRectangle(results.getParent(), results.getBounds(), panel);
            r.height = Math.min(r.height, headline.getHeight() + counts.getHeight() + 2 * Ui.GAP);
            panel.scrollRectToVisible(r);
        });
    }

    private void done() {
        running = false;
        hub.setBusy(false);
        progress.setVisible(false);
    }

    private void exportDetails() {
        NetworkDocument doc = hub.doc();
        if (doc == null || shown == null) return;
        ExportSource source = new ExportSource(doc.name(), shown, null);
        ctx.exporters().find(TestDetailsExporter.ID).ifPresent(e -> exportFlow.export(panel, e, source));
    }

    private void show(TestRecord record) {
        shown = record;
        TestResult r = record.result();
        headline.setText(m.get("test.headline", Format.percent(r.accuracy())));
        counts.setText(m.get("test.counts", Format.number(r.correct()), Format.number(r.total()), Format.number(r.incorrect())));
        when.setText(m.get("test.when", record.datasetName(), Format.dateTime(record.timestamp())));
        table.set(r);
        double[] v = new double[r.classCount()];
        String[] labels = new String[r.classCount()];
        for (int k = 0; k < v.length; k++) {
            v[k] = r.perClassTotal()[k] == 0 ? Double.NaN : r.classAccuracy(k);
            labels[k] = String.valueOf(k);
        }
        bars.setValues(v, labels);
        grid.setCounts(r.confusion());
        results.setVisible(true);
        panel.revalidate();
    }

    /** For tests: the confusion grid. */
    io.github.glw011.ffnn.gui.widgets.ConfusionGrid grid() {
        return grid;
    }

    /** For tests: why a dataset can't be used, if one was refused. */
    String noFitText() {
        return noFit.getText();
    }

    /** For tests: the big score text. */
    String headlineText() {
        return headline.getText();
    }

    /** Digit, pictures, correct, score. */
    static final class PerDigitModel extends AbstractTableModel {
        private final String[] columns;
        private TestResult result;

        PerDigitModel(Messages m) {
            columns = new String[] {m.get("test.col.digit"), m.get("test.col.pictures"), m.get("test.col.correct"),
                    m.get("test.col.score")};
        }

        void set(TestResult r) {
            result = r;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return result == null ? 0 : result.classCount(); }

        @Override public int getColumnCount() { return columns.length; }

        @Override public String getColumnName(int c) { return columns[c]; }

        @Override public Object getValueAt(int r, int c) {
            int total = result.perClassTotal()[r];
            return switch (c) {
                case 0 -> String.valueOf(r);
                case 1 -> Format.number(total);
                case 2 -> Format.number(result.perClassCorrect()[r]);
                default -> total == 0 ? "—" : Format.percent(result.classAccuracy(r));
            };
        }
    }
}
