package io.github.glw011.ffnn.gui.screens;

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.persist.NetworkSummary;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.session.NetworkOpener;
import io.github.glw011.ffnn.gui.help.GlossaryWindow;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** The first screen (FR-10): create, open, recent networks, and help. */
public final class HomeScreen implements Screen {
    public static final String ID = "home";

    private final AppContext ctx;
    // Scrolls on a short screen with large text (UX-2), stays centred otherwise.
    private final JPanel panel = new ScrollablePanel(new GridBagLayout()).fillHeightWhenRoom();
    private JScrollPane scroll;
    private final JButton create;
    private final JPanel recent = new JPanel();

    public HomeScreen(AppContext ctx) {
        this.ctx = ctx;
        var m = ctx.messages();

        create = Ui.primaryButton(m.get("home.create"));
        create.setToolTipText(m.get("home.create.tip"));
        create.setMnemonic(KeyEvent.VK_C);
        create.addActionListener(e -> ctx.navigator().show(NewNetworkScreen.ID));

        JButton open = Ui.bigButton(m.get("home.open"));
        open.setToolTipText(m.get("home.open.tip"));
        open.setMnemonic(KeyEvent.VK_O);
        open.addActionListener(e -> ctx.navigator().show(OpenScreen.ID));

        JButton help = new JButton(m.get("home.help"));
        help.setToolTipText(m.get("home.help.tip"));
        help.addActionListener(e -> GlossaryWindow.show(panel, m, null));

        recent.setLayout(new BoxLayout(recent, BoxLayout.Y_AXIS));

        JPanel column = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 0, 6, 0);
        column.add(Ui.heading(m.get("home.welcome")), c);
        c.insets = new Insets(0, 0, 28, 0);
        column.add(Ui.note(m.get("home.tagline")), c);
        c.insets = new Insets(6, 0, 6, 0);
        column.add(create, c);
        column.add(open, c);
        c.insets = new Insets(28, 0, 6, 0);
        column.add(Ui.subheading(m.get("home.recent")), c);
        c.insets = new Insets(0, 0, 6, 0);
        column.add(recent, c);
        JButton settings = new JButton(m.get("home.settings"));
        settings.setToolTipText(m.get("home.settings.tip"));
        settings.addActionListener(e -> ctx.navigator().show(SettingsScreen.ID));
        JButton about = new JButton(m.get("home.about"));
        about.setToolTipText(m.get("home.about.tip"));
        about.addActionListener(e -> ctx.navigator().show(AboutScreen.ID));
        JPanel more = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        more.add(help);
        more.add(javax.swing.Box.createHorizontalStrut(8));
        more.add(settings);
        more.add(javax.swing.Box.createHorizontalStrut(8));
        more.add(about);
        c.insets = new Insets(24, 0, 0, 0);
        c.fill = GridBagConstraints.NONE;
        c.anchor = GridBagConstraints.WEST;
        column.add(more, c);

        panel.add(column, new GridBagConstraints());
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(panel);
            scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void onShow() {
        refreshRecent();
        create.setEnabled(ctx.navigator().screen(NewNetworkScreen.ID).isPresent());
        SwingUtilities.invokeLater(() -> {
            var root = SwingUtilities.getRootPane(panel);
            if (root != null) root.setDefaultButton(create);
            create.requestFocusInWindow();
        });
    }

    @Override public void onHide() {
        var root = SwingUtilities.getRootPane(panel);
        if (root != null && root.getDefaultButton() == create) root.setDefaultButton(null);
    }

    /** Up to 5 recent networks that still exist, newest first. */
    private void refreshRecent() {
        var m = ctx.messages();
        recent.removeAll();
        Map<String, NetworkSummary> saved = ctx.networks().list().stream()
                .collect(Collectors.toMap(NetworkSummary::name, Function.identity(), (a, b) -> a));
        int shown = 0;
        for (String name : ctx.prefs().recentNetworks()) {
            NetworkSummary s = saved.get(name);
            if (s == null) {
                ctx.prefs().removeRecentNetwork(name);
                continue;
            }
            recent.add(recentButton(s));
            shown++;
        }
        if (shown == 0) {
            recent.add(Ui.note(saved.isEmpty() ? m.get("home.empty") : m.get("home.noRecent")));
        }
        recent.revalidate();
        recent.repaint();
    }

    private Component recentButton(NetworkSummary s) {
        var m = ctx.messages();
        String detail = s.readable() ? s.structure() + "  ·  " + Format.status(s.status(), m)
                + (s.bestAccuracy() == null ? "" : "  ·  " + Format.percent(s.bestAccuracy())) : s.problem();
        JButton b = new JButton("<html><b>" + escape(s.name()) + "</b> &nbsp; <span style='color:gray'>"
                + escape(detail) + "</span></html>");
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        b.setHorizontalAlignment(JButton.LEFT);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setToolTipText(m.get("home.recent.tip", s.name()));
        b.addActionListener(e -> NetworkOpener.open(ctx, panel, s.name()));
        return b;
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
