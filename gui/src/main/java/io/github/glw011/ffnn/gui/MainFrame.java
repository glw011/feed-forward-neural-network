package io.github.glw011.ffnn.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.logging.Logger;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.gui.help.GlossaryWindow;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.screens.HomeScreen;
import io.github.glw011.ffnn.gui.screens.AboutScreen;
import io.github.glw011.ffnn.gui.screens.NetworkHubScreen;
import io.github.glw011.ffnn.gui.screens.NewNetworkScreen;
import io.github.glw011.ffnn.gui.screens.OpenScreen;
import io.github.glw011.ffnn.gui.screens.SettingsScreen;

/** The app window: a toolbar (Home, title, Advanced switch) above the current screen. */
public final class MainFrame extends JFrame {
    private static final Logger LOG = Logger.getLogger(MainFrame.class.getName());
    static final Dimension DEFAULT_SIZE = new Dimension(1280, 800);
    static final Dimension MIN_SIZE = new Dimension(1024, 640);

    private final AppContext ctx;
    private final JButton home;
    private final JLabel title = new JLabel();

    public MainFrame(AppContext ctx) {
        super(ctx.config().name());
        this.ctx = ctx;
        var m = ctx.messages();

        JToolBar toolbar = new JToolBar();
        toolbar.setFloatable(false);
        toolbar.putClientProperty(FlatClientProperties.STYLE, "margin: 4,8,4,8");
        home = new JButton(m.get("nav.home"));
        home.setMnemonic(KeyEvent.VK_H);
        home.setToolTipText(m.get("nav.home.tip"));
        home.addActionListener(e -> ctx.navigator().show(HomeScreen.ID));
        title.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");

        JToggleButton advanced = new JToggleButton(m.get("toolbar.advanced"), ctx.prefs().advancedMode());
        advanced.setMnemonic(KeyEvent.VK_A);
        advanced.setToolTipText(m.get("toolbar.advanced.tip"));
        advanced.addActionListener(e -> ctx.prefs().setAdvancedMode(advanced.isSelected()));
        ctx.advanced().onChange(advanced::setSelected);

        toolbar.add(home);
        toolbar.addSeparator();
        toolbar.add(title);
        toolbar.add(Box.createHorizontalGlue());
        JButton help = new JButton(m.get("glossary.button"));
        help.setToolTipText(m.get("glossary.button.tip"));
        help.addActionListener(e -> GlossaryWindow.show(this, m, null));
        getRootPane().registerKeyboardAction(e -> help.doClick(), KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        toolbar.add(help);
        toolbar.addSeparator();
        toolbar.add(advanced);

        setLayout(new BorderLayout());
        add(toolbar, BorderLayout.NORTH);
        add(ctx.navigator().container(), BorderLayout.CENTER);

        ctx.navigator().addListener(this::screenChanged);
        ctx.navigator().register(new HomeScreen(ctx));
        ctx.navigator().register(new OpenScreen(ctx));
        ctx.navigator().register(new NewNetworkScreen(ctx));
        ctx.navigator().register(new NetworkHubScreen(ctx));
        ctx.navigator().register(new SettingsScreen(ctx));
        ctx.navigator().register(new AboutScreen(ctx));

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                closeRequested();
            }
        });
        setMinimumSize(MIN_SIZE);
        restoreBounds();
        ctx.navigator().show(HomeScreen.ID);
    }

    private void screenChanged(Screen screen) {
        home.setEnabled(!HomeScreen.ID.equals(screen.id()));
        title.setText(screen.title() == null ? "" : screen.title());
    }

    /** Closing the window: the current screen may ask about unsaved changes first (FR-13). */
    void closeRequested() {
        if (!ctx.navigator().canClose()) return;
        if (ctx.results().pendingCount() > 0) ctx.results().retryPending();
        if ((getExtendedState() & MAXIMIZED_BOTH) == 0) {
            Rectangle b = getBounds();
            ctx.prefs().setWindowBounds(new AppPreferences.WindowBounds(b.x, b.y, b.width, b.height));
        }
        ctx.tasks().close();
        LOG.info("Closing");
        dispose();
    }

    private void restoreBounds() {
        var saved = ctx.prefs().windowBounds().orElse(null);
        if (saved != null) {
            Rectangle r = new Rectangle(saved.x(), saved.y(), saved.width(), saved.height());
            Rectangle screens = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            if (screens.intersects(r) && r.width >= MIN_SIZE.width && r.height >= MIN_SIZE.height) {
                setBounds(r);
                return;
            }
        }
        setSize(DEFAULT_SIZE);
        setLocationRelativeTo(null);
    }
}
