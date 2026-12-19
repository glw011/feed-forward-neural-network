package io.github.glw011.ffnn.gui.screens;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.data.DatasetMeta;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.datasets.DatasetText;
import io.github.glw011.ffnn.gui.datasets.ImportDatasetDialog;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.session.NetworkOpener;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.NetworkDiagram;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;
import io.github.glw011.ffnn.gui.widgets.SettingsFields;
import io.github.glw011.ffnn.gui.widgets.ValidatedField;

/** Making a new network (FR-20..FR-24): name, layers, neurons, and (in Advanced mode) more. */
public final class NewNetworkScreen implements Screen {
    public static final String ID = "new-network";

    private final AppContext ctx;
    private final Messages m;
    private final JPanel panel = new JPanel(new BorderLayout(Ui.GAP, Ui.GAP));

    private final ValidatedField name;
    private final JComboBox<DatasetInfo> dataset = new JComboBox<>();
    private final JButton importDataset;
    private final JLabel inputOutput = new JLabel();
    private final JSpinner layers = new JSpinner(new SpinnerNumberModel(SettingsLimits.DEFAULT_HIDDEN_LAYERS, 0,
            NetworkStructure.MAX_HIDDEN_LAYERS, 1));
    private final JSpinner neurons = new JSpinner(new SpinnerNumberModel(SettingsLimits.DEFAULT_NEURONS, 1,
            NetworkStructure.MAX_LAYER_SIZE, 1));
    private final JLabel mixedNote;
    private final JCheckBox sameSize;
    private final LayerTableModel layerModel = new LayerTableModel();
    private final JTable layerTable;
    private final SettingsFields training;
    private final NetworkDiagram diagram = new NetworkDiagram();
    private final JLabel paramCount = new JLabel();
    private final JButton create;
    private JScrollPane formScroll;

    /** The hidden layer sizes as they are now. */
    private final List<Integer> sizes = new ArrayList<>();
    private boolean updating;

