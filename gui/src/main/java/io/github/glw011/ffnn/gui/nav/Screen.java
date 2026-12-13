package io.github.glw011.ffnn.gui.nav;

import javax.swing.JComponent;

/** One full-window screen (Home, New network, a network's hub, ...), shown by the {@link Navigator}. */
public interface Screen {
    /** Unique id used to show this screen. */
    String id();

    /** The screen's content. Created once and reused. */
    JComponent component();

    /** Text for the toolbar title, or null for none. */
    default String title() {
        return null;
    }

    /** Called just after the screen becomes visible. */
    default void onShow() {}

    /** Called just before another screen replaces this one. */
    default void onHide() {}

    /**
     * Asked before leaving this screen or closing the window. A screen with unsaved work asks the
     * student (FR-13) and returns false if they cancel; nothing must change in that case.
     */
    default boolean canLeave() {
        return true;
    }
}
