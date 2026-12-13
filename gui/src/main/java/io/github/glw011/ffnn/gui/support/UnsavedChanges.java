package io.github.glw011.ffnn.gui.support;

import java.awt.Component;
import java.util.function.BooleanSupplier;

import javax.swing.JOptionPane;

import io.github.glw011.ffnn.app.document.NetworkDocument;

/** The Save / Don't save / Cancel question asked before unsaved changes would be lost (FR-13). */
public final class UnsavedChanges {
    public enum Choice { SAVE, DISCARD, CANCEL }

    /** Asks the student; replaceable in tests. */
    @FunctionalInterface
    public interface Asker {
        Choice ask(Component parent, String networkName);
    }

    private final Asker asker;

    public UnsavedChanges(Messages messages) {
        this((parent, name) -> dialog(parent, messages, name));
    }

    public UnsavedChanges(Asker asker) {
        this.asker = asker;
    }

    /**
     * Returns true if it's OK to move on from {@code doc}: it has no unsaved changes, the student chose
     * Don't save, or chose Save and {@code save} succeeded. Cancel (or a failed save) returns false
     * and changes nothing.
     */
    public boolean confirmLeave(Component parent, NetworkDocument doc, BooleanSupplier save) {
        if (doc == null || !doc.isDirty()) return true;
        return switch (asker.ask(parent, doc.name())) {
            case SAVE -> save.getAsBoolean();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    private static Choice dialog(Component parent, Messages m, String name) {
        String[] options = {m.get("unsaved.save"), m.get("unsaved.discard"), m.get("unsaved.cancel")};
        int answer = JOptionPane.showOptionDialog(parent, m.get("unsaved.message", name), m.get("unsaved.title"),
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> Choice.SAVE;
            case 1 -> Choice.DISCARD;
            default -> Choice.CANCEL;
        };
    }
}
