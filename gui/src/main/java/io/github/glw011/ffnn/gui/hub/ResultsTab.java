package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.export.ExportSource;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.digits.DigitViewer;
import io.github.glw011.ffnn.gui.support.Folders;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** This network's history and where the spreadsheet files are (FR-60, FR-63). */
public final class ResultsTab implements HubTab {
    private final HubContext hub;
    private final AppContext ctx;
    private final Messages m;
    private final JScrollPane panel;
    private final HistoryModel model;
    private final JLabel files = new JLabel();
    private final JCheckBox autoAppend;
    private final JTable table;
    private final JButton export;
    private final JButton viewPictures;
    private final ExportFlow exportFlow;

    public ResultsTab(HubContext hub) {
        this.hub = hub;
        hub.onTestDatasetChanged(this::refreshFiles);
        this.ctx = hub.app();
        this.m = ctx.messages();
        model = new HistoryModel(m);
        JPanel content = new ScrollablePanel(new BorderLayout(0, Ui.GAP));
        content.setBorder(Ui.padding(Ui.GAP));

        table = Ui.tabLeaves(new JTable(model));
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(table.getRowHeight() + 6);
        table.setDefaultRenderer(Instant.class, new DefaultTableCellRenderer() {
            @Override protected void setValue(Object v) { setText(Format.dateTime((Instant) v)); }
        });
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(DefaultTableCellRenderer.RIGHT);
        table.getColumnModel().getColumn(5).setCellRenderer(right);
        int[] widths = {190, 70, 110, 250, 150, 50};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        JButton openFolder = new JButton(m.get("results.openFolder"));
        openFolder.setToolTipText(m.get("results.openFolder.tip"));
        openFolder.addActionListener(e -> Folders.open(openFolder, m, ctx.workspace().results()));
        exportFlow = new ExportFlow(ctx);
        export = new JButton(m.get("results.export"));
        export.setToolTipText(m.get("results.export.tip"));
        export.addActionListener(e -> selectedSource().ifPresent(s -> exportFlow.showMenu(export, s)));
        viewPictures = new JButton(m.get("results.viewMistakes"));
        viewPictures.setToolTipText(m.get("results.viewMistakes.tip"));
        viewPictures.addActionListener(e -> selectedRow().filter(r -> r.test() != null)
                .ifPresent(r -> DigitViewer.open(viewPictures, m, ctx.datasets(), hub.doc(), r.test())));
        table.getSelectionModel().addListSelectionListener(e -> updateExport());
        updateExport();
        autoAppend = new JCheckBox(m.get("results.autoAppend"), ctx.prefs().autoAppendResults());
        autoAppend.setToolTipText(m.get("results.autoAppend.tip"));
        autoAppend.addActionListener(e -> ctx.prefs().setAutoAppendResults(autoAppend.isSelected()));
        ctx.prefs().addListener(k -> {
            if (k == AppPreferences.Key.AUTO_APPEND_RESULTS) {
                autoAppend.setSelected(ctx.prefs().autoAppendResults());
                refreshFiles();
            }
        });

        JPanel filesBox = new JPanel(new BorderLayout(0, 6));
        filesBox.add(Ui.subheading(m.get("results.files")), BorderLayout.NORTH);
        filesBox.add(files, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.GAP, 0));
        buttons.add(openFolder);
        buttons.add(autoAppend);
        filesBox.add(buttons, BorderLayout.SOUTH);

        JPanel historyBox = new JPanel(new BorderLayout(0, 6));
        historyBox.add(Ui.subheading(m.get("results.history")), BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(table);
        // At least six rows stay visible; on a small window the whole tab scrolls instead of squashing the table.
        int minHeight = table.getTableHeader().getPreferredSize().height + table.getRowHeight() * 6 + 4;
        tableScroll.setMinimumSize(new Dimension(200, minHeight));
        tableScroll.setPreferredSize(new Dimension(600, minHeight));
        historyBox.add(tableScroll, BorderLayout.CENTER);
        JPanel historyButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        historyButtons.add(viewPictures);
        historyButtons.add(export);
        historyBox.add(historyButtons, BorderLayout.SOUTH);

        content.add(historyBox, BorderLayout.CENTER);
        content.add(filesBox, BorderLayout.SOUTH);
        panel = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        panel.setBorder(null);
    }

    @Override public String title() { return m.get("results.tab"); }

    @Override public JComponent component() { return panel; }

    @Override public void documentChanged(NetworkDocument doc) {
        model.set(doc);
        updateExport();
        refreshFiles();
    }

    @Override public void onSelected() {
        refreshFiles();
    }

