package io.github.glw011.ffnn.gui.help;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;

/**
 * The glossary, in its own window so it can stay open beside the app while the student works. One window
 * per app window; opening it again brings it to the front.
 */
public final class GlossaryWindow extends JDialog {
    private static final Map<Window, GlossaryWindow> OPEN = new WeakHashMap<>();

    private final Glossary glossary;
    private final DefaultListModel<Glossary.Entry> shown = new DefaultListModel<>();
    private final JList<Glossary.Entry> list = new JList<>(shown);
    private final JTextField search = new JTextField(16);
    private final JLabel term = new JLabel(" ");
    private final JTextArea text = new JTextArea();

    /** Shows the glossary (creating it the first time), optionally at one word. */
    public static void show(Component parent, Messages m, String id) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        if (owner == null && parent instanceof Window w) owner = w;
        GlossaryWindow g = OPEN.get(owner);
        if (g == null || !g.isDisplayable()) {
            g = new GlossaryWindow(owner, m);
            OPEN.put(owner, g);
        }
        if (id != null) g.select(id);
        g.setVisible(true);
        g.toFront();
    }

    GlossaryWindow(Window owner, Messages m) {
        super(owner, m.get("glossary.title"), ModalityType.MODELESS);
        glossary = new Glossary(m);

        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, m.get("glossary.search"));
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        search.setToolTipText(m.get("glossary.search.tip"));
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
        });

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(e -> showSelected());
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setPreferredSize(new Dimension(260, 420));

        term.putClientProperty(FlatClientProperties.STYLE_CLASS, "h2");
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setOpaque(false);
        text.setFont(javax.swing.UIManager.getFont("Label.font").deriveFont(
                javax.swing.UIManager.getFont("Label.font").getSize2D() * 1.1f));
        text.setText(m.get("glossary.intro"));
        text.setBorder(BorderFactory.createEmptyBorder());

        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.add(search, BorderLayout.NORTH);
        left.add(listScroll, BorderLayout.CENTER);
        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.add(term, BorderLayout.NORTH);
        right.add(text, BorderLayout.CENTER);
        right.setPreferredSize(new Dimension(440, 420));

        JPanel content = new JPanel(new BorderLayout(Ui.GAP, 0));
        content.setBorder(Ui.padding(Ui.GAP));
        content.add(left, BorderLayout.WEST);
        content.add(right, BorderLayout.CENTER);
        setContentPane(content);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        filter();
        pack();
        setLocationRelativeTo(owner);
    }

    private void filter() {
        Glossary.Entry was = list.getSelectedValue();
        List<Glossary.Entry> matches = glossary.search(search.getText());
        shown.clear();
        shown.addAll(matches);
        if (was != null && matches.contains(was)) list.setSelectedValue(was, true);
        else if (!matches.isEmpty() && !search.getText().isBlank()) list.setSelectedIndex(0);
    }

    void select(String id) {
        search.setText("");
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).id().equals(id)) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
                return;
            }
        }
    }

    private void showSelected() {
        Glossary.Entry e = list.getSelectedValue();
        if (e == null) return;
        term.setText(e.term());
        text.setText(e.text());
        text.setCaretPosition(0);
    }
}
