package io.github.glw011.ffnn.gui.digits;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.function.IntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.AccuracyBars;
import io.github.glw011.ffnn.gui.digits.DigitEntries.Entry;
import io.github.glw011.ffnn.gui.digits.DigitEntries.Filter;

/** The pictures a test got wrong (or right), drawn from their pixels (FR-70 to FR-73). */
public final class DigitViewer extends JDialog {
    private static final Logger LOG = Logger.getLogger(DigitViewer.class.getName());
    private static final int THUMB_SCALE = 2;
    private static final int BIG_SCALE = 8;

    private final Messages m;
    private final DigitRenderer renderer;
    private final Dataset data;
    private final ImageShape shape;
    private final DigitEntries entries;
    private final DefaultListModel<Entry> shown = new DefaultListModel<>();
    private final JList<Entry> grid = new JList<>(shown);
    private final Map<Integer, ImageIcon> thumbs = new LinkedHashMap<>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer, ImageIcon> eldest) { return size() > 3000; }
    };
    private final JComboBox<String> trueDigit;
    private final JComboBox<String> guessedDigit;
    private final JCheckBox showCorrect;
    private final JLabel count = new JLabel(" ");
    private final JLabel big = new JLabel();
    private final JLabel realLabel = new JLabel(" ");
    private final JLabel guessLabel = new JLabel(" ");
    private final JLabel where = new JLabel(" ");
    private final javax.swing.JTextArea noBars = new javax.swing.JTextArea();
    private final AccuracyBars bars = new AccuracyBars();
    private final JButton previous;
    private final JButton next;

    /**
     * Opens the viewer for a test: loads its pictures in the background, then shows the window. Explains
     * instead when the pictures aren't available or aren't images.
     */
    public static void open(Component parent, Messages m, DatasetLibrary library, NetworkDocument doc, TestRecord test) {
        open(parent, m, library, doc, test, Filter.MISTAKES);
    }

    /** The same, starting with {@code initial} picked in the filters (e.g. from a confusion-grid cell). */
    public static void open(Component parent, Messages m, DatasetLibrary library, NetworkDocument doc, TestRecord test,
                            Filter initial) {
        Optional<DatasetInfo> option = library.findByName(test.datasetName());
        if (option.isEmpty()) {
            JOptionPane.showMessageDialog(parent, m.get("viewer.noData", test.datasetName()), m.get("viewer.title"),
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (option.get().meta().image().isEmpty()) {
            JOptionPane.showMessageDialog(parent, m.get("viewer.notImages", test.datasetName()),
                    m.get("viewer.title"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        // Confidence for correct pictures needs the weights that took this test (tests only save it for mistakes).
        boolean sameWeights = doc.status().hasLearnedWeights() && test.origin() != null
                && test.origin().equals(doc.weightsOrigin());
        Network network = sameWeights ? doc.network().copy() : null;
        Component root = SwingUtilities.getRoot(parent);
        if (root != null) root.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        new SwingWorker<Dataset, Void>() {
            @Override protected Dataset doInBackground() throws java.io.IOException {
                return library.load(option.get());
            }

            @Override protected void done() {
                if (root != null) root.setCursor(null);
                Dataset data;
                try {
                    data = get();
                } catch (InterruptedException | ExecutionException e) {
                    LOG.log(Level.WARNING, "Couldn't load " + test.datasetName(), e);
                    JOptionPane.showMessageDialog(parent, m.get("viewer.noData", test.datasetName()), m.get("viewer.title"),
                            JOptionPane.WARNING_MESSAGE);
                    return;
                }
                Optional<ImageShape> shape = data.meta().image();
                if (shape.isEmpty()) {
                    JOptionPane.showMessageDialog(parent, m.get("viewer.notImages", test.datasetName()),
                            m.get("viewer.title"), JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                IntFunction<double[]> outputs = network == null ? null : i -> {
                    double[] in = new double[data.inputSize()];
                    data.copyInput(i, in);
                    return network.predict(in).probabilities();
                };
                DigitViewer v = new DigitViewer(parent, m, new GrayscaleRenderer(), data, shape.get(),
                        new DigitEntries(test.result(), data, outputs), doc.name(), test);
                if (!initial.equals(Filter.MISTAKES)) v.setFilter(initial.trueDigit(), initial.guessedDigit(), initial.showCorrect());
                v.setVisible(true);
            }
        }.execute();
    }

    DigitViewer(Component parent, Messages m, DigitRenderer renderer, Dataset data, ImageShape shape,
                DigitEntries entries, String networkName, TestRecord test) {
        super(SwingUtilities.getWindowAncestor(parent), m.get("viewer.title.of", networkName), ModalityType.MODELESS);
        this.m = m;
        this.renderer = renderer;
        this.data = data;
        this.shape = shape;
        this.entries = entries;

        String[] digits = new String[data.classCount() + 1];
        digits[0] = m.get("viewer.any");
        for (int d = 0; d < data.classCount(); d++) digits[d + 1] = String.valueOf(d);
        trueDigit = new JComboBox<>(digits);
        guessedDigit = new JComboBox<>(digits.clone());
        trueDigit.setToolTipText(m.get("viewer.real.tip"));
        guessedDigit.setToolTipText(m.get("viewer.guessed.tip"));
        showCorrect = new JCheckBox(m.get("viewer.showCorrect", Format.number(entries.correctCount())));
        showCorrect.setToolTipText(m.get("viewer.showCorrect.tip"));
        trueDigit.addActionListener(e -> applyFilter());
        guessedDigit.addActionListener(e -> applyFilter());
        showCorrect.addActionListener(e -> applyFilter());

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.add(new JLabel(m.get("viewer.real")));
        filters.add(trueDigit);
        filters.add(javax.swing.Box.createHorizontalStrut(Ui.GAP));
        filters.add(new JLabel(m.get("viewer.guessed")));
        filters.add(guessedDigit);
        filters.add(javax.swing.Box.createHorizontalStrut(Ui.GAP));
        filters.add(showCorrect);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(Ui.note("<html>" + m.get("viewer.explain", test.datasetName(), Format.dateTime(test.timestamp())) + "</html>"),
                BorderLayout.NORTH);
        top.add(filters, BorderLayout.CENTER);
        top.add(count, BorderLayout.SOUTH);

        int cell = shape.width() * THUMB_SCALE + 10;
        grid.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        grid.setVisibleRowCount(-1);
        grid.setFixedCellWidth(cell);
        grid.setFixedCellHeight(shape.height() * THUMB_SCALE + 10);
        grid.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        grid.setCellRenderer(new ThumbRenderer());
        grid.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });
        JScrollPane gridScroll = new JScrollPane(grid);
        gridScroll.getVerticalScrollBar().setUnitIncrement(cell);
        gridScroll.setPreferredSize(new Dimension(cell * 8 + 24, 420));

        previous = new JButton(m.get("viewer.previous"));
        next = new JButton(m.get("viewer.next"));
        previous.setToolTipText(m.get("viewer.previous.tip"));
        next.setToolTipText(m.get("viewer.next.tip"));
        previous.addActionListener(e -> move(-1));
        next.addActionListener(e -> move(1));
        bind(KeyEvent.VK_LEFT, "previous", () -> move(-1));
        bind(KeyEvent.VK_RIGHT, "next", () -> move(1));
        bind(KeyEvent.VK_ESCAPE, "close", this::dispose);

        big.setPreferredSize(new Dimension(shape.width() * BIG_SCALE, shape.height() * BIG_SCALE));
        big.setHorizontalAlignment(SwingConstants.CENTER);
        big.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
        realLabel.putClientProperty(FlatClientProperties.STYLE, "font: +6 bold");
        guessLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        where.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");
        noBars.setText(m.get("viewer.noBars"));
        noBars.setLineWrap(true);
        noBars.setWrapStyleWord(true);
        noBars.setEditable(false);
        noBars.setFocusable(false);
        noBars.setOpaque(false);
        noBars.setFont(UIManager.getFont("Label.font"));
        noBars.setForeground(UIManager.getColor("Label.disabledForeground"));
        noBars.setVisible(false);
        bars.setPreferredSize(new Dimension(shape.width() * BIG_SCALE + 120, 150));

        // A steady width (the longest possible guess line), so the grid doesn't change its number of
        // columns from one picture to the next.
        JPanel detail = new JPanel(new GridBagLayout()) {
            @Override public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                d.width = Math.max(d.width, detailWidth());
                return d;
            }
        };
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 6, 0);
        detail.add(big, c);
        detail.add(realLabel, c);
        detail.add(guessLabel, c);
        detail.add(where, c);
        detail.add(Ui.subheading(m.get("viewer.bars")), c);
        detail.add(bars, c);
        detail.add(noBars, c);
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        nav.add(previous);
        nav.add(next);
        detail.add(nav, c);
        c.weighty = 1;
        detail.add(new JLabel(), c);

        JPanel content = new JPanel(new BorderLayout(Ui.GAP, Ui.GAP));
        content.setBorder(Ui.padding(Ui.GAP));
        content.add(top, BorderLayout.NORTH);
        content.add(gridScroll, BorderLayout.CENTER);
        content.add(detail, BorderLayout.EAST);
        setContentPane(content);
        applyFilter();
        pack();
        setLocationRelativeTo(parent);
    }


    private void bind(int key, String name, Runnable action) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key, 0), name);
        getRootPane().getActionMap().put(name, new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
    }

    private static Integer digit(JComboBox<String> box) {
        return box.getSelectedIndex() <= 0 ? null : box.getSelectedIndex() - 1;
    }

    Filter filter() {
        return new Filter(digit(trueDigit), showCorrect.isSelected() ? null : digit(guessedDigit), showCorrect.isSelected());
    }

    void applyFilter() {
        guessedDigit.setEnabled(!showCorrect.isSelected());
        List<Entry> list = entries.filter(filter());
        shown.clear();
        shown.addAll(list);
        String what = showCorrect.isSelected() ? "viewer.count.correct" : "viewer.count.mistakes";
        count.setText(list.isEmpty() ? m.get("viewer.none") : m.get(what, Format.number(list.size())));
        if (!list.isEmpty()) grid.setSelectedIndex(0);
        else showSelected();
    }

    void move(int delta) {
        if (shown.isEmpty()) return;
        int i = Math.max(0, Math.min(shown.size() - 1, grid.getSelectedIndex() + delta));
        grid.setSelectedIndex(i);
        grid.ensureIndexIsVisible(i);
    }

    private void showSelected() {
        Entry e = grid.getSelectedValue();
        previous.setEnabled(e != null && grid.getSelectedIndex() > 0);
        next.setEnabled(e != null && grid.getSelectedIndex() < shown.size() - 1);
        if (e == null) {
            big.setIcon(null);
            realLabel.setText(" ");
            guessLabel.setText(" ");
            where.setText(" ");
            bars.setValues(new double[0], new String[0]);
            noBars.setVisible(false);
            return;
        }
        e = entries.withConfidence(e);
        big.setIcon(new ImageIcon(renderer.render(data, e.index(), shape, BIG_SCALE)));
        realLabel.setText(m.get("viewer.isA", e.trueLabel()));
        guessLabel.setText(Double.isNaN(e.confidence()) ? m.get("viewer.guess", e.guess())
                : m.get(e.correct() ? "viewer.guess.right" : "viewer.guess.wrong", e.guess(), Format.percent(e.confidence())));
        guessLabel.setForeground(e.correct() ? UIManager.getColor("Actions.Green") : UIManager.getColor("Actions.Red"));
        where.setText(m.get("viewer.where", Format.number(e.index() + 1)));
        if (e.probabilities() != null) {
            String[] labels = new String[e.probabilities().length];
            for (int d = 0; d < labels.length; d++) labels[d] = String.valueOf(d);
            bars.setValues(e.probabilities(), labels);
            bars.setVisible(true);
            noBars.setVisible(false);
        } else {
            bars.setVisible(false);
            noBars.setVisible(true);
        }
    }

    private int detailWidth() {
        java.awt.FontMetrics fm = guessLabel.getFontMetrics(guessLabel.getFont());
        int text = Math.max(fm.stringWidth(m.get("viewer.guess.right", 0, "100.00%")),
                fm.stringWidth(m.get("viewer.guess.wrong", 0, "100.00%")));
        return Math.max(text, Math.max(shape.width() * BIG_SCALE, bars.getPreferredSize().width)) + 8;
    }

    /** Thumbnails are drawn when a cell first scrolls into view, then kept in a small cache. */
    private final class ThumbRenderer extends DefaultListCellRenderer {
        @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                                                                boolean focus) {
            super.getListCellRendererComponent(list, "", index, selected, focus);
            Entry e = (Entry) value;
            setIcon(thumbs.computeIfAbsent(e.index(), i -> new ImageIcon(renderer.render(data, i, shape, THUMB_SCALE))));
            setHorizontalAlignment(CENTER);
            setToolTipText(m.get("viewer.thumb.tip", e.trueLabel(), e.guess()));
            Color edge = selected ? UIManager.getColor("Component.focusColor") : list.getBackground();
            setBorder(BorderFactory.createLineBorder(edge == null ? Color.BLUE : edge, 3));
            return this;
        }
    }

    /** For tests: what the grid shows now. */
    List<Entry> shownEntries() {
        return java.util.Collections.list(shown.elements());
    }

    int selectedIndex() {
        return grid.getSelectedIndex();
    }

    void setFilter(Integer real, Integer guessed, boolean correct) {
        trueDigit.setSelectedIndex(real == null ? 0 : real + 1);
        guessedDigit.setSelectedIndex(guessed == null ? 0 : guessed + 1);
        showCorrect.setSelected(correct);
        applyFilter();
    }

    String guessText() {
        return guessLabel.getText();
    }
}
