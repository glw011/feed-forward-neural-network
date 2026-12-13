package io.github.glw011.ffnn.gui.support;

import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;

/** Opens a folder in the system file manager, or shows its path when that isn't possible. */
public final class Folders {
    private static final Logger LOG = Logger.getLogger(Folders.class.getName());

    private Folders() {}

    public static void open(Component parent, Messages m, Path dir) {
        try {
            Files.createDirectories(dir);
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir.toFile());
                return;
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.INFO, "Couldn't open " + dir, e);
        }
        JOptionPane.showMessageDialog(parent, m.get("results.openFolder.manual", dir), m.get("results.openFolder"),
                JOptionPane.INFORMATION_MESSAGE);
    }
}
