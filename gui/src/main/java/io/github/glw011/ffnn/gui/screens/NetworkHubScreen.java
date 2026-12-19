package io.github.glw011.ffnn.gui.screens;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.JRootPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.hub.HubContext;
import io.github.glw011.ffnn.gui.hub.HubTab;
import io.github.glw011.ffnn.gui.hub.HubTabs;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.Badge;
import io.github.glw011.ffnn.gui.widgets.NameDialog;
import io.github.glw011.ffnn.gui.widgets.NetworkDiagram;

/** Everything about one open network (FR-3x): a header, actions, and the tabs. */
public final class NetworkHubScreen implements Screen {
    public static final String ID = "hub";
    static final Color UNTRAINED = new Color(0x8A9BB0), TRAINED = new Color(0x43A047), RETRAIN = new Color(0xE69500);

    private final AppContext ctx;
    private final Messages m;
    private final HubContext hub;
    /** Every tab, and the ones shown now (advanced-only tabs only appear in Advanced mode). */
    private final List<HubTab> allTabs;
    private final List<HubTab> tabs = new java.util.ArrayList<>();
    private boolean syncingTabs;
    private final JPanel panel = new JPanel(new BorderLayout(0, Ui.GAP));
    private final JLabel name = Ui.heading("");
    private final Badge status = new Badge();
    private final JLabel structure = new JLabel();
    private final JLabel settings = new JLabel();
    private final JLabel scores = new JLabel();
    private final NetworkDiagram diagram = new NetworkDiagram();
    private final JPanel banner = new JPanel(new BorderLayout());
    private final JTabbedPane tabPane = new JTabbedPane();
    private final Consumer<NetworkDocument> docListener = d -> documentChanged();
    private NetworkDocument bound;

