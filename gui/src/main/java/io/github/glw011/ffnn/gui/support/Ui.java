package io.github.glw011.ffnn.gui.support;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.border.Border;

import com.formdev.flatlaf.FlatClientProperties;

/** Small helpers so every screen looks the same (UX-1). */
public final class Ui {
    /** Standard space around a screen's content. */
    public static final int GAP = 16;

    private Ui() {}

    /** A large, clearly labelled main action. Use at most one per screen (UX-1). */
    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, "font: +4 bold; margin: 10,24,10,24; arc: 14;"
                + " background: $Component.accentColor; foreground: #ffffff;"
                + " hoverBackground: darken($Component.accentColor,6%); pressedBackground: darken($Component.accentColor,12%);"
                + " borderColor: $Component.accentColor; focusedBorderColor: $Component.focusColor;"
                // the same colors when it's the window's default button (Enter presses it)
                + " default.background: $Component.accentColor; default.foreground: #ffffff;"
                + " default.focusedBackground: $Component.accentColor; default.focusedForeground: #ffffff;"
                + " default.hoverBackground: darken($Component.accentColor,6%);"
                + " default.pressedBackground: darken($Component.accentColor,12%);"
                + " default.borderColor: $Component.accentColor; default.focusedBorderColor: $Component.focusColor");
        return b;
    }

    /** A large secondary action. */
    public static JButton bigButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, "font: +4; margin: 10,24,10,24; arc: 14");
        return b;
    }

    public static JLabel heading(String text) {
        JLabel l = new JLabel(text);
        l.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
        return l;
    }

    public static JLabel subheading(String text) {
        JLabel l = new JLabel(text);
        l.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        return l;
    }

    /** Secondary, quieter text. */
    public static JLabel note(String text) {
        JLabel l = new JLabel(text);
        l.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");
        return l;
    }

    /**
     * Quiet text that wraps to whatever width the layout gives it. Unlike an HTML label, it doesn't ask
     * for the width of its whole text on one line, so it can't push the rest of a form off screen.
     */
    public static javax.swing.JTextArea wrappingNote(String text) {
        javax.swing.JTextArea a = new javax.swing.JTextArea(text);
        a.setColumns(20);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setEditable(false);
        a.setFocusable(false);
        a.setOpaque(false);
        a.setBorder(null);
        a.setFont(javax.swing.UIManager.getFont("Label.font"));
        a.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground; background: null");
        return a;
    }

    /** Ctrl on Windows/Linux, Cmd on macOS (Ctrl when there's no screen, e.g. in tests). */
    /**
     * UX-3: in a read-only table Tab moves on to the next control instead of to the next cell (the arrow
     * keys still move between rows), so the keyboard never gets stuck in it.
     */
    public static <T extends javax.swing.JTable> T tabLeaves(T table) {
        table.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, java.util.Set.of(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB, 0),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB, java.awt.event.InputEvent.CTRL_DOWN_MASK)));
        table.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, java.util.Set.of(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB, java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB,
                        java.awt.event.InputEvent.SHIFT_DOWN_MASK | java.awt.event.InputEvent.CTRL_DOWN_MASK)));
        return table;
    }

    public static int menuShortcutMask() {
        try {
            return java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        } catch (java.awt.HeadlessException e) {
            return java.awt.event.InputEvent.CTRL_DOWN_MASK;
        }
    }

    public static Border padding(int size) {
        return BorderFactory.createEmptyBorder(size, size, size, size);
    }

    public static <T extends JComponent> T tooltip(T c, String text) {
        c.setToolTipText(text);
        return c;
    }
}
