package io.github.glw011.ffnn.gui.widgets;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JComponent;
import javax.swing.UIManager;

/** One bar per class (digit) showing how often it was answered correctly, from 0 to 100%. */
public final class AccuracyBars extends JComponent {
    private double[] values = new double[0];
    private String[] labels = new String[0];

    public AccuracyBars() {
        setPreferredSize(new Dimension(420, 220));
    }

    /**
     * @param values fraction correct for each class (0-1), or NaN when a class had no pictures
     */
    public void setValues(double[] values, String[] labels) {
        this.values = values.clone();
        this.labels = labels.clone();
        StringBuilder tip = new StringBuilder("<html>");
        for (int i = 0; i < values.length; i++) {
            tip.append(labels[i]).append(": ").append(Double.isNaN(values[i]) ? "—" : String.format("%.2f%%", values[i] * 100)).append("<br>");
        }
        setToolTipText(tip.append("</html>").toString());
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        int n = values.length;
        if (n == 0) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font base = getFont() != null ? getFont() : UIManager.getFont("Label.font");
        Font small = base.deriveFont(base.getSize2D() * 0.85f);
        g.setFont(small);
        FontMetrics fm = g.getFontMetrics();
        Color accent = UIManager.getColor("Component.accentColor");
        Color text = UIManager.getColor("Label.foreground");
        Color grid = UIManager.getColor("Separator.foreground");
        if (accent == null) accent = new Color(0x2675BF);
        if (text == null) text = Color.DARK_GRAY;
        if (grid == null) grid = Color.LIGHT_GRAY;

        int w = getWidth(), h = getHeight();
        int top = fm.getHeight() + 4, bottom = h - fm.getHeight() - 6;
        double col = (double) w / n;
        double barW = Math.max(4, col * 0.6);
        double plot = Math.max(1, bottom - top);

        g.setColor(grid);
        g.drawLine(0, bottom, w, bottom);
        for (int i = 0; i < n; i++) {
            double cx = col * (i + 0.5);
            double v = values[i];
            if (!Double.isNaN(v)) {
                double bh = plot * Math.max(0, Math.min(1, v));
                g.setColor(accent);
                g.fillRoundRect((int) (cx - barW / 2), (int) (bottom - bh), (int) barW, (int) Math.ceil(bh), 6, 6);
                String pct = String.valueOf(Math.round(v * 100));
                g.setColor(text);
                g.drawString(pct, (float) (cx - fm.stringWidth(pct) / 2.0), (float) (bottom - bh - 4));
            }
            g.setColor(text);
            g.drawString(labels[i], (float) (cx - fm.stringWidth(labels[i]) / 2.0), (float) (bottom + fm.getAscent() + 3));
        }
        g.dispose();
    }
}
