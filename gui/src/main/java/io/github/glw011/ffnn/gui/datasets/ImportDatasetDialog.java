package io.github.glw011.ffnn.gui.datasets;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;

/** The window around {@link ImportDatasetPanel}, opened from the dataset pickers (Advanced mode). */
public final class ImportDatasetDialog {
    private ImportDatasetDialog() {}

    /**
     * Opens the import window and waits until it's closed.
     *
     * @param role       the role selected at first (the picker it was opened from)
     * @param onImported called with the new dataset after a successful import
     */
    public static void open(Component parent, AppContext ctx, DatasetRole role, Consumer<DatasetInfo> onImported) {
        Messages m = ctx.messages();
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, m.get("import.title"), JDialog.ModalityType.APPLICATION_MODAL);
        ImportDatasetPanel form = new ImportDatasetPanel(m, ctx.datasets(), role, ImportDatasetPanel.Runner.SWING);

        JButton importButton = Ui.primaryButton(m.get("import.go"));
        JButton cancel = new JButton(m.get("unsaved.cancel"));
        importButton.addActionListener(e -> form.importNow(info -> {
            dialog.dispose();
            onImported.accept(info);
        }));
        cancel.addActionListener(e -> dialog.dispose());
        form.addChangeListener(() -> {
            importButton.setEnabled(form.canImport());
            if (dialog.isVisible()) {   // grow to fit a long problem message
                int wanted = dialog.getPreferredSize().height;
                if (wanted > dialog.getHeight()) {
                    dialog.setSize(dialog.getWidth(), wanted);
                    dialog.validate();
                }
            }
        });
        importButton.setEnabled(form.canImport());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.GAP / 2, 0));
        buttons.add(cancel);
        buttons.add(importButton);
        JPanel content = new JPanel(new BorderLayout(0, Ui.GAP));
        content.setBorder(Ui.padding(Ui.GAP));
        content.add(Ui.heading(m.get("import.title")), BorderLayout.NORTH);
        content.add(form, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        content.registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(importButton);
        dialog.pack();
        // Wrapped text only knows its height once it has a width: measure again now that it has one.
        invalidateAll(content);
        dialog.pack();
        dialog.setSize(Math.max(dialog.getWidth(), 620), dialog.getHeight());
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void invalidateAll(java.awt.Component c) {
        c.invalidate();
        if (c instanceof java.awt.Container k) for (java.awt.Component child : k.getComponents()) invalidateAll(child);
    }
}
