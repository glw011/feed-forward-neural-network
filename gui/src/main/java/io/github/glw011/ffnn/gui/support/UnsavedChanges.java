package io.github.glw011.ffnn.gui.support;

import java.awt.Component;
import java.util.Set;
import java.util.function.BooleanSupplier;

import javax.swing.JOptionPane;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.UnsavedChange;

/** The Save / Don't save / Cancel question asked before unsaved changes would be lost (FR-13). */
public final class UnsavedChanges {
    public enum Choice { SAVE, DISCARD, CANCEL }

    /** Asks the student; replaceable in tests. */
    @FunctionalInterface
    public interface Asker {
        Choice ask(Component parent, NetworkDocument doc);
    }

    private final Asker asker;

    public UnsavedChanges(Messages messages) {
        this((parent, doc) -> dialog(parent, messages, doc));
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
        return switch (asker.ask(parent, doc)) {
            case SAVE -> save.getAsBoolean();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    /** The question, naming exactly what "Don't save" would lose (UX-6). */
    public static String message(Messages m, NetworkDocument doc) {
        Set<UnsavedChange> changes = doc.unsavedChanges();
        if (changes.isEmpty()) return m.get("unsaved.message", doc.name());
        StringBuilder list = new StringBuilder();
        if (changes.contains(UnsavedChange.NEW)) {
            list.append("\n  • ").append(m.get("unsaved.change.NEW"));
        } else {
            for (UnsavedChange c : changes) list.append("\n  • ").append(m.get("unsaved.change." + c.name()));
        }
        return m.get("unsaved.message.list", doc.name(), list.toString());
    }

    private static Choice dialog(Component parent, Messages m, NetworkDocument doc) {
        String[] options = {m.get("unsaved.save"), m.get("unsaved.discard"), m.get("unsaved.cancel")};
        int answer = JOptionPane.showOptionDialog(parent, message(m, doc), m.get("unsaved.title"),
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> Choice.SAVE;
            case 1 -> Choice.DISCARD;
            default -> Choice.CANCEL;
        };
    }
}
