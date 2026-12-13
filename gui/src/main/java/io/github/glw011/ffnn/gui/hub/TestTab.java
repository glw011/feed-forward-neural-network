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
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.data.DatasetOption;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.experiment.TestService;
import io.github.glw011.ffnn.app.export.ExportSource;
import io.github.glw011.ffnn.app.export.TestDetailsExporter;
import io.github.glw011.ffnn.app.results.AppendStatus;
import io.github.glw011.ffnn.app.task.TaskBusyException;
import io.github.glw011.ffnn.app.task.TaskListener;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.gui.AppContext;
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
    private final JComboBox<DatasetOption> dataset = new JComboBox<>(DatasetOption.available().toArray(DatasetOption[]::new));
    private final JButton run;
    private final JProgressBar progress = new JProgressBar();
    private final JLabel headline = new JLabel();
    private final JLabel counts = new JLabel(" ");
    private final JLabel when = new JLabel(" ");
    private final JLabel notice = new JLabel(" ");
    private final AccuracyBars bars = new AccuracyBars();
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
                if (value instanceof DatasetOption d) setText(m.get("test.dataset." + d.id()));
                return this;
            }
        });
        dataset.setToolTipText(m.get("test.dataset.tip"));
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
        controls.add(run);
        controls.add(progress);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(Ui.note("<html>" + m.get("test.explain") + "</html>"), BorderLayout.NORTH);
        top.add(controls, BorderLayout.CENTER);
        top.add(notice, BorderLayout.SOUTH);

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
            if (hub.doc() != null && shown != null) DigitViewer.open(panel, m, hub.doc(), shown);
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.add(viewMistakes);
        actions.add(export);
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(4, 0, 4, 0);
        summary.add(actions, c);
        when.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");

        JTable digits = new JTable(table);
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
        results.add(summary, BorderLayout.NORTH);
        results.add(detail, BorderLayout.CENTER);
        results.setVisible(false);

        panel.add(top, BorderLayout.NORTH);
        panel.add(results, BorderLayout.CENTER);
    }

    @Override public String title() { return m.get("test.tab"); }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(panel);
            scroll.setBorder(BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void documentChanged(NetworkDocument doc) {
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
        DatasetOption data = (DatasetOption) dataset.getSelectedItem();
        try {
            ctx.tasks().submit(service.task(doc, data), new TaskListener<TestService.Progress, TestRecord>() {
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
        results.setVisible(true);
        panel.revalidate();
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
