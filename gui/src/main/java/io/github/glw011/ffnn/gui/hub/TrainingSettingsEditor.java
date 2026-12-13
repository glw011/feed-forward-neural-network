package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsChange;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.SettingsFields;

/**
 * Advanced: change a network's epochs, batch size and learning rate (FR-48). A network with learned weights
 * gets two warnings: one before the editor opens, and an "Are you sure?" listing every old → new value.
 */
final class TrainingSettingsEditor {
    /** The two warnings; replaceable in tests. */
    interface Prompts {
        /** Warning (1). True to continue to the editor. */
        boolean continueEditing(Component parent);

        /** Warning (2). True to apply the change; false goes back to the editor. */
        boolean confirm(Component parent, SettingsChange change);
    }

    enum Outcome {
        /** Nothing was different, so the editor just closes. */
        NO_CHANGE,
        /** The new settings are on the network. */
        APPLIED,
        /** The student chose Go back: the editor stays open with their edits. */
        GO_BACK
    }

    private final Messages m;
    private final Prompts prompts;

    TrainingSettingsEditor(Messages m) {
        this.m = m;
        this.prompts = new DialogPrompts(m);
    }

    TrainingSettingsEditor(Messages m, Prompts prompts) {
        this.m = m;
        this.prompts = prompts;
    }

    /** Shows warning (1) if needed, then the editor. */
    void open(Component parent, NetworkDocument doc) {
        if (doc.status().hasLearnedWeights() && !prompts.continueEditing(parent)) return;
        new EditorDialog(parent, doc).setVisible(true);
    }

    /** What Save does: compare, ask (2) if the network has learned weights, then apply. */
    Outcome save(Component parent, NetworkDocument doc, TrainingSettings edited) {
        SettingsChange change = SettingsChange.between(doc.settings(), edited);
        if (change.isEmpty()) return Outcome.NO_CHANGE;
        if (doc.status().hasLearnedWeights() && !prompts.confirm(parent, change)) return Outcome.GO_BACK;
        doc.updateTrainingSettings(edited);
        return Outcome.APPLIED;
    }

    private final class EditorDialog extends JDialog {
        EditorDialog(Component parent, NetworkDocument doc) {
            super(SwingUtilities.getWindowAncestor(parent), m.get("editSettings.title"), ModalityType.APPLICATION_MODAL);
            SettingsFields fields = new SettingsFields(m);
            fields.set(doc.settings());

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(4, 0, 4, Ui.GAP);
            int row = 0;
            for (Object[] r : new Object[][] {{"settings.epochs", fields.epochs()}, {"settings.batch", fields.batch()},
                    {"settings.learningRate", fields.learningRate()}}) {
                c.gridy = row++;
                c.gridx = 0;
                c.anchor = GridBagConstraints.NORTHWEST;
                form.add(new JLabel(m.get((String) r[0])), c);
                c.gridx = 1;
                c.weightx = 1; // keeps the form against the left edge
                form.add((Component) r[1], c);
                c.weightx = 0;
            }

            JButton save = new JButton(m.get("editSettings.save")); // the default button, so FlatLaf draws it in the accent colour
            JButton cancel = new JButton(m.get("editSettings.cancel"));
            save.setMnemonic(KeyEvent.VK_S);
            Runnable validity = () -> save.setEnabled(fields.isValid());
            fields.addChangeListener(validity);
            validity.run();
            save.addActionListener(e -> {
                if (!fields.isValid()) return;
                if (save(this, doc, fields.value()) != Outcome.GO_BACK) dispose();
            });
            cancel.addActionListener(e -> dispose());
            getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
            getRootPane().setDefaultButton(save);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.add(cancel);
            buttons.add(save);

            JPanel top = new JPanel(new BorderLayout(0, 8));
            top.add(Ui.subheading(m.get("editSettings.heading", doc.name())), BorderLayout.NORTH);
            top.add(Ui.note("<html><div style='width:360px'>" + m.get("editSettings.structure") + "</div></html>"),
                    BorderLayout.CENTER);

            JPanel content = new JPanel(new BorderLayout(0, Ui.GAP));
            content.setBorder(Ui.padding(Ui.GAP));
            content.add(top, BorderLayout.NORTH);
            content.add(form, BorderLayout.CENTER);
            content.add(buttons, BorderLayout.SOUTH);
            setContentPane(content);
            pack();
            setSize(getWidth() + 200, getHeight()); // room for a validation message beside the field's width
            setLocationRelativeTo(parent);
            // Grow (never shrink) when a validation message needs more room, so the form isn't squashed.
            fields.addChangeListener(() -> SwingUtilities.invokeLater(() -> {
                java.awt.Dimension want = getPreferredSize();
                if (want.height > getHeight()) setSize(getWidth(), want.height);
            }));
        }
    }

    /** The real warnings, as message boxes. */
    static final class DialogPrompts implements Prompts {
        private final Messages m;

        DialogPrompts(Messages m) {
            this.m = m;
        }

        @Override public boolean continueEditing(Component parent) {
            String[] options = {m.get("editSettings.continue"), m.get("editSettings.cancel")};
            return JOptionPane.showOptionDialog(parent, wrap(m.get("editSettings.warn")), m.get("editSettings.title"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
        }

        @Override public boolean confirm(Component parent, SettingsChange change) {
            String[] options = {m.get("editSettings.yes"), m.get("editSettings.back")};
            return JOptionPane.showOptionDialog(parent, wrap(confirmText(m, change)), m.get("editSettings.sure.title"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
        }

        private static String wrap(String html) {
            return "<html><div style='width:360px'>" + html + "</div></html>";
        }
    }

    /** "Are you sure?" text: each change as "Epochs: 5 → 10", in the student's language. */
    static String confirmText(Messages m, SettingsChange change) {
        String lines = change.changes().stream()
                .map(f -> "<li>" + m.get("editSettings.change", m.get("settings." + f.field().id()), f.oldValue(), f.newValue()) + "</li>")
                .collect(Collectors.joining());
        return m.get("editSettings.sure") + "<ul>" + lines + "</ul>" + m.get("editSettings.sure.after");
    }
}