    public NetworkHubScreen(AppContext ctx) {
        this.ctx = ctx;
        this.m = ctx.messages();
        this.hub = HubContext.create(ctx);
        panel.setBorder(Ui.padding(Ui.GAP * 2));

        JButton save = hub.changesNetwork(new JButton(m.get("hub.save")));
        save.setToolTipText(m.get("hub.save.tip"));
        save.addActionListener(e -> save());
        JButton saveAs = hub.changesNetwork(new JButton(m.get("hub.saveAs")));
        saveAs.setToolTipText(m.get("hub.saveAs.tip"));
        saveAs.addActionListener(e -> saveAs());
        JButton rename = hub.changesNetwork(new JButton(m.get("hub.rename")));
        rename.setToolTipText(m.get("hub.rename.tip"));
        rename.addActionListener(e -> rename());
        int menu = Ui.menuShortcutMask();
        panel.registerKeyboardAction(e -> { if (!hub.isBusy()) save(); }, KeyStroke.getKeyStroke(KeyEvent.VK_S, menu),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.add(save);
        actions.add(saveAs);
        actions.add(rename);

        JPanel nameAndStatus = new JPanel(new NameThenBadge(Ui.GAP));
        nameAndStatus.add(name);
        nameAndStatus.add(status);
        JPanel titleBar = new JPanel(new BorderLayout(Ui.GAP, 0));
        titleBar.add(nameAndStatus, BorderLayout.CENTER);
        titleBar.add(actions, BorderLayout.EAST);

        JPanel info = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(2, 0, 2, 0);
        info.add(structure, c);
        info.add(settings, c);
        scores.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        c.insets = new Insets(10, 0, 2, 0);
        info.add(scores, c);
        c.weighty = 1;
        info.add(new JLabel(), c);
        status.setToolTipText(m.get("hub.status.tip"));
        settings.setToolTipText(m.get("hub.settings.tip"));

        diagram.setLabels(m.get("diagram.input"), m.get("diagram.output"));
        diagram.setSummaries(m.get("diagram.sameSize"), m.get("diagram.mixed"));
        diagram.setPreferredSize(new java.awt.Dimension(360, 170));

        JPanel details = new JPanel(new BorderLayout(Ui.GAP, 0));
        details.add(info, BorderLayout.CENTER);
        details.add(diagram, BorderLayout.EAST);

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.add(titleBar, BorderLayout.NORTH);
        header.add(details, BorderLayout.CENTER);

        JLabel bannerText = new JLabel(m.get("hub.retrainBanner"));
        bannerText.setForeground(new Color(0x5D4300));
        banner.add(bannerText, BorderLayout.CENTER);
        banner.setBackground(new Color(0xFFF3CD));
        banner.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xE6C460)),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));

        JPanel top = new JPanel(new BorderLayout(0, Ui.GAP));
        top.add(header, BorderLayout.CENTER);
        top.add(banner, BorderLayout.SOUTH);
        panel.add(top, BorderLayout.NORTH);

        allTabs = HubTabs.create(hub);
        tabPane.addChangeListener(e -> {
            int i = tabPane.getSelectedIndex();
            if (!syncingTabs && i >= 0 && i < tabs.size()) tabs.get(i).onSelected();
            applyDefaultButton();
        });
        ctx.advanced().onChange(on -> syncTabs());
        tabPane.putClientProperty(FlatClientProperties.STYLE, "font: +2");
        panel.add(tabPane, BorderLayout.CENTER);
        panel.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                setCompact(panel.getHeight() < COMPACT_BELOW);
            }
        });

        ctx.session().addListener(d -> {
            if (ctx.navigator().current() == this) bind(d);
        });
    }

    /** Below this height (a laptop-sized window or smaller) the header shrinks so the tabs keep room (UX-2). */
    static final int COMPACT_BELOW = 680;
    private Boolean compact;

    void setCompact(boolean on) {
        if (Boolean.valueOf(on).equals(compact)) return;
        compact = on;
        panel.setBorder(Ui.padding(on ? Ui.GAP : Ui.GAP * 2));
        ((BorderLayout) panel.getLayout()).setVgap(on ? Ui.GAP / 2 : Ui.GAP);
        diagram.setPreferredSize(new java.awt.Dimension(on ? 300 : 360, on ? 110 : 170));
        panel.revalidate();
        panel.repaint();
    }

    boolean isCompact() { return Boolean.TRUE.equals(compact); }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return panel; }

    /** The name, with a dot when there are unsaved changes. */
    @Override public String title() {
        NetworkDocument doc = ctx.session().current();
        if (doc == null) return null;
        return doc.isDirty() ? doc.name() + "  •" : doc.name();
    }

    @Override public void onShow() {
        bind(ctx.session().current());
        if (tabPane.getTabCount() > 0) tabPane.setSelectedIndex(0);
        applyDefaultButton();
    }

    /** Enter presses the selected tab's main button (UX-3). */
    private void applyDefaultButton() {
        SwingUtilities.invokeLater(() -> {
            JRootPane root = SwingUtilities.getRootPane(panel);
            if (root == null || ctx.navigator().current() != this) return;
            int i = tabPane.getSelectedIndex();
            root.setDefaultButton(i >= 0 && i < tabs.size() ? tabs.get(i).defaultButton() : null);
        });
    }

    @Override public void onHide() {
        JRootPane root = SwingUtilities.getRootPane(panel);
        if (root != null) root.setDefaultButton(null);
        bind(null);
        ctx.session().close();
    }

    @Override public boolean canLeave() {
        if (hub.isBusy()) {
            JOptionPane.showMessageDialog(panel, m.get("hub.busy"), m.get("busy.what"), JOptionPane.INFORMATION_MESSAGE);
            return false;
        }
        return ctx.session().confirmLeave(panel);
    }

    private void bind(NetworkDocument doc) {
        if (bound != null) bound.removeListener(docListener);
        bound = doc;
        if (doc != null) {
            doc.addListener(docListener);
            documentChanged();
        }
    }

    private void documentChanged() {
        NetworkDocument doc = bound;
        if (doc == null) return;
        name.setText(doc.name());
        TrainingStatus s = doc.status();
        status.set(Format.status(s, m), switch (s) {
            case UNTRAINED -> UNTRAINED;
            case NEEDS_RETRAINING -> RETRAIN;
            default -> TRAINED;
        });
        List<Integer> hidden = doc.structure().hiddenSizes();
        String layersText = hidden.isEmpty() ? m.get("hub.layers.none")
                : hidden.size() == 1 ? m.get("hub.layers.one", hidden.get(0))
                : m.get("hub.layers.many", hidden.size(), Format.layerSizes(hidden, m));
        structure.setText(m.get("hub.structure", layersText, Format.number(doc.structure().parameterCount())));
        TrainingSettings t = doc.settings();
        settings.setText(m.get("hub.settings", t.epochs(), t.batchSize(), Format.decimal(t.learningRate())));
        Optional<TestRecord> best = doc.history().bestTest(), current = doc.currentScore();
        if (best.isEmpty()) scores.setText(m.get("hub.notTested"));
        else if (current.isEmpty()) scores.setText(m.get("hub.scores.bestOnly", Format.percent(best.get().accuracy())));
        else scores.setText(m.get("hub.scores", Format.percent(current.get().accuracy()), Format.percent(best.get().accuracy())));
        diagram.setLayers(doc.structure().inputSize(), doc.structure().hiddenSizes(), doc.structure().outputSize());
        banner.setVisible(s == TrainingStatus.NEEDS_RETRAINING);
        hub.refresh();
        for (HubTab tab : allTabs) tab.documentChanged(doc);
        ctx.navigator().refresh();
    }

    /** Shows the tabs for the current mode, keeping the selected one if it is still there. */
    private void syncTabs() {
        int index = tabPane.getSelectedIndex();
        HubTab selected = index >= 0 && index < tabs.size() ? tabs.get(index) : null;
        syncingTabs = true;
        try {
            tabPane.removeAll();
            tabs.clear();
            for (HubTab t : allTabs) {
                if (t.advancedOnly() && !ctx.advanced().enabled()) continue;
                tabs.add(t);
                tabPane.addTab(t.title(), t.component());
            }
            int keep = selected == null ? -1 : tabs.indexOf(selected);
            if (!tabs.isEmpty()) tabPane.setSelectedIndex(Math.max(keep, 0));
        } finally {
            syncingTabs = false;
        }
        if (selected != null && !tabs.contains(selected) && !tabs.isEmpty()) tabs.get(0).onSelected();
    }

    /** For tests: the titles of the tabs shown now. */
    List<String> tabTitles() {
        java.util.List<String> titles = new java.util.ArrayList<>();
        for (int i = 0; i < tabPane.getTabCount(); i++) titles.add(tabPane.getTitleAt(i));
        return titles;
    }

    /** For tests: the shared hub state. */
    HubContext hub() {
        return hub;
    }

    /** For tests: whether the needs-retraining banner is showing. */
    boolean bannerShown() {
        return banner.isVisible();
    }

    private boolean save() {
        return ctx.session().save(panel);
    }

    /** Saves a copy under a new name and opens the copy (the original keeps its last saved state). */
    private void saveAs() {
        NetworkDocument doc = bound;
        if (doc == null) return;
        Optional<String> newName = NameDialog.ask(panel, m, m.get("hub.saveAs.title"), m.get("hub.saveAs.prompt"),
                m.get("hub.saveAs.default", doc.name()), this::newNameProblem);
        if (newName.isEmpty()) return;
        NetworkDocument copy = new NetworkDocument(newName.get(), doc.network().copy(), doc.settings(), doc.status(),
                doc.weightsOrigin(), doc.history().copy(), doc.trainingDataset());
        try {
            ctx.networks().save(copy);
        } catch (IOException e) {
            ctx.errors().show(panel, m.get("save.failed", copy.name()), m.get("save.failed.todo"), e);
            return;
        }
        ctx.session().open(copy);
    }

    /** Renames the network and its file (this also saves it). */
    private void rename() {
        NetworkDocument doc = bound;
        if (doc == null) return;
        String old = doc.name();
        Optional<String> newName = NameDialog.ask(panel, m, m.get("hub.rename.title"), m.get("hub.rename.prompt"), old,
                s -> s.trim().equalsIgnoreCase(old) && !s.trim().equals(old) ? NameValidator.problem(s) : newNameProblem(s));
        if (newName.isEmpty() || newName.get().equals(old)) return;
        try {
            ctx.networks().rename(doc, newName.get());
            ctx.prefs().renameRecentNetwork(old, newName.get());
            ctx.prefs().setLastNetwork(newName.get());
        } catch (IOException e) {
            ctx.errors().show(panel, m.get("hub.rename.failed", old), m.get("save.failed.todo"), e);
        }
    }

    private Optional<String> newNameProblem(String s) {
        Optional<String> p = NameValidator.problem(s);
        if (p.isPresent()) return p;
        return ctx.networks().findExisting(s.trim()).map(existing -> m.get("hub.nameTaken", existing));
    }

    /**
     * The name, then the status badge right after it. When space is short the badge keeps its full size and
     * the name is shortened ("My netw…") instead (UX-2: large text on a small screen).
     */
    static final class NameThenBadge implements java.awt.LayoutManager {
        private final int gap;

        NameThenBadge(int gap) { this.gap = gap; }

        @Override public void addLayoutComponent(String n, java.awt.Component c) {}
        @Override public void removeLayoutComponent(java.awt.Component c) {}

        @Override public java.awt.Dimension preferredLayoutSize(java.awt.Container p) {
            java.awt.Dimension a = p.getComponent(0).getPreferredSize(), b = p.getComponent(1).getPreferredSize();
            Insets in = p.getInsets();
            return new java.awt.Dimension(a.width + gap + b.width + in.left + in.right,
                    Math.max(a.height, b.height) + in.top + in.bottom);
        }

        @Override public java.awt.Dimension minimumLayoutSize(java.awt.Container p) {
            java.awt.Dimension b = p.getComponent(1).getPreferredSize();
            Insets in = p.getInsets();
            return new java.awt.Dimension(gap + b.width + in.left + in.right, preferredLayoutSize(p).height);
        }

        @Override public void layoutContainer(java.awt.Container p) {
            java.awt.Component nameLabel = p.getComponent(0), badge = p.getComponent(1);
            Insets in = p.getInsets();
            int w = p.getWidth() - in.left - in.right, h = p.getHeight() - in.top - in.bottom;
            java.awt.Dimension a = nameLabel.getPreferredSize(), b = badge.getPreferredSize();
            int nameW = Math.max(0, Math.min(a.width, w - gap - b.width));
            nameLabel.setBounds(in.left, in.top + (h - a.height) / 2, nameW, a.height);
            badge.setBounds(in.left + nameW + gap, in.top + (h - b.height) / 2, b.width, b.height);
        }
    }
}
