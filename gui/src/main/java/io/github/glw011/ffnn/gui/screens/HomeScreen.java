package io.github.glw011.ffnn.gui.screens;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JComponent;
import javax.swing.JPanel;

import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.support.Ui;

/** The first screen (FR-10). The create/open actions and recent list are added in #19. */
public final class HomeScreen implements Screen {
    public static final String ID = "home";

    private final JPanel panel = new JPanel(new GridBagLayout());

    public HomeScreen(AppContext ctx) {
        var m = ctx.messages();
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.insets = new Insets(8, 8, 8, 8);
        panel.add(Ui.heading(m.get("home.welcome")), c);
        panel.add(Ui.note(m.get("home.tagline")), c);
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return panel; }
}
