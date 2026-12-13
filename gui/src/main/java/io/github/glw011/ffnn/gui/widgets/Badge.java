package io.github.glw011.ffnn.gui.widgets;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JLabel;

import com.formdev.flatlaf.FlatClientProperties;

/** A small rounded label with a colored background, e.g. a status. */
public final class Badge extends JLabel {
    private Color fill = Color.GRAY;

    public Badge() {
        setBorder(BorderFactory.createEmptyBorder(3, 12, 3, 12));
        setForeground(Color.WHITE);
        putClientProperty(FlatClientProperties.STYLE, "font: bold");
    }

    public void set(String text, Color fill) {
        setText(text);
        this.fill = fill;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(fill);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
        g.dispose();
        super.paintComponent(g0);
    }
}
