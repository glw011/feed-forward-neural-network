package io.github.glw011.ffnn.gui.support;

import java.awt.Container;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import javax.swing.JComponent;

import io.github.glw011.ffnn.app.prefs.AppPreferences;

/**
 * Shows advanced-only controls when Advanced mode is on and hides them when it's off (FR-15). A new
 * advanced feature opts in with one line: {@code advanced.register(myButton)}. Hiding a control never
 * changes any value (FR-15).
 */
public final class AdvancedGate {
    private final AppPreferences prefs;
    private final Set<JComponent> controls = Collections.newSetFromMap(new WeakHashMap<>());
    private final List<Consumer<Boolean>> listeners = new ArrayList<>();

    public AdvancedGate(AppPreferences prefs) {
        this.prefs = prefs;
        prefs.addListener(key -> {
            if (key == AppPreferences.Key.ADVANCED_MODE) update();
        });
    }

    public boolean enabled() {
        return prefs.advancedMode();
    }

    /** Shows {@code control} only in Advanced mode. Returns it, for chaining. */
    public <T extends JComponent> T register(T control) {
        controls.add(control);
        control.setVisible(enabled());
        return control;
    }

    /**
     * For changes other than visibility (e.g. making a field editable). Called now and on every change.
     *
     * @return call to stop listening
     */
    public Runnable onChange(Consumer<Boolean> listener) {
        listeners.add(listener);
        listener.accept(enabled());
        return () -> listeners.remove(listener);
    }

    private void update() {
        boolean on = enabled();
        for (JComponent c : List.copyOf(controls)) {
            c.setVisible(on);
            Container parent = c.getParent();
            if (parent != null) {
                parent.revalidate();
                parent.repaint();
            }
        }
        for (Consumer<Boolean> l : List.copyOf(listeners)) l.accept(on);
    }
}
