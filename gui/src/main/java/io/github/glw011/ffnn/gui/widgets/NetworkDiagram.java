package io.github.glw011.ffnn.gui.widgets;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * A picture of a network's layers: Input → hidden layers → Output, each box labelled with its number
 * of neurons and sized by it. Updates instantly when the layers change.
 */
public final class NetworkDiagram extends JComponent {
    private static final Color INPUT = new Color(0x8A9BB0);
    private static final Color OUTPUT = new Color(0x43A047);

    private int inputSize = 784;
    private List<Integer> hidden = List.of(64);
    private int outputSize = 10;
    private String inputLabel = "Input", outputLabel = "Output";
    /** Shown under the hidden layers when their numbers don't fit, e.g. "{0} layers × {1}". */
    private String sameSizeSummary = "{0} × {1}", mixedSummary = "{0} hidden layers";

    public NetworkDiagram() {
        setPreferredSize(new Dimension(460, 260));
        setMinimumSize(new Dimension(240, 160));
    }

    public void setLabels(String input, String output) {
        inputLabel = input;
        outputLabel = output;
        repaint();
    }

    /** Summaries used when many layers leave no room for each number ({0} = count, {1} = size). */
    public void setSummaries(String sameSize, String mixed) {
        sameSizeSummary = sameSize;
        mixedSummary = mixed;
        repaint();
    }

    public void setLayers(int inputSize, List<Integer> hiddenSizes, int outputSize) {
        this.inputSize = inputSize;
        this.hidden = List.copyOf(hiddenSizes);
        this.outputSize = outputSize;
        setToolTipText(describe());
        repaint();
    }

    /** E.g. "784 → 64 → 64 → 10". */
    public String describe() {
        StringBuilder sb = new StringBuilder().append(inputSize);
        for (int h : hidden) sb.append(" → ").append(h);
        return sb.append(" → ").append(outputSize).toString();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        List<Integer> sizes = new ArrayList<>();
        sizes.add(inputSize);
        sizes.addAll(hidden);
        sizes.add(outputSize);
        int n = sizes.size();

        Font base = getFont() != null ? getFont() : UIManager.getFont("Label.font");
        Font small = base.deriveFont(base.getSize2D() * (n > 12 ? 0.75f : 0.9f));
        FontMetrics fm = g.getFontMetrics(small);
        int labelH = fm.getHeight();

        int w = getWidth(), h = getHeight();
        int top = labelH + 6, bottom = h - labelH * 2 - 6;
        double col = (double) w / n;
        double boxW = Math.max(6, Math.min(48, col * 0.55));
        double maxH = Math.max(20, bottom - top), minH = Math.max(8, maxH * 0.12);

        Color accent = UIManager.getColor("Component.accentColor");
        if (accent == null) accent = new Color(0x2675BF);
        Color text = UIManager.getColor("Label.foreground");
        Color line = UIManager.getColor("Label.disabledForeground");
        if (text == null) text = Color.DARK_GRAY;
        if (line == null) line = Color.GRAY;

        double[] cx = new double[n], bh = new double[n];
        for (int i = 0; i < n; i++) {
            cx[i] = col * (i + 0.5);
            double frac = Math.sqrt(Math.min(1024, sizes.get(i)) / 1024.0);
            bh[i] = minH + (maxH - minH) * frac;
        }
        double mid = top + maxH / 2;

        g.setStroke(new BasicStroke(1.5f));
        g.setColor(line);
        for (int i = 0; i + 1 < n; i++) {
            int x1 = (int) (cx[i] + boxW / 2 + 2), x2 = (int) (cx[i + 1] - boxW / 2 - 2);
            if (x2 > x1) {
                g.drawLine(x1, (int) mid, x2, (int) mid);
                int head = (int) Math.min(6, (x2 - x1) / 2.0);
                g.drawLine(x2, (int) mid, x2 - head, (int) mid - head);
                g.drawLine(x2, (int) mid, x2 - head, (int) mid + head);
            }
        }

        g.setFont(small);
        int widest = sizes.stream().mapToInt(s -> fm.stringWidth(String.valueOf(s))).max().orElse(0);
        boolean eachFits = widest + 4 <= col;
        float numbersY = (float) (mid + maxH / 2 + labelH);
        for (int i = 0; i < n; i++) {
            Color fill = i == 0 ? INPUT : i == n - 1 ? OUTPUT : accent;
            var box = new RoundRectangle2D.Double(cx[i] - boxW / 2, mid - bh[i] / 2, boxW, bh[i], 8, 8);
            g.setColor(fill);
            g.fill(box);
            if (eachFits || i == 0 || i == n - 1) {
                g.setColor(text);
                String count = String.valueOf(sizes.get(i));
                float x = (float) (cx[i] - fm.stringWidth(count) / 2.0);
                x = Math.max(0, Math.min(w - fm.stringWidth(count), x));
                g.drawString(count, x, numbersY);
            }
        }
        if (!eachFits && !hidden.isEmpty()) {
            boolean same = hidden.stream().distinct().count() == 1;
            String summary = (same ? sameSizeSummary : mixedSummary)
                    .replace("{0}", String.valueOf(hidden.size())).replace("{1}", String.valueOf(hidden.get(0)));
            g.setColor(text);
            g.drawString(summary, (float) ((cx[1] + cx[n - 2]) / 2 - fm.stringWidth(summary) / 2.0), numbersY + labelH);
        }
        // names above the first and last boxes, and "hidden" over the middle ones
        g.setColor(line);
        g.drawString(inputLabel, (float) Math.max(0, cx[0] - fm.stringWidth(inputLabel) / 2.0), (float) (fm.getAscent()));
        float ox = (float) Math.min(w - fm.stringWidth(outputLabel), cx[n - 1] - fm.stringWidth(outputLabel) / 2.0);
        g.drawString(outputLabel, ox, (float) (fm.getAscent()));
        g.dispose();
    }
}
