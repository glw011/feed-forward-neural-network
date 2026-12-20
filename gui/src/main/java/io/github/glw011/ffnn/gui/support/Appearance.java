package io.github.glw011.ffnn.gui.support;

import java.awt.Font;

import javax.swing.UIManager;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import io.github.glw011.ffnn.app.prefs.AppPreferences;

/** Applies the theme (light/dark) and text size from preferences, now and whenever they change. */
public final class Appearance {
    /** Text scale for the Large option. */
    static final float LARGE_SCALE = 1.25f;

    private Appearance() {}

    /** Sets up the look and feel. Call on the event thread before creating any windows. */
    public static void apply(AppPreferences prefs) {
        if (prefs.theme() == AppPreferences.Theme.DARK) FlatDarkLaf.setup();
        else FlatLightLaf.setup();
        UIManager.put("defaultFont", null);
        Font base = UIManager.getLookAndFeelDefaults().getFont("defaultFont");
        if (base != null && prefs.fontSize() == AppPreferences.FontSize.LARGE) {
            UIManager.put("defaultFont", base.deriveFont(base.getSize2D() * LARGE_SCALE));
        }
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.showButtons", false);
        // UX-3: Home, Help and Advanced are each reachable with Tab (not only with the arrow keys)
        UIManager.put("ToolBar.focusableButtons", true);
        UIManager.put("ToolBar.arrowKeysOnlyNavigation", false);
        UIManager.put("TabbedPane.showTabSeparators", true);
    }

    /** Re-applies after a theme or text-size change and refreshes every open window. */
    public static void reapply(AppPreferences prefs) {
        apply(prefs);
        FlatLaf.updateUI();
    }

    /** Re-applies automatically whenever the theme or text size preference changes. */
    public static void follow(AppPreferences prefs) {
        prefs.addListener(key -> {
            if (key == AppPreferences.Key.THEME || key == AppPreferences.Key.FONT_SIZE) reapply(prefs);
        });
    }
}
