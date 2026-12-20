package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.document.WeightsImport;
import io.github.glw011.ffnn.app.document.WeightsOrigin;
import io.github.glw011.ffnn.app.weights.WeightsCsv;
import io.github.glw011.ffnn.app.weights.WeightsFileException;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Folders;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/**
 * The network's weights and biases (FR-91, FR-92), in Advanced mode only: where they came from, a summary per
 * layer, and saving them to or loading them from a CSV file. Loading checks the file first, then asks before
 * replacing anything, naming what will be replaced (UX-6).
 */
public final class WeightsTab implements HubTab {
    /** File choosing and questions, replaceable in tests. */
    interface Prompts {
        /** Where to save; null if cancelled. */
        Path saveTo(Component parent, Path suggested);

        /** Which file to load; null if cancelled. */
        Path openFrom(Component parent, Path folder);

        /** 0 = replace, 1 = save a copy first, anything else = cancel. */
        int confirmReplace(Component parent, String message);

        void saved(Component parent, Path written);

        void problem(Component parent, String what, String detail);
    }

    private final HubContext hub;
    private final AppContext ctx;
    private final Messages m;
    private final Prompts prompts;
    private final Clock clock;
    private final JPanel panel = new ScrollablePanel(new BorderLayout(0, Ui.GAP));
    private final JLabel origin = new JLabel(" ");
    private final JLabel totals = new JLabel(" ");
    private final JLabel notice = new JLabel(" ");
    private final LayerModel layers;
    private final JButton exportButton;
    private final JButton importButton;
    private JScrollPane scroll;

    public WeightsTab(HubContext hub) {
        this(hub, null, Clock.systemUTC());
    }

