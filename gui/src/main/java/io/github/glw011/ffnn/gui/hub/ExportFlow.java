package io.github.glw011.ffnn.gui.hub;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.filechooser.FileNameExtensionFilter;

import io.github.glw011.ffnn.app.export.ExportSource;
import io.github.glw011.ffnn.app.export.Exporter;
import io.github.glw011.ffnn.app.export.Exporters;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Folders;
import io.github.glw011.ffnn.gui.support.Messages;

/**
 * Export on demand (FR-61, FR-62): pick a file (default {@code results/details/}), write it, say where it went.
 * The menu shows whatever exporters the registry offers for the entry, so new formats need no change here.
 */
final class ExportFlow {
    /** Asks where to save; returns null if the student cancels. Replaceable in tests. */
    interface Chooser {
        Path choose(Component parent, Path suggested);
    }

    private final AppContext ctx;
    private final Messages m;
    private final Chooser chooser;
    private final BiConsumer<Component, Path> saved;

    ExportFlow(AppContext ctx) {
        this.ctx = ctx;
        this.m = ctx.messages();
        this.chooser = this::chooseWithDialog;
        this.saved = this::tellSaved;
    }

    /** For tests: replaces the file dialog and the "saved" message. */
    ExportFlow(AppContext ctx, Chooser chooser, BiConsumer<Component, Path> saved) {
        this.ctx = ctx;
        this.m = ctx.messages();
        this.chooser = chooser;
        this.saved = saved;
    }

    List<Exporter> available(ExportSource source) {
        return ctx.exporters().available(source);
    }

    /** Shows a menu of the formats for this entry under the button (or exports straight away if there's one). */
    void showMenu(JButton anchor, ExportSource source) {
        List<Exporter> options = available(source);
        if (options.size() == 1) {
            export(anchor, options.get(0), source);
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        for (Exporter e : options) {
            JMenuItem item = new JMenuItem(label(e));
            item.setToolTipText(m.get("export." + e.id() + ".tip"));
            item.addActionListener(a -> export(anchor, e, source));
            menu.add(item);
        }
        menu.show(anchor, 0, anchor.getHeight());
    }

    String label(Exporter e) {
        return m.get("export." + e.id());
    }

    /** Returns the file written, or null if cancelled or it failed (the student has been told). */
    Path export(Component parent, Exporter exporter, ExportSource source) {
        Path suggested = ctx.workspace().resultDetails().resolve(exporter.fileName(source));
        Path target = chooser.choose(parent, suggested);
        if (target == null) return null;
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            target = target.resolveSibling(target.getFileName() + ".csv");
        }
        try {
            Exporters.write(exporter, source, target);
        } catch (IOException | RuntimeException e) {
            ctx.errors().show(parent, m.get("export.failed", target.getFileName()), m.get("export.failed.todo"), e);
            return null;
        }
        saved.accept(parent, target);
        return target;
    }

    private void tellSaved(Component parent, Path written) {
        String[] buttons = {m.get("export.showFolder"), m.get("dialog.ok")};
        int choice = JOptionPane.showOptionDialog(parent, m.get("export.saved", written.getFileName(), written.getParent()),
                m.get("export.title"), JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, buttons, buttons[1]);
        if (choice == 0) Folders.open(parent, m, written.getParent());
    }

    private Path chooseWithDialog(Component parent, Path suggested) {
        try {
            Files.createDirectories(suggested.getParent());
        } catch (IOException ignored) {
            // The chooser just starts in another folder.
        }
        JFileChooser fc = new JFileChooser(suggested.getParent().toFile()) {
            @Override public void approveSelection() {
                File f = getSelectedFile();
                if (f != null && f.exists()) {
                    int answer = JOptionPane.showConfirmDialog(this, m.get("export.replace", f.getName()),
                            m.get("export.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (answer != JOptionPane.YES_OPTION) return;
                }
                super.approveSelection();
            }
        };
        fc.setDialogTitle(m.get("export.title"));
        fc.setFileFilter(new FileNameExtensionFilter(m.get("export.csvFiles"), "csv"));
        fc.setSelectedFile(suggested.toFile());
        return fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile().toPath() : null;
    }
}
