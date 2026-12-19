package io.github.glw011.ffnn.gui.widgets;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ConfusionGridTest {
    private static final int[][] COUNTS = {{3, 1, 0}, {0, 3, 0}, {0, 1, 2}};

    @Test
    void findsTheCellUnderTheMouseAndReportsClicks() {
        ConfusionGrid grid = new ConfusionGrid();
        grid.setCounts(COUNTS);
        grid.setTitles("Real digit", "Network guessed", "Real {0}, guessed {1}: {2} pictures");
        grid.setSize(grid.getPreferredSize());
        List<String> clicked = new ArrayList<>();
        grid.onCellClicked((r, c) -> clicked.add(r + "->" + c));

        Point inCell21 = centre(grid, 2, 1);
        assertThat(grid.cellAt(inCell21)).containsExactly(2, 1);
        assertThat(grid.cellAt(new Point(1, 1))).containsExactly(-1, -1);   // the label margin
        assertThat(grid.getToolTipText(event(grid, inCell21, MouseEvent.MOUSE_MOVED))).isEqualTo("Real 2, guessed 1: 1 pictures");

        for (var l : grid.getMouseListeners()) l.mouseClicked(event(grid, inCell21, MouseEvent.MOUSE_CLICKED));
        assertThat(clicked).containsExactly("2->1");
    }

    @Test
    void paintsWithoutErrors() {
        ConfusionGrid grid = new ConfusionGrid();
        grid.setCounts(COUNTS);
        grid.setSize(grid.getPreferredSize());
        BufferedImage img = new BufferedImage(grid.getWidth(), grid.getHeight(), BufferedImage.TYPE_INT_RGB);
        grid.paint(img.getGraphics());
        new ConfusionGrid().paint(img.getGraphics());   // nothing to show yet
    }

    /** The middle of cell (row, col), found by scanning (the layout depends on the font). */
    private static Point centre(ConfusionGrid grid, int row, int col) {
        int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1;
        for (int x = 0; x < grid.getWidth(); x++) {
            for (int y = 0; y < grid.getHeight(); y++) {
                int[] c = grid.cellAt(new Point(x, y));
                if (c[0] == row && c[1] == col) {
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                }
            }
        }
        return new Point((minX + maxX) / 2, (minY + maxY) / 2);
    }

    private static MouseEvent event(ConfusionGrid grid, Point p, int id) {
        return new MouseEvent(grid, id, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1);
    }
}
