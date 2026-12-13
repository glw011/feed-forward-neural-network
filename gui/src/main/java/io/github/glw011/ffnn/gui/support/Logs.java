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
    private Logs() {}

    public static void install(Path logsDir) {
        System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tF %1$tT %4$-7s %3$s: %5$s%6$s%n");
        Logger root = Logger.getLogger("");
        try {
            Files.createDirectories(logsDir);
            FileHandler file = new FileHandler(logsDir.resolve("app-%g.log").toString(), 1_000_000, 5, true);
            file.setFormatter(new SimpleFormatter());
            file.setEncoding("UTF-8");
            file.setLevel(Level.INFO);
            root.addHandler(file);
        } catch (IOException e) {
            root.log(Level.WARNING, "Couldn't open a log file in " + logsDir + "; logging to the console only", e);
        }
    }
}
