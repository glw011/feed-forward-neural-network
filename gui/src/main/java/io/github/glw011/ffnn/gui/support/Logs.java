package io.github.glw011.ffnn.gui.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/** Sends log messages to {@code logs/app-0.log} in the workspace (5 files of 1 MB, newest first). */
public final class Logs {
    private static FileHandler current;

    private Logs() {}

    /** Starts writing the log to {@code logsDir}, replacing any log file opened before. */
    public static synchronized void install(Path logsDir) {
        uninstall();
        System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tF %1$tT %4$-7s %3$s: %5$s%6$s%n");
        Logger root = Logger.getLogger("");
        try {
            Files.createDirectories(logsDir);
            FileHandler file = new FileHandler(logsDir.resolve("app-%g.log").toString(), 1_000_000, 5, true);
            file.setFormatter(new SimpleFormatter());
            file.setEncoding("UTF-8");
            file.setLevel(Level.INFO);
            root.addHandler(file);
            current = file;
        } catch (IOException e) {
            root.log(Level.WARNING, "Couldn't open a log file in " + logsDir + "; logging to the console only", e);
        }
    }

    /** Stops writing to the log file and closes it (so its folder can be moved, even on Windows). */
    public static synchronized void uninstall() {
        if (current == null) return;
        Logger.getLogger("").removeHandler(current);
        current.close();
        current = null;
    }
}
