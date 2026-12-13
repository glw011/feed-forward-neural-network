package io.github.glw011.ffnn.gui.widgets;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * A square to draw on with the mouse: a thick, round, anti-aliased pencil on white paper (FR-80). The
 * drawing is kept at a fixed resolution, whatever size the canvas is shown at.
 */
public final class DrawingCanvas extends JComponent {
    public static final int RESOLUTION = 280;
    /** Brush width in drawing pixels: after scaling to MNIST's 20-pixel box this is about a 2-pixel pen. */
    public static final float BRUSH = 22f;

    private final BufferedImage paper = new BufferedImage(RESOLUTION, RESOLUTION, BufferedImage.TYPE_BYTE_GRAY);
    private final List<Runnable> listeners = new ArrayList<>();
    private double lastX, lastY;
    private boolean blank = true;

    public DrawingCanvas() {
        setPreferredSize(new Dimension(RESOLUTION, RESOLUTION));
        setMinimumSize(new Dimension(160, 160));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        setFocusable(true);
        clear();
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                requestFocusInWindow();
                lastX = toPaper(e.getX());
                lastY = toPaper(e.getY());
                stroke(lastX, lastY, lastX, lastY);
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (!isEnabled()) return;
                double x = toPaper(e.getX()), y = toPaper(e.getY());
                stroke(lastX, lastY, x, y);
                lastX = x;
                lastY = y;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** Called after every change to the drawing (on the UI thread). */
    public void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    public void clear() {
        Graphics2D g = paper.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, RESOLUTION, RESOLUTION);
        g.dispose();
        blank = true;
        repaint();
        listeners.forEach(Runnable::run);
    }

    public boolean isBlank() {
        return blank;
    }

    /** Draws a line of ink in drawing coordinates (also used by tests). */
    public void stroke(double x0, double y0, double x1, double y1) {
        Graphics2D g = paper.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(BRUSH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x0, y0, x1, y1));
        g.dispose();
        blank = false;
        repaint();
        listeners.forEach(Runnable::run);
    }

    /** The drawing as ink amounts, row by row: 0 for paper, 1 for full ink. */
    public double[] ink() {
        double[] out = new double[RESOLUTION * RESOLUTION];
        Raster r = paper.getRaster();
        for (int y = 0; y < RESOLUTION; y++) {
            for (int x = 0; x < RESOLUTION; x++) out[y * RESOLUTION + x] = 1 - r.getSample(x, y, 0) / 255.0;
        }
        return out;
    }

    private double side() {
        return Math.min(getWidth(), getHeight());
    }

    private double toPaper(int screen) {
        double s = side();
        return s <= 0 ? screen : screen * RESOLUTION / s;
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        int s = (int) side();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(paper, 0, 0, s, s, null);
        Color border = UIManager.getColor("Component.borderColor");
        g.setColor(border == null ? Color.GRAY : border);
        g.drawRect(0, 0, s - 1, s - 1);
        if (!isEnabled()) {
            g.setColor(new Color(128, 128, 128, 90));
            g.fillRect(0, 0, s, s);
        }
        g.dispose();
    }
}
