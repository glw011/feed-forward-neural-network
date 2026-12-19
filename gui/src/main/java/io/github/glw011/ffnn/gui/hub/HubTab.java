package io.github.glw011.ffnn.gui.hub;

import javax.swing.JButton;
import javax.swing.JComponent;

import io.github.glw011.ffnn.app.document.NetworkDocument;

/**
 * One tab of the Network hub (Train, Test, Results, ...). To add a tab, write a class that implements
 * this and add one line to {@link HubTabs#create}.
 */
public interface HubTab {
    /** The tab's label. */
    String title();

    /** The tab's content. Created once and reused for every network. */
    JComponent component();

    /** Called when a network is opened in the hub and whenever it changes. */
    default void documentChanged(NetworkDocument doc) {}

    /** Called when the student switches to this tab. */
    default void onSelected() {}

    /** The button Enter presses while this tab is showing (UX-3), or null for none. */
    default JButton defaultButton() { return null; }

    /** Shown only in Advanced mode (FR-15). */
    default boolean advancedOnly() { return false; }
}
