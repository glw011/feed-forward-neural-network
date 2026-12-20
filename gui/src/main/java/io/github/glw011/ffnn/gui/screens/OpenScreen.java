package io.github.glw011.ffnn.gui.screens;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

import io.github.glw011.ffnn.app.persist.NetworkSummary;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.session.NetworkOpener;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;

/** Every saved network in a table (FR-11), with Open and Delete (FR-14). */
public final class OpenScreen implements Screen {
    public static final String ID = "open";
    private static final String LIST = "list", EMPTY = "empty";

    private final AppContext ctx;
    private final JPanel panel = new JPanel(new BorderLayout(0, Ui.GAP));
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final Model model;
    private final JTable table;
    private final JButton open;
    private final JButton delete;

    public OpenScreen(AppContext ctx) {
        this.ctx = ctx;
        Messages m = ctx.messages();
        panel.setBorder(Ui.padding(Ui.GAP * 2));
        panel.add(Ui.heading(m.get("open.heading")), BorderLayout.NORTH);

        model = new Model(m);
        table = Ui.tabLeaves(new JTable(model));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(table.getRowHeight() + 10);
        table.setFillsViewportHeight(true);
        TableRowSorter<Model> sorter = new TableRowSorter<>(model);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        sorter.setComparator(0, String.CASE_INSENSITIVE_ORDER);
        table.setRowSorter(sorter);
        table.setDefaultRenderer(Double.class, renderer(v -> v == null ? m.get("format.none") : Format.percent((Double) v), SwingConstants.RIGHT));
        table.setDefaultRenderer(Instant.class, renderer(v -> Format.dateTime((Instant) v), SwingConstants.LEFT));
        table.setDefaultRenderer(Integer.class, renderer(v -> v == null ? "" : String.valueOf(v), SwingConstants.CENTER));
        int[] widths = {220, 80, 180, 170, 110, 200};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        open = Ui.primaryButton(m.get("open.open"));
        open.setMnemonic(KeyEvent.VK_O);
        open.addActionListener(e -> openSelected());
        delete = new JButton(m.get("open.delete"));
        delete.setToolTipText(m.get("open.delete.tip"));
        delete.setMnemonic(KeyEvent.VK_D);
        delete.addActionListener(e -> deleteSelected());

        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) openSelected();
            }
        });
        bindKey(KeyEvent.VK_ENTER, "openSelected", this::openSelected);
        bindKey(KeyEvent.VK_DELETE, "deleteSelected", this::deleteSelected);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.GAP / 2, 0));
        buttons.add(delete);
        buttons.add(open);

        JPanel list = new JPanel(new BorderLayout(0, Ui.GAP));
        list.add(new JScrollPane(table), BorderLayout.CENTER);
        list.add(buttons, BorderLayout.SOUTH);

        JPanel empty = new JPanel(new GridBagLayout());
        JPanel emptyColumn = new JPanel();
        emptyColumn.setLayout(new BoxLayout(emptyColumn, BoxLayout.Y_AXIS));
        var emptyText = Ui.subheading(m.get("home.empty"));
        emptyText.setAlignmentX(0.5f);
        JButton create = Ui.primaryButton(m.get("home.create"));
        create.setAlignmentX(0.5f);
        create.addActionListener(e -> ctx.navigator().show(NewNetworkScreen.ID));
        emptyColumn.add(emptyText);
        emptyColumn.add(javax.swing.Box.createVerticalStrut(Ui.GAP));
        emptyColumn.add(create);
        empty.add(emptyColumn);

        body.add(list, LIST);
        body.add(empty, EMPTY);
        panel.add(body, BorderLayout.CENTER);
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return panel; }

    @Override public String title() { return ctx.messages().get("open.title"); }

    @Override public void onShow() {
        refresh();
        SwingUtilities.invokeLater(() -> {
            var root = SwingUtilities.getRootPane(panel);
            if (root != null) root.setDefaultButton(null);
            table.requestFocusInWindow();
        });
    }

    void refresh() {
        model.set(ctx.networks().list());
        cards.show(body, model.rows.isEmpty() ? EMPTY : LIST);
        selectFirstReadable();
        updateButtons();
    }

    private void selectFirstReadable() {
        for (int view = 0; view < table.getRowCount(); view++) {
            if (model.rows.get(table.convertRowIndexToModel(view)).readable()) {
                table.setRowSelectionInterval(view, view);
                return;
            }
        }
        if (table.getRowCount() > 0) table.setRowSelectionInterval(0, 0);
    }

    private NetworkSummary selected() {
        int view = table.getSelectedRow();
        return view < 0 ? null : model.rows.get(table.convertRowIndexToModel(view));
    }

    private void updateButtons() {
        NetworkSummary s = selected();
        open.setEnabled(s != null && s.readable());
        open.setToolTipText(s != null && !s.readable() ? s.problem() : ctx.messages().get("open.open.tip"));
        delete.setEnabled(s != null);
    }

    private void openSelected() {
        NetworkSummary s = selected();
        if (s == null) return;
        if (!s.readable()) {
            ctx.errors().show(panel, ctx.messages().get("open.cantOpen", s.name(), s.problem()),
                    ctx.messages().get("open.failed.todo"), null);
            return;
        }
        NetworkOpener.open(ctx, panel, s.name());
    }

    private void deleteSelected() {
        NetworkSummary s = selected();
        if (s == null) return;
        Messages m = ctx.messages();
        String[] options = {m.get("delete.yes"), m.get("unsaved.cancel")};
        int answer = JOptionPane.showOptionDialog(panel, deleteMessage(m, s), m.get("delete.title"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        if (answer != 0) return;
        try {
            ctx.networks().delete(s.name());
            ctx.prefs().removeRecentNetwork(s.name());
        } catch (IOException e) {
            ctx.errors().show(panel, m.get("delete.failed", s.name()), m.get("delete.failed.todo"), e);
        }
        refresh();
    }

    /** Names exactly what deleting loses (UX-6). */
    static String deleteMessage(Messages m, NetworkSummary s) {
        String best = s.bestAccuracy() == null ? "" : m.get("delete.best", Format.percent(s.bestAccuracy()));
        return m.get("delete.confirm", s.name(), s.structure(), best);
    }

    private void bindKey(int key, String name, Runnable action) {
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), name);
        table.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private static DefaultTableCellRenderer renderer(java.util.function.Function<Object, String> text, int align) {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
            @Override protected void setValue(Object value) {
                setText(text.apply(value));
            }
        };
        r.setHorizontalAlignment(align);
        return r;
    }

    /** Table rows: one per saved network. */
    static final class Model extends AbstractTableModel {
        private final Messages m;
        private final String[] columns;
        final List<NetworkSummary> rows = new ArrayList<>();

        Model(Messages m) {
            this.m = m;
            columns = new String[] {m.get("open.col.name"), m.get("open.col.layers"), m.get("open.col.sizes"),
                    m.get("open.col.status"), m.get("open.col.best"), m.get("open.col.modified")};
        }

        void set(List<NetworkSummary> list) {
            rows.clear();
            rows.addAll(list);
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return rows.size(); }

        @Override public int getColumnCount() { return columns.length; }

        @Override public String getColumnName(int c) { return columns[c]; }

        @Override public Class<?> getColumnClass(int c) {
            return switch (c) {
                case 1 -> Integer.class;
                case 4 -> Double.class;
                case 5 -> Instant.class;
                default -> String.class;
            };
        }

        @Override public Object getValueAt(int r, int c) {
            NetworkSummary s = rows.get(r);
            if (!s.readable()) {
                return switch (c) {
                    case 0 -> s.name();
                    case 3 -> s.problem();
                    case 5 -> s.lastModified();
                    default -> null;
                };
            }
            return switch (c) {
                case 0 -> s.name();
                case 1 -> s.hiddenLayers();
                case 2 -> Format.layerSizes(s.hiddenSizes(), m);
                case 3 -> Format.status(s.status(), m);
                case 4 -> s.bestAccuracy();
                case 5 -> s.lastModified();
                default -> null;
            };
        }
    }
}
