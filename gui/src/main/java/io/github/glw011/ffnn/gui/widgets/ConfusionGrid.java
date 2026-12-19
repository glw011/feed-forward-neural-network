package io.github.glw011.ffnn.gui.widgets;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * A real-digit × guessed-digit grid (FR-53): each cell counts the pictures of the row's digit that the network
 * read as the column's digit. Correct answers (the diagonal) are green, mistakes red; the more pictures, the
 * stronger the colour, so the digits that get mixed up stand out. Clicking a cell reports its pair.
 */
public final class ConfusionGrid extends JComponent {
    private static final Color RIGHT = new Color(0x2E7D32);
    private static final Color WRONG = new Color(0xC62828);

    private int[][] counts = new int[0][0];
    private String rowTitle = "";
    private String columnTitle = "";
    private String tipFormat = "{0} → {1}: {2}";
    private BiConsumer<Integer, Integer> onClick = (r, c) -> {};
    private int hoverRow = -1, hoverCol = -1;

    public ConfusionGrid() {
        setFont(UIManager.getFont("Label.font"));
        setToolTipText("");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int[] cell = cellAt(e.getPoint());
                if (cell[0] != hoverRow || cell[1] != hoverCol) {
                    hoverRow = cell[0];
                    hoverCol = cell[1];
                    repaint();
                }
            }

            @Override public void mouseExited(MouseEvent e) {
                hoverRow = hoverCol = -1;
                repaint();
            }

            @Override public void mouseClicked(MouseEvent e) {
                int[] cell = cellAt(e.getPoint());
                if (cell[0] >= 0) onClick.accept(cell[0], cell[1]);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** Follows the theme and text size (a bare component doesn't get a font of its own). */
    @Override public void updateUI() {
        super.updateUI();
        setFont(UIManager.getFont("Label.font"));
    }

    /** {@code counts[real][guessed]}. */
    public void setCounts(int[][] counts) {
        this.counts = counts;
        revalidate();
        repaint();
    }

    /**
     * @param tipFormat tooltip text with {0} = real digit, {1} = guessed digit, {2} = count
     */
    public void setTitles(String rowTitle, String columnTitle, String tipFormat) {
        this.rowTitle = rowTitle;
        this.columnTitle = columnTitle;
        this.tipFormat = tipFormat;
        repaint();
    }

    /** Called with (real digit, guessed digit) when a cell is clicked. */
    public void onCellClicked(BiConsumer<Integer, Integer> listener) {
        this.onClick = listener;
    }

    private int n() {
        return counts.length;
    }

    /** Size of one cell, the left and top margins (for labels), from the current size. */
    private int[] geometry() {
        FontMetrics fm = getFontMetrics(getFont());
        int labelW = fm.getHeight() * 2 + fm.stringWidth("00") + 8;
        int labelH = fm.getHeight() * 2 + 8;
        int n = Math.max(1, n());
        int cell = Math.max(18, Math.min((getWidth() - labelW) / n, (getHeight() - labelH) / n));
        return new int[] {cell, labelW, labelH};
    }

    /** {row, col} under {@code p}, or {-1, -1}. */
    int[] cellAt(Point p) {
        int[] g = geometry();
        int col = (p.x - g[1]) / g[0], row = (p.y - g[2]) / g[0];
        if (p.x < g[1] || p.y < g[2] || col >= n() || row >= n()) return new int[] {-1, -1};
        return new int[] {row, col};
    }

    @Override public String getToolTipText(MouseEvent e) {
        int[] cell = cellAt(e.getPoint());
        if (cell[0] < 0) return null;
        return tipFormat.replace("{0}", String.valueOf(cell[0])).replace("{1}", String.valueOf(cell[1]))
                .replace("{2}", String.valueOf(counts[cell[0]][cell[1]]));
    }

    @Override public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        FontMetrics fm = getFontMetrics(getFont());
        int cell = fm.stringWidth("0000") + 12;
        int n = Math.max(1, n());
        return new Dimension(fm.getHeight() * 2 + fm.stringWidth("00") + 8 + cell * n + 1, fm.getHeight() * 2 + 8 + cell * n + 1);
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setFont(getFont());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int n = n();
        if (n == 0) {
            g.dispose();
            return;
        }
        int[] geo = geometry();
        int cell = geo[0], x0 = geo[1], y0 = geo[2];
        Color text = color("Label.foreground", Color.BLACK);
        Color quiet = color("Label.disabledForeground", Color.GRAY);
        Color background = getBackground() != null ? getBackground() : color("Panel.background", Color.WHITE);
        Color line = color("Component.borderColor", Color.LIGHT_GRAY);
        FontMetrics fm = g.getFontMetrics();

        int maxRight = 1, maxWrong = 1;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (r == c) maxRight = Math.max(maxRight, counts[r][c]);
                else maxWrong = Math.max(maxWrong, counts[r][c]);
            }
        }

        // Titles: guessed across the top, real down the left (rotated).
        g.setColor(quiet);
        g.drawString(columnTitle, x0 + (cell * n - fm.stringWidth(columnTitle)) / 2, fm.getAscent());
        Graphics2D rotated = (Graphics2D) g.create();
        rotated.rotate(-Math.PI / 2);
        rotated.drawString(rowTitle, -(y0 + (cell * n + fm.stringWidth(rowTitle)) / 2), fm.getAscent());
        rotated.dispose();
        g.setColor(text);
        for (int i = 0; i < n; i++) {
            String label = String.valueOf(i);
            g.drawString(label, x0 + i * cell + (cell - fm.stringWidth(label)) / 2, fm.getHeight() * 2);
            g.drawString(label, x0 - fm.stringWidth(label) - 6, y0 + i * cell + (cell + fm.getAscent()) / 2 - 2);
        }

        Font plain = g.getFont(), bold = plain.deriveFont(Font.BOLD);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int v = counts[r][c];
                int x = x0 + c * cell, y = y0 + r * cell;
                boolean diagonal = r == c;
                double strength = v == 0 ? 0 : 0.15 + 0.85 * v / (double) (diagonal ? maxRight : maxWrong);
                Color fill = mix(background, diagonal ? RIGHT : WRONG, strength);
                g.setColor(fill);
                g.fillRect(x, y, cell, cell);
                g.setColor(line);
                g.drawRect(x, y, cell, cell);
                if (r == hoverRow && c == hoverCol) {
                    g.setColor(text);
                    g.drawRect(x + 1, y + 1, cell - 2, cell - 2);
                }
                if (v > 0) {
                    String s = String.valueOf(v);
                    g.setFont(diagonal ? bold : plain);
                    FontMetrics cfm = g.getFontMetrics();
                    g.setColor(luminance(fill) < 0.5 ? Color.WHITE : text);
                    g.drawString(s, x + (cell - cfm.stringWidth(s)) / 2, y + (cell + cfm.getAscent()) / 2 - 2);
                }
            }
        }
        g.dispose();
    }

    private static Color color(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }

    private static Color mix(Color from, Color to, double t) {
        return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * t),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t));
    }

    private static double luminance(Color c) {
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255.0;
    }
}
