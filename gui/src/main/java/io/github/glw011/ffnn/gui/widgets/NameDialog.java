package io.github.glw011.ffnn.gui.widgets;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.Optional;
import java.util.function.Function;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;

/** Asks for a network name, checking it as you type; OK only works when the name is valid. */
public final class NameDialog {
    private NameDialog() {}

    /**
     * @param validator full check of a proposed name (format and duplicates)
     * @return the trimmed name, or empty if cancelled
     */
    public static Optional<String> ask(Component parent, Messages m, String title, String prompt, String initial,
                                       Function<String, Optional<String>> validator) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        ValidatedField field = new ValidatedField(28, validator);
        field.setText(initial);
        JButton ok = new JButton(m.get("dialog.ok"));
        JButton cancel = new JButton(m.get("unsaved.cancel"));
        String[] result = {null};
        ok.addActionListener(e -> {
            if (!field.isValueValid()) return;
            result[0] = field.text().trim();
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());
        field.addChangeListener(() -> ok.setEnabled(field.isValueValid()));
        ok.setEnabled(field.isValueValid());

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(Ui.padding(Ui.GAP));
        content.add(new JLabel(prompt), BorderLayout.NORTH);
        content.add(field, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancel);
        buttons.add(ok);
        content.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setMinimumSize(new java.awt.Dimension(420, dialog.getHeight()));
        dialog.setLocationRelativeTo(parent);
        SwingUtilities.invokeLater(() -> {
            field.field().requestFocusInWindow();
            field.field().selectAll();
        });
        dialog.setVisible(true);
        return Optional.ofNullable(result[0]);
    }
}