    public NewNetworkScreen(AppContext ctx) {
        this.ctx = ctx;
        this.m = ctx.messages();
        panel.setBorder(Ui.padding(Ui.GAP * 2));

        name = new ValidatedField(24, NameValidator::problem);
        name.setHint(s -> ctx.networks().findExisting(s.trim()).map(existing -> m.get("new.name.exists", existing)));
        name.field().setToolTipText(m.get("new.name.tip"));
        name.field().setName("name");
        layers.setName("layers");
        neurons.setName("neurons");
        dataset.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                    boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof DatasetInfo d) setText(DatasetText.label(m, "dataset", d));
                return this;
            }
        });
        dataset.setToolTipText(m.get("new.dataset.tip"));
        dataset.setName("dataset");
        importDataset = new JButton(m.get("import.button"));
        importDataset.setToolTipText(m.get("import.button.tip"));
        importDataset.addActionListener(e -> ImportDatasetDialog.open(panel, ctx, DatasetRole.TRAINING, imported -> {
            reloadDatasets();
            if (imported.role() == DatasetRole.TRAINING) selectDataset(imported.id());
        }));
        layers.setToolTipText(m.get("new.layers.tip"));
        neurons.setToolTipText(m.get("new.neurons.tip"));
        mixedNote = Ui.note(m.get("new.mixedSizes"));
        sameSize = new JCheckBox("<html>" + m.get("new.sameSize") + "</html>", true);
        sameSize.setToolTipText(m.get("new.sameSize.tip"));
        layerTable = new JTable(layerModel);
        layerTable.setRowHeight(layerTable.getRowHeight() + 6);
        layerTable.setToolTipText(m.get("new.layerTable.tip"));

        training = new SettingsFields(m);

        create = Ui.primaryButton(m.get("new.create"));
        create.setMnemonic(KeyEvent.VK_C);
        create.addActionListener(e -> createNetwork());
        JButton cancel = new JButton(m.get("unsaved.cancel"));
        cancel.addActionListener(e -> ctx.navigator().show(HomeScreen.ID));

        panel.add(Ui.heading(m.get("new.heading")), BorderLayout.NORTH);
        JPanel middle = new JPanel(new GridBagLayout());
        GridBagConstraints mc = new GridBagConstraints();
        mc.fill = GridBagConstraints.BOTH;
        mc.weighty = 1;
        mc.weightx = 0.55;
        mc.insets = new Insets(0, 0, 0, Ui.GAP * 2);
        middle.add(buildForm(), mc);
        mc.weightx = 0.45;
        mc.insets = new Insets(0, 0, 0, 0);
        JComponent preview = buildPreview();
        preview.setPreferredSize(new java.awt.Dimension(10, 10));
        middle.add(preview, mc);
        panel.add(middle, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.GAP / 2, 0));
        buttons.add(cancel);
        buttons.add(create);
        panel.add(buttons, BorderLayout.SOUTH);

        layers.addChangeListener(e -> layersChanged());
        neurons.addChangeListener(e -> neuronsChanged());
        sameSize.addActionListener(e -> sameSizeToggled());
        dataset.addActionListener(e -> refresh());
        name.addChangeListener(this::refresh);
        training.addChangeListener(this::refresh);
        ctx.advanced().onChange(on -> advancedChanged());
    }

    private JComponent buildForm() {
        JPanel form = new ScrollablePanel(new GridBagLayout());
        Rows rows = new Rows(form);
        rows.add(m.get("new.name"), name);
        JPanel datasetRow = new JPanel(new BorderLayout(0, 6));
        datasetRow.add(dataset, BorderLayout.CENTER);
        datasetRow.add(left(importDataset), BorderLayout.SOUTH);
        ctx.advanced().register(importDataset);
        rows.add(m.get("new.dataset"), datasetRow);
        rows.add("", inputOutput);
        rows.add(m.get("new.layers"), left(layers));
        rows.add(m.get("new.neurons"), left(neurons));
        rows.add("", mixedNote);

        JPanel perLayer = new JPanel(new BorderLayout(0, 4));
        perLayer.add(sameSize, BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(layerTable);
        java.awt.Dimension tableSize = new java.awt.Dimension(240, 170);
        tableScroll.setPreferredSize(tableSize);
        tableScroll.setMinimumSize(tableSize);
        perLayer.add(tableScroll, BorderLayout.CENTER);
        JLabel perLayerLabel = rows.add(m.get("new.perLayer"), perLayer);
        ctx.advanced().register(perLayerLabel);
        ctx.advanced().register(perLayer);

        rows.wide(Ui.subheading(m.get("new.training")), Ui.GAP);
        JLabel trainingNote = Ui.note(m.get("new.training.readOnly"));
        rows.wide(trainingNote, 0);
        ctx.advanced().onChange(on -> trainingNote.setVisible(!on));
        rows.add(m.get("settings.epochs"), left(training.epochs()));
        rows.add(m.get("settings.batch"), left(training.batch()));
        rows.add(m.get("settings.learningRate"), left(training.learningRate()));
        rows.filler();

        JScrollPane scroll = new JScrollPane(form);
        formScroll = scroll;
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new java.awt.Dimension(10, 10));
        return scroll;
    }

    /** Lays out label + field rows in a two-column grid. */
    private static final class Rows {
        private final JPanel form;
        private int row;

        Rows(JPanel form) {
            this.form = form;
        }

        JLabel add(String label, JComponent field) {
            GridBagConstraints l = new GridBagConstraints();
            l.gridx = 0;
            l.gridy = row;
            l.anchor = GridBagConstraints.NORTHWEST;
            l.insets = new Insets(10, 0, 4, Ui.GAP);
            JLabel jl = new JLabel(label);
            form.add(jl, l);
            GridBagConstraints f = new GridBagConstraints();
            f.gridx = 1;
            f.gridy = row++;
            f.fill = GridBagConstraints.HORIZONTAL;
            f.weightx = 1;
            f.anchor = GridBagConstraints.NORTHWEST;
            f.insets = new Insets(6, 0, 4, 0);
            form.add(field, f);
            return jl;
        }

        void wide(JComponent c, int topGap) {
            GridBagConstraints h = new GridBagConstraints();
            h.gridx = 0;
            h.gridy = row++;
            h.gridwidth = 2;
            h.anchor = GridBagConstraints.WEST;
            h.insets = new Insets(topGap, 0, 0, 0);
            form.add(c, h);
        }

        void filler() {
            GridBagConstraints g = new GridBagConstraints();
            g.gridx = 0;
            g.gridy = row++;
            g.weighty = 1;
            form.add(new JLabel(), g);
        }
    }

    private JComponent buildPreview() {
        JPanel preview = new JPanel(new BorderLayout(0, 8));
        preview.add(Ui.subheading(m.get("new.preview")), BorderLayout.NORTH);
        diagram.setLabels(m.get("diagram.input"), m.get("diagram.output"));
        diagram.setSummaries(m.get("diagram.sameSize"), m.get("diagram.mixed"));
        preview.add(diagram, BorderLayout.CENTER);
        paramCount.setToolTipText(m.get("new.params.tip"));
        preview.add(paramCount, BorderLayout.SOUTH);
        return preview;
    }

    private static JComponent left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.add(c);
        return p;
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return panel; }

    @Override public String title() { return m.get("new.title"); }

    @Override public void onShow() {
        reset();
        SwingUtilities.invokeLater(() -> {
            var root = SwingUtilities.getRootPane(panel);
            if (root != null) root.setDefaultButton(create);
            name.field().requestFocusInWindow();
            name.field().selectAll();
            // Start at the top: laying out the per-layer table (Advanced mode) can leave the form scrolled down.
            SwingUtilities.invokeLater(() -> formScroll.getViewport().setViewPosition(new java.awt.Point(0, 0)));
        });
    }

    @Override public void onHide() {
        var root = SwingUtilities.getRootPane(panel);
        if (root != null && root.getDefaultButton() == create) root.setDefaultButton(null);
    }

    /** Fills the picker with every training dataset, keeping the selection if it's still there. */
    void reloadDatasets() {
        DatasetInfo selected = (DatasetInfo) dataset.getSelectedItem();
        boolean was = updating;
        updating = true;
        dataset.removeAllItems();
        for (DatasetInfo d : ctx.datasets().list(DatasetRole.TRAINING)) dataset.addItem(d);
        updating = was;
        if (selected != null) selectDataset(selected.id());
        refresh();
    }

    private void selectDataset(String id) {
        for (int i = 0; i < dataset.getItemCount(); i++) {
            if (dataset.getItemAt(i).id().equals(id)) dataset.setSelectedIndex(i);
        }
    }

    /** Back to the defaults, with a name that isn't taken yet. */
    void reset() {
        reloadDatasets();
        updating = true;
        if (dataset.getItemCount() > 0) dataset.setSelectedIndex(0);
        name.setText(suggestName());
        layers.setValue(SettingsLimits.DEFAULT_HIDDEN_LAYERS);
        neurons.setValue(SettingsLimits.DEFAULT_NEURONS);
        sameSize.setSelected(true);
        sizes.clear();
        for (int i = 0; i < SettingsLimits.DEFAULT_HIDDEN_LAYERS; i++) sizes.add(SettingsLimits.DEFAULT_NEURONS);
        training.set(SettingsLimits.DEFAULT_TRAINING);
        updating = false;
        layerModel.fireTableDataChanged();
        refresh();
    }

    private String suggestName() {
        for (int i = 1; ; i++) {
            String candidate = m.get("new.defaultName", i);
            if (ctx.networks().findExisting(candidate).isEmpty()) return candidate;
        }
    }

    private void layersChanged() {
        int count = (Integer) layers.getValue();
        int fill = perLayerMode() && !sizes.isEmpty() ? sizes.get(sizes.size() - 1) : (Integer) neurons.getValue();
        while (sizes.size() < count) sizes.add(fill);
        while (sizes.size() > count) sizes.remove(sizes.size() - 1);
        layerModel.fireTableDataChanged();
        refresh();
    }

    private void neuronsChanged() {
        if (updating) return;
        int n = (Integer) neurons.getValue();
        if (!perLayerMode() && allSame()) {
            for (int i = 0; i < sizes.size(); i++) sizes.set(i, n);
            layerModel.fireTableDataChanged();
        }
        refresh();
    }

    private void sameSizeToggled() {
        if (sameSize.isSelected() && !allSame()) {
            int first = sizes.get(0);
            int answer = JOptionPane.showConfirmDialog(panel, m.get("new.sameSize.confirm", first), m.get("new.sameSize"),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                sameSize.setSelected(false);
                return;
            }
            for (int i = 0; i < sizes.size(); i++) sizes.set(i, first);
            updating = true;
            neurons.setValue(first);
            updating = false;
            layerModel.fireTableDataChanged();
        }
        refresh();
    }

    private void advancedChanged() {
        boolean on = ctx.advanced().enabled();
        training.setEditable(on);
        refresh();
    }

    /** Advanced mode with "same size" off: sizes come from the per-layer table. */
    private boolean perLayerMode() {
        return ctx.advanced().enabled() && !sameSize.isSelected();
    }

    private boolean allSame() {
        return sizes.stream().distinct().count() <= 1;
    }

    /** Updates everything that depends on the inputs: diagram, counts, enabled states. */
    private void refresh() {
        if (updating) return;
        DatasetInfo info = (DatasetInfo) dataset.getSelectedItem();
        if (info == null) return;
        DatasetMeta d = info.meta();
        inputOutput.setText("<html>" + m.get("new.inputOutput", d.inputSize(), d.classCount()) + "</html>");
        inputOutput.setToolTipText(m.get("new.inputOutput.tip"));

        boolean mixed = !allSame();
        boolean perLayer = perLayerMode();
        neurons.setEnabled(!perLayer && !mixed);
        mixedNote.setVisible(mixed && !ctx.advanced().enabled());
        layerTable.setEnabled(perLayer);

        diagram.setLayers(d.inputSize(), sizes, d.classCount());
        long params = NetworkStructure.of(d.inputSize(), sizes, d.classCount()).parameterCount();
        paramCount.setText(m.get("new.params", Format.number(params)));

        create.setEnabled(name.isValueValid() && training.isValid());
        create.setToolTipText(create.isEnabled() ? m.get("new.create.tip") : m.get("new.create.fix"));
    }

    private void createNetwork() {
        if (!create.isEnabled()) return;
        String networkName = name.text().trim();
        Optional<String> existing = ctx.networks().findExisting(networkName);
        if (existing.isPresent() && !confirmReplace(existing.get())) return;

        DatasetInfo d = (DatasetInfo) dataset.getSelectedItem();
        NetworkStructure structure = NetworkStructure.of(d.meta().inputSize(), sizes, d.meta().classCount());
        TrainingSettings settings = training.value();
        NetworkDocument doc = NetworkDocument.createNew(networkName, structure, settings,
                ThreadLocalRandom.current().nextLong(1, 1_000_000_000L), d.id());
        try {
            if (existing.isPresent()) {
                ctx.networks().delete(existing.get());
                ctx.prefs().removeRecentNetwork(existing.get());
            }
            ctx.networks().save(doc);
        } catch (IOException e) {
            ctx.errors().show(panel, m.get("save.failed", networkName), m.get("save.failed.todo"), e);
            return;
        }
        NetworkOpener.show(ctx, doc);
    }

    /** Pick another name, or Replace (which asks a second time). */
    private boolean confirmReplace(String existing) {
        String[] options = {m.get("new.exists.pick"), m.get("new.exists.replace", existing)};
        int answer = JOptionPane.showOptionDialog(panel, m.get("new.exists.message", existing), m.get("new.exists.title"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        if (answer == 1) {
            String[] sure = {m.get("new.exists.replaceYes"), m.get("unsaved.cancel")};
            int really = JOptionPane.showOptionDialog(panel, m.get("new.exists.sure", existing), m.get("new.exists.title"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, sure, sure[1]);
            if (really == 0) return true;
        }
        name.field().requestFocusInWindow();
        name.field().selectAll();
        return false;
    }

    /** Layer number and size; sizes editable only in Advanced mode with "same size" off. */
    private final class LayerTableModel extends AbstractTableModel {
        @Override public int getRowCount() { return sizes.size(); }

        @Override public int getColumnCount() { return 2; }

        @Override public String getColumnName(int c) {
            return c == 0 ? m.get("new.layerTable.layer") : m.get("new.layerTable.neurons");
        }

        @Override public Class<?> getColumnClass(int c) { return Integer.class; }

        @Override public Object getValueAt(int r, int c) { return c == 0 ? r + 1 : sizes.get(r); }

        @Override public boolean isCellEditable(int r, int c) {
            return c == 1 && perLayerMode();
        }

        @Override public void setValueAt(Object value, int r, int c) {
            if (!(value instanceof Integer v)) return;
            sizes.set(r, Math.max(1, Math.min(NetworkStructure.MAX_LAYER_SIZE, v)));
            fireTableCellUpdated(r, c);
            refresh();
        }
    }
}
