package io.github.glw011.ffnn.gui.screens;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.AppPreferences.FontSize;
import io.github.glw011.ffnn.app.prefs.AppPreferences.Theme;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.Main;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.session.WorkspaceMover;
import io.github.glw011.ffnn.gui.support.Folders;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** Settings (FR-95). Every change applies straight away and is remembered. */
public final class SettingsScreen implements Screen {
    public static final String ID = "settings";

    private final AppContext ctx;
    private final Messages m;
    private final JScrollPane scroll;
    private final JCheckBox advanced;
    private final JCheckBox autoAppend;
    private final JRadioButton normal, large, light, dark;
    private final JLabel where = new JLabel();
    private final JButton move;
    private boolean updating;

    public SettingsScreen(AppContext ctx) {
        this.ctx = ctx;
        this.m = ctx.messages();
        AppPreferences prefs = ctx.prefs();

        advanced = new JCheckBox(m.get("settings.advanced"));
        advanced.setToolTipText(m.get("toolbar.advanced.tip"));
        advanced.addActionListener(e -> {
            if (!updating) prefs.setAdvancedMode(advanced.isSelected());
        });
        autoAppend = new JCheckBox(m.get("results.autoAppend"));
        autoAppend.setToolTipText(m.get("results.autoAppend.tip"));
        autoAppend.addActionListener(e -> {
            if (!updating) prefs.setAutoAppendResults(autoAppend.isSelected());
        });

        normal = radio(m.get("settings.text.normal"), () -> prefs.setFontSize(FontSize.NORMAL));
        large = radio(m.get("settings.text.large"), () -> prefs.setFontSize(FontSize.LARGE));
        light = radio(m.get("settings.theme.light"), () -> prefs.setTheme(Theme.LIGHT));
        dark = radio(m.get("settings.theme.dark"), () -> prefs.setTheme(Theme.DARK));
        group(normal, large);
        group(light, dark);

        JButton openFolder = new JButton(m.get("settings.workspace.open"));
        openFolder.setToolTipText(m.get("settings.workspace.open.tip"));
        openFolder.addActionListener(e -> Folders.open(openFolder, m, ctx.workspace().root()));
        move = new JButton(m.get("settings.workspace.move"));
        move.setToolTipText(m.get("settings.workspace.move.tip"));
        move.addActionListener(e -> moveWorkspace());

        JPanel form = new ScrollablePanel(new GridBagLayout());
        form.setBorder(Ui.padding(Ui.GAP * 2));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, Ui.GAP, 0);
        form.add(Ui.heading(m.get("settings.title")), c);

        section(form, c, m.get("settings.look"));
        form.add(row(new JLabel(m.get("settings.text")), normal, large), c);
        form.add(row(new JLabel(m.get("settings.theme")), light, dark), c);

        section(form, c, m.get("settings.experiments"));
        form.add(row(advanced), c);
        form.add(note(m.get("settings.advanced.note")), c);
        form.add(row(autoAppend), c);

        section(form, c, m.get("settings.workspace"));
        form.add(note(m.get("settings.workspace.note")), c);
        form.add(row(where), c);
        form.add(row(openFolder, move), c);

        c.weighty = 1;
        form.add(new JLabel(), c);

        scroll = new JScrollPane(form);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        prefs.addListener(k -> SwingUtilities.invokeLater(this::load));
        load();
    }

    private static void section(JPanel form, GridBagConstraints c, String title) {
        Insets old = c.insets;
        c.insets = new Insets(Ui.GAP, 0, 6, 0);
        form.add(Ui.subheading(title), c);
        c.insets = old.top == 0 ? new Insets(0, 0, 6, 0) : old;
    }

    private static JComponent note(String text) {
        return Ui.wrappingNote(text);
    }

    private static JPanel row(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        for (JComponent part : parts) p.add(part);
        return p;
    }

    private JRadioButton radio(String text, Runnable onPick) {
        JRadioButton r = new JRadioButton(text);
        r.addActionListener(e -> {
            if (!updating && r.isSelected()) onPick.run();
        });
        return r;
    }

    private static void group(JRadioButton... buttons) {
        ButtonGroup g = new ButtonGroup();
        for (JRadioButton b : buttons) g.add(b);
    }

    /** Shows the saved settings (also when they change elsewhere, e.g. the toolbar's Advanced switch). */
    void load() {
        AppPreferences p = ctx.prefs();
        updating = true;
        advanced.setSelected(p.advancedMode());
        autoAppend.setSelected(p.autoAppendResults());
        (p.fontSize() == FontSize.LARGE ? large : normal).setSelected(true);
        (p.theme() == Theme.DARK ? dark : light).setSelected(true);
        where.setText(m.get("settings.workspace.where", ctx.workspace().root()));
        updating = false;
    }

    private void moveWorkspace() {
        JFileChooser fc = new JFileChooser(ctx.workspace().root().getParent().toFile());
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle(m.get("settings.workspace.move.pick"));
        if (fc.showDialog(scroll, m.get("settings.workspace.move.choose")) != JFileChooser.APPROVE_OPTION) return;
        Path to = WorkspaceMover.destinationFor(fc.getSelectedFile().toPath(), ctx.config());
        int ok = JOptionPane.showConfirmDialog(scroll, m.get("settings.workspace.move.confirm", ctx.workspace().root(), to),
                m.get("settings.workspace.move"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        if (ctx.tasks().isBusy()) {
            ctx.errors().show(scroll, m.get("busy.what"), m.get("busy.todo"), null);
            return;
        }

        Window window = SwingUtilities.getWindowAncestor(scroll);
        move.setEnabled(false);
        if (window != null) window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Workspace from = ctx.workspace();
        new SwingWorker<Workspace, Void>() {
            @Override protected Workspace doInBackground() throws Exception {
                return WorkspaceMover.move(from, to, ctx.prefs());
            }

            @Override protected void done() {
                if (window != null) window.setCursor(null);
                move.setEnabled(true);
                Workspace moved;
                try {
                    moved = get();
                } catch (InterruptedException | ExecutionException e) {
                    Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
                    ctx.errors().show(scroll, m.get("settings.workspace.move.failed"),
                            m.get("settings.workspace.move.failed.todo"), cause);
                    return;
                }
                // Everything that knows the workspace is rebuilt: open a fresh window there, close this one.
                ctx.tasks().close();
                var fresh = Main.openWindow(ctx.config(), ctx.prefs(), moved, m);
                if (window != null) {
                    fresh.setBounds(window.getBounds());
                    window.dispose();
                }
                JOptionPane.showMessageDialog(fresh, m.get("settings.workspace.moved", moved.root()),
                        m.get("settings.workspace.move"), JOptionPane.INFORMATION_MESSAGE);
            }
        }.execute();
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return scroll; }

    @Override public String title() { return m.get("settings.title"); }

    @Override public void onShow() { load(); }

    /** For tests. */
    JCheckBox advancedBox() { return advanced; }

    JRadioButton largeText() { return large; }

    JRadioButton darkTheme() { return dark; }
}
