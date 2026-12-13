package io.github.glw011.ffnn.gui.screens;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** The app's name and version, and credit for the MNIST pictures and the libraries it uses (FR-97). */
public final class AboutScreen implements Screen {
    public static final String ID = "about";

    private final Messages m;
    private final JScrollPane scroll;
    private final JLabel version;

    public AboutScreen(AppContext ctx) {
        this.m = ctx.messages();
        JPanel form = new ScrollablePanel(new GridBagLayout());
        form.setBorder(Ui.padding(Ui.GAP * 2));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 4, 0);
        form.add(Ui.heading(ctx.config().name()), c);
        version = new JLabel(m.get("about.version", ctx.config().version()));
        form.add(version, c);
        c.insets = new Insets(Ui.GAP, 0, 4, 0);
        form.add(Ui.wrappingNote(m.get("about.what")), c);

        c.insets = new Insets(Ui.GAP * 2, 0, 6, 0);
        form.add(Ui.subheading(m.get("about.mnist")), c);
        c.insets = new Insets(0, 0, 6, 0);
        form.add(Ui.wrappingNote(m.get("about.mnist.text")), c);
        form.add(selectable(m.get("about.mnist.link")), c);

        c.insets = new Insets(Ui.GAP * 2, 0, 6, 0);
        form.add(Ui.subheading(m.get("about.builtWith")), c);
        c.insets = new Insets(0, 0, 6, 0);
        form.add(Ui.wrappingNote(m.get("about.builtWith.text")), c);

        c.weighty = 1;
        form.add(new JLabel(), c);
        scroll = new JScrollPane(form);
        scroll.setBorder(BorderFactory.createEmptyBorder());
    }

    /** Text that can be selected and copied (for web addresses). */
    private static JComponent selectable(String text) {
        javax.swing.JTextField f = new javax.swing.JTextField(text);
        f.setEditable(false);
        f.setBorder(null);
        f.setOpaque(false);
        return f;
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return scroll; }

    @Override public String title() { return m.get("about.title"); }

    /** For tests. */
    String versionText() { return version.getText(); }
}
