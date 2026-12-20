package io.github.glw011.ffnn.gui.widgets;

import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.Rectangle;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

/** A panel that fills its scroll pane's width (no sideways scrolling) and scrolls up and down. */
public final class ScrollablePanel extends JPanel implements Scrollable {
    private boolean fillHeight;

    public ScrollablePanel(LayoutManager layout) {
        super(layout);
    }

    /**
     * Also fills the scroll pane's height when there is room (so centred content stays centred), and only
     * scrolls up and down when the window is too short for it.
     */
    public ScrollablePanel fillHeightWhenRoom() {
        fillHeight = true;
        return this;
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }

    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 16; }

    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visible.height - 16 : visible.width - 16;
    }

    @Override public boolean getScrollableTracksViewportWidth() { return true; }

    @Override public boolean getScrollableTracksViewportHeight() {
        return fillHeight && getParent() instanceof JViewport v && v.getHeight() >= getPreferredSize().height;
    }
}
