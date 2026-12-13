package io.github.glw011.ffnn.gui.widgets;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.gui.support.Messages;

/**
 * A text field that checks itself as you type (UX-4): an invalid value gets a red outline and a short
 * message underneath, no dialog. An optional hint (e.g. "a network with this name exists") shows in
 * the same place in a calmer color without making the field invalid.
 */
public final class ValidatedField extends JPanel {
    private final JTextField field;
    private final JTextArea message = new JTextArea(" ");
    private final Function<String, Optional<String>> validator;
    private Function<String, Optional<String>> hint = s -> Optional.empty();
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean valid;

    /**
     * @param validator returns the problem with a value, or empty if it's fine
     */
    public ValidatedField(int columns, Function<String, Optional<String>> validator) {
        super(new BorderLayout(0, 2));
        this.validator = validator;
        field = new JTextField(columns);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setEditable(false);
        message.setFocusable(false);
        message.setOpaque(false);
        message.setBorder(null);
        ((javax.swing.text.DefaultCaret) message.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        message.putClientProperty(FlatClientProperties.STYLE, "font: -1");
        add(field, BorderLayout.CENTER);
        add(message, BorderLayout.SOUTH);
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { validateNow(); }
            @Override public void removeUpdate(DocumentEvent e) { validateNow(); }
            @Override public void changedUpdate(DocumentEvent e) { validateNow(); }
        });
        validateNow();
    }

    /** Shows a non-blocking hint when the value is valid (checked on every change). */
    public void setHint(Function<String, Optional<String>> hint) {
        this.hint = hint;
        validateNow();
    }

    public JTextField field() {
        return field;
    }

    public String text() {
        return field.getText();
    }

    public void setText(String text) {
        field.setText(text);
    }

    public boolean isValueValid() {
        return valid;
    }

    /** The current problem, if any. */
    public Optional<String> problem() {
        return validator.apply(field.getText());
    }

    /** The message shown under the field (a problem, a hint, or blank). */
    public String message() {
        return message.getText().trim();
    }

    public void setEditable(boolean editable) {
        field.setEditable(editable);
    }

    /** Called after every change, valid or not. */
    public void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    public void validateNow() {
        Optional<String> problem = validator.apply(field.getText());
        valid = problem.isEmpty();
        if (!valid) {
            field.putClientProperty(FlatClientProperties.OUTLINE, FlatClientProperties.OUTLINE_ERROR);
            message.setForeground(UIManager.getColor("Component.error.focusedBorderColor"));
            message.setText(problem.get());
        } else {
            field.putClientProperty(FlatClientProperties.OUTLINE, null);
            Optional<String> h = hint.apply(field.getText());
            message.setForeground(UIManager.getColor("Component.warning.focusedBorderColor"));
            message.setText(h.orElse(" "));
        }
        for (Runnable l : List.copyOf(listeners)) l.run();
    }

    /** A validator for whole numbers from {@code min} to {@code max}. */
    public static Function<String, Optional<String>> intRange(Messages m, String what, int min, int max) {
        return s -> {
            try {
                int v = Integer.parseInt(s.trim());
                return v < min || v > max ? Optional.of(m.get("validate.range", what, min, max)) : Optional.empty();
            } catch (NumberFormatException e) {
                return Optional.of(m.get("validate.whole", what));
            }
        };
    }

    /** Parses a decimal typed with either '.' or ',' (e.g. "0,1"). */
    public static double parseDecimal(String s) {
        return Double.parseDouble(s.trim().replace(',', '.'));
    }
}