    WeightsTab(HubContext hub, Prompts prompts, Clock clock) {
        this.hub = hub;
        this.ctx = hub.app();
        this.m = ctx.messages();
        this.prompts = prompts != null ? prompts : new DialogPrompts();
        this.clock = clock;
        layers = new LayerModel(m);
        panel.setBorder(Ui.padding(Ui.GAP));

        exportButton = new JButton(m.get("weights.export"));
        exportButton.setToolTipText(m.get("weights.export.tip"));
        exportButton.addActionListener(e -> exportWeights());
        importButton = new JButton(m.get("weights.import"));
        importButton.setToolTipText(m.get("weights.import.tip"));
        importButton.addActionListener(e -> importWeights());
        hub.changesNetwork(importButton);
        hub.changesNetwork(exportButton);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.add(Ui.wrappingNote(m.get("weights.explain")), BorderLayout.NORTH);
        JPanel facts = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        facts.add(origin);
        facts.add(totals);
        top.add(facts, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(exportButton);
        buttons.add(importButton);
        JPanel south = new JPanel(new BorderLayout(0, 4));
        south.add(buttons, BorderLayout.NORTH);
        south.add(notice, BorderLayout.SOUTH);
        top.add(south, BorderLayout.SOUTH);

        JTable table = Ui.tabLeaves(new JTable(layers));
        table.setRowHeight(table.getRowHeight() + 4);
        table.setToolTipText(m.get("weights.table.tip"));
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(DefaultTableCellRenderer.RIGHT);
        for (int i = 1; i < layers.getColumnCount(); i++) table.getColumnModel().getColumn(i).setCellRenderer(right);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setPreferredSize(new java.awt.Dimension(600, table.getRowHeight() * 6 + 30));

        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.add(Ui.subheading(m.get("weights.layers")), BorderLayout.NORTH);
        center.add(tableScroll, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);
        panel.add(center, BorderLayout.CENTER);
    }

    @Override public String title() { return m.get("weights.tab"); }

    @Override public boolean advancedOnly() { return true; }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(panel);
            scroll.setBorder(BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void documentChanged(NetworkDocument doc) {
        origin.setText("<html>" + describeOrigin(doc) + "</html>");
        Network n = doc.network();
        long weights = 0, biases = 0;
        for (int l = 0; l < n.layerCount(); l++) {
            weights += (long) n.layer(l).size() * n.layer(l).weights()[0].length;
            biases += n.layer(l).size();
        }
        totals.setText(m.get("weights.totals", Format.number(weights), Format.number(biases), n.layerCount()));
        layers.set(n);
    }

    @Override public void onSelected() {
        notice.setText(" ");
    }

    /** Where the current weights came from, in words. */
    String describeOrigin(NetworkDocument doc) {
        TrainingStatus status = doc.status();
        if (status == TrainingStatus.UNTRAINED) return m.get("weights.origin.random");
        WeightsOrigin o = doc.weightsOrigin();
        if (o != null) return m.get("weights.origin.trial", o.trial(), esc(o.runId()));
        return doc.history().latestImport()
                .map(i -> m.get("weights.origin.imported", esc(i.fileName()), Format.dateTime(i.importedAt())))
                .orElse(m.get("weights.origin.unknown"));
    }

    private void exportWeights() {
        NetworkDocument doc = hub.doc();
        if (doc == null) return;
        WeightsOrigin o = doc.weightsOrigin();
        String name = o != null ? doc.name() + "_" + o.runId() + "_trial" + o.trial() + "_weights.csv" : doc.name() + "_weights.csv";
        Path target = prompts.saveTo(panel, ctx.workspace().resultDetails().resolve(name));
        if (target == null) return;
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            target = target.resolveSibling(target.getFileName() + ".csv");
        }
        try {
            WeightsCsv.export(doc.network(), target);
        } catch (IOException | RuntimeException e) {
            ctx.errors().show(panel, m.get("export.failed", target.getFileName()), m.get("export.failed.todo"), e);
            return;
        }
        prompts.saved(panel, target);
    }

    private void importWeights() {
        NetworkDocument doc = hub.doc();
        if (doc == null || hub.isBusy()) return;
        Path file = prompts.openFrom(panel, ctx.workspace().resultDetails());
        if (file == null) return;
        Network weights;
        try {
            weights = WeightsCsv.read(file, doc.structure());
        } catch (WeightsFileException e) {
            prompts.problem(panel, m.get("weights.import.bad", file.getFileName()), e.getMessage());
            return;
        } catch (IOException e) {
            prompts.problem(panel, m.get("weights.import.bad", file.getFileName()), m.get("weights.import.unreadable"));
            return;
        }
        int answer = prompts.confirmReplace(panel, replaceMessage(doc, file));
        if (answer == 1) {
            Optional<String> copy = NetworkCopies.saveCopy(panel, ctx, doc);
            if (copy.isEmpty()) return;
            notice.setText(m.get("train.copy.saved", copy.get()));
        } else if (answer != 0) {
            return;
        }
        doc.applyImportedWeights(weights, new WeightsImport(clock.instant(), file.getFileName().toString()));
        hub.refresh();
        notice.setText(answer == 1 ? m.get("weights.import.doneWithCopy", esc(file.getFileName().toString()), notice.getText())
                : m.get("weights.import.done", esc(file.getFileName().toString())));
    }

    /** Names exactly what will be replaced (UX-6). */
    String replaceMessage(NetworkDocument doc, Path file) {
        return m.get("weights.replace.message", doc.name(), currentWeights(m, doc), file.getFileName());
    }

    /** What the network's current weights are, e.g. "what it learned (trial 2 of run …, test score 97.20%)." */
    static String currentWeights(Messages m, NetworkDocument doc) {
        if (doc.status() == TrainingStatus.UNTRAINED) return m.get("weights.replace.random");
        Optional<TestRecord> score = doc.currentScore();
        String from = doc.weightsOrigin() != null
                ? m.get("weights.replace.fromTrial", doc.weightsOrigin().trial(), doc.weightsOrigin().runId())
                : doc.history().latestImport().map(i -> m.get("weights.replace.fromFile", i.fileName()))
                        .orElse(m.get("weights.replace.fromUnknown"));
        return score.map(s -> m.get("weights.replace.learnedScore", from, Format.percent(s.accuracy())))
                .orElse(m.get("weights.replace.learned", from));
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // For tests
    String originText() { return origin.getText(); }
    String noticeText() { return notice.getText(); }
    LayerModel layerModel() { return layers; }
    JButton exportButton() { return exportButton; }
    JButton importButton() { return importButton; }

    /** Layer, neurons, weights, smallest, largest, average weight. */
    static final class LayerModel extends AbstractTableModel {
        private final String[] columns;
        private Object[][] rows = new Object[0][];

        LayerModel(Messages m) {
            columns = new String[] {m.get("weights.col.layer"), m.get("weights.col.neurons"), m.get("weights.col.weights"),
                    m.get("weights.col.min"), m.get("weights.col.max"), m.get("weights.col.mean")};
            this.m = m;
        }

        private final Messages m;

        void set(Network n) {
            rows = new Object[n.layerCount()][];
            for (int l = 0; l < n.layerCount(); l++) {
                DenseLayer layer = n.layer(l);
                double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY, sum = 0;
                long count = 0;
                for (double[] row : layer.weights()) {
                    for (double w : row) {
                        min = Math.min(min, w);
                        max = Math.max(max, w);
                        sum += w;
                        count++;
                    }
                }
                String name = l == n.layerCount() - 1 ? m.get("weights.layer.output") : m.get("weights.layer.hidden", l + 1);
                rows[l] = new Object[] {name, Format.number(layer.size()), Format.number(count), number(min), number(max),
                        number(count == 0 ? 0 : sum / count)};
            }
            fireTableDataChanged();
        }

        private static String number(double v) {
            return String.format(Locale.ROOT, "%.4f", v);
        }

        @Override public int getRowCount() { return rows.length; }

        @Override public int getColumnCount() { return columns.length; }

        @Override public String getColumnName(int c) { return columns[c]; }

        @Override public Object getValueAt(int r, int c) { return rows[r][c]; }
    }

    /** The real dialogs. */
    private final class DialogPrompts implements Prompts {
        @Override public Path saveTo(Component parent, Path suggested) {
            try {
                Files.createDirectories(suggested.getParent());
            } catch (IOException ignored) {
                // The chooser just starts somewhere else.
            }
            JFileChooser fc = new JFileChooser(suggested.getParent().toFile()) {
                @Override public void approveSelection() {
                    File f = getSelectedFile();
                    if (f != null && f.exists()) {
                        int answer = JOptionPane.showConfirmDialog(this, m.get("export.replace", f.getName()),
                                m.get("weights.export.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                        if (answer != JOptionPane.YES_OPTION) return;
                    }
                    super.approveSelection();
                }
            };
            fc.setDialogTitle(m.get("weights.export.title"));
            fc.setFileFilter(new FileNameExtensionFilter(m.get("export.csvFiles"), "csv"));
            fc.setSelectedFile(suggested.toFile());
            return fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile().toPath() : null;
        }

        @Override public Path openFrom(Component parent, Path folder) {
            JFileChooser fc = new JFileChooser(Files.isDirectory(folder) ? folder.toFile() : null);
            fc.setDialogTitle(m.get("weights.import.title"));
            fc.setFileFilter(new FileNameExtensionFilter(m.get("export.csvFiles"), "csv"));
            return fc.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile().toPath() : null;
        }

        @Override public int confirmReplace(Component parent, String message) {
            String[] options = {m.get("weights.replace.yes"), m.get("weights.replace.copy"), m.get("unsaved.cancel")};
            return JOptionPane.showOptionDialog(parent, message, m.get("weights.replace.title"), JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[2]);
        }

        @Override public void saved(Component parent, Path written) {
            String[] buttons = {m.get("export.showFolder"), m.get("dialog.ok")};
            int choice = JOptionPane.showOptionDialog(parent, m.get("export.saved", written.getFileName(), written.getParent()),
                    m.get("weights.export.title"), JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                    buttons, buttons[1]);
            if (choice == 0) Folders.open(parent, m, written.getParent());
        }

        @Override public void problem(Component parent, String what, String detail) {
            ctx.errors().show(parent, what, detail, null);
        }
    }
}