    private void refreshFiles() {
        NetworkDocument doc = hub.doc();
        if (doc == null) return;
        DatasetInfo test = hub.testDataset();
        String testName = test != null ? test.name() : BundledDatasets.MNIST_TEST_NAME;
        try {
            Path trials = ctx.results().trialsFile(testName, doc.structure());
            Path runs = ctx.results().runsFile(testName);
            files.setText("<html>" + m.get("results.files.where", esc(ctx.workspace().results().toString()))
                    + "<br>• <b>" + esc(runs.getFileName().toString()) + "</b> — " + m.get("results.files.runs")
                    + "<br>• <b>" + esc(trials.getFileName().toString()) + "</b> — " + m.get("results.files.trials")
                    + (ctx.prefs().autoAppendResults() ? "" : "<br>" + m.get("results.auto.off")) + "</html>");
        } catch (IOException e) {
            files.setText(m.get("results.files.where", ctx.workspace().results()));
        }
    }

    /** The selected history entry as something to export, if it has anything to export. */
    Optional<ExportSource> selectedSource() {
        NetworkDocument doc = hub.doc();
        Optional<Row> selected = selectedRow();
        if (doc == null || selected.isEmpty()) return Optional.empty();
        Row row = selected.get();
        ExportSource source = new ExportSource(doc.name(), row.test(), row.run());
        return exportFlow.available(source).isEmpty() ? Optional.empty() : Optional.of(source);
    }

    /** For tests: selects a row (in table order). */
    void select(int row) {
        table.setRowSelectionInterval(row, row);
    }

    private Optional<Row> selectedRow() {
        int view = table.getSelectedRow();
        return hub.doc() == null || view < 0 ? Optional.empty() : Optional.of(model.row(table.convertRowIndexToModel(view)));
    }

    private void updateExport() {
        export.setEnabled(selectedSource().isPresent());
        viewPictures.setEnabled(selectedRow().filter(r -> r.test() != null).isPresent());
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** One row per test, plus one per unstable trial (they have no test but are part of the results). */
    record Row(Instant when, String trial, String seed, TrainingSettings settings, String score, boolean current,
               TestRecord test, TrainingRun run) {}

    static List<Row> rows(NetworkDocument doc, Messages m) {
        List<Row> rows = new ArrayList<>();
        for (TestRecord t : doc.history().tests()) {
            Optional<TrainingRun> run = t.origin() == null ? Optional.empty() : doc.history().run(t.origin());
            boolean current = doc.status().hasLearnedWeights() && java.util.Objects.equals(t.origin(), doc.weightsOrigin());
            String trial = t.trial() == null ? "-" : run.map(r -> t.trial() + " / " + r.trialsInRun()).orElse(String.valueOf(t.trial()));
            rows.add(new Row(t.timestamp(), trial, run.map(r -> String.valueOf(r.seed())).orElse(""),
                    t.settingsUsed(), Format.percent(t.accuracy()), current, t, run.orElse(null)));
        }
        for (TrainingRun r : doc.history().trainingRuns()) {
            if (r.outcome() == TrainingRun.Outcome.UNSTABLE) {
                rows.add(new Row(r.startedAt(), r.trial() + " / " + r.trialsInRun(), String.valueOf(r.seed()), r.settings(),
                        m.get("train.col.unstable", r.epochs().size() + 1), false, null, r));
            }
        }
        rows.sort(Comparator.comparing(Row::when).reversed());
        return rows;
    }

    static final class HistoryModel extends AbstractTableModel {
        private final Messages m;
        private final String[] columns;
        private List<Row> rows = List.of();

        HistoryModel(Messages m) {
            this.m = m;
            columns = new String[] {m.get("results.col.date"), m.get("train.col.trial"), m.get("train.col.seed"),
                    m.get("results.col.settings"), m.get("train.col.score"), m.get("results.col.current")};
        }

        void set(NetworkDocument doc) {
            rows = rows(doc, m);
            fireTableDataChanged();
        }

        Row row(int r) { return rows.get(r); }

        @Override public int getRowCount() { return rows.size(); }

        @Override public int getColumnCount() { return columns.length; }

        @Override public String getColumnName(int c) { return columns[c]; }

        @Override public Class<?> getColumnClass(int c) { return c == 0 ? Instant.class : String.class; }

        @Override public Object getValueAt(int r, int c) {
            Row row = rows.get(r);
            return switch (c) {
                case 0 -> row.when();
                case 1 -> row.trial();
                case 2 -> row.seed();
                case 3 -> row.settings() == null ? m.get("results.imported")
                        : m.get("results.settings", row.settings().epochs(), row.settings().batchSize(),
                                Format.decimal(row.settings().learningRate()));
                case 4 -> row.score();
                default -> row.current() ? "★" : "";
            };
        }
    }
}
