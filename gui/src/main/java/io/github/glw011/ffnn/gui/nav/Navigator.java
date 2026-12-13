package io.github.glw011.ffnn.gui.nav;

import java.awt.CardLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JPanel;

/** Switches between {@link Screen}s in one window, asking the current screen first (FR-13). */
public final class Navigator {
    private final CardLayout layout = new CardLayout();
    private final JPanel container = new JPanel(layout);
    private final Map<String, Screen> screens = new LinkedHashMap<>();
    private final List<Consumer<Screen>> listeners = new ArrayList<>();
    private Screen current;

    public JPanel container() {
        return container;
    }

    /** Adds a screen, or replaces the one with the same id (which must not be showing). */
    public void register(Screen screen) {
        Screen old = screens.put(screen.id(), screen);
        if (old != null) {
            if (old == current) throw new IllegalStateException("Can't replace the screen that is showing");
            container.remove(old.component());
        }
        container.add(screen.component(), screen.id());
    }

    public Optional<Screen> screen(String id) {
        return Optional.ofNullable(screens.get(id));
    }

    public Screen current() {
        return current;
    }

    /**
     * Shows the screen with {@code id}.
     *
     * @return false if the current screen refused to be left (nothing changed)
     */
    public boolean show(String id) {
        Screen next = screens.get(id);
        if (next == null) throw new IllegalArgumentException("No screen " + id);
        if (next == current) return true;
        if (current != null) {
            if (!current.canLeave()) return false;
            current.onHide();
        }
        current = next;
        layout.show(container, id);
        next.onShow();
        listeners.forEach(l -> l.accept(next));
        return true;
    }

    /** True if the window may close (the current screen agreed). */
    public boolean canClose() {
        return current == null || current.canLeave();
    }

    /** Tells listeners the current screen's title or state changed (e.g. unsaved marker). */
    public void refresh() {
        if (current != null) listeners.forEach(l -> l.accept(current));
    }

    /** Called with the new screen after every change. */
    public void addListener(Consumer<Screen> listener) {
        listeners.add(listener);
    }
}
