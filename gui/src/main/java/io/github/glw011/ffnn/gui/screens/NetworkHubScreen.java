package io.github.glw011.ffnn.gui.screens;

import java.awt.BorderLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Ui;

/** Everything about one open network. (A placeholder until #21 adds the header, toolbar, and tabs.) */
public final class NetworkHubScreen implements Screen {
    public static final String ID = "hub";

    private final AppContext ctx;
    private final JPanel panel = new JPanel(new BorderLayout());
    private final JLabel heading = Ui.heading("");
    private final JLabel details = new JLabel();

    public NetworkHubScreen(AppContext ctx) {
        this.ctx = ctx;
        panel.setBorder(Ui.padding(Ui.GAP * 2));
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.add(heading, BorderLayout.NORTH);
        top.add(details, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);
    }

    @Override public String id() { return ID; }

    @Override public JComponent component() { return panel; }

    @Override public String title() {
        NetworkDocument doc = ctx.session().current();
        return doc == null ? null : doc.name();
    }

    @Override public void onShow() {
        NetworkDocument doc = ctx.session().current();
        if (doc == null) return;
        heading.setText(doc.name());
        details.setText(doc.structure().describe() + "  ·  " + Format.status(doc.status(), ctx.messages()));
    }

    @Override public void onHide() {
        ctx.session().close();
    }

    @Override public boolean canLeave() {
        return ctx.session().confirmLeave(panel);
    }
}
