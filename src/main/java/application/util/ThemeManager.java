package application.util;

import javafx.scene.Parent;

import java.util.prefs.Preferences;

/**
 * Single place that knows whether the UI is in light or dark mode.
 *
 * How it works:
 *  - The root layout gets the style class "dark" when dark mode is on.
 *  - The CSS file defines the colors twice: once on ".root" (light)
 *    and once on ".root.dark" (dark).
 *  - The chosen mode is remembered between launches with java.util.prefs.
 */
public final class ThemeManager {

    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static final String DARK_KEY = "darkMode";

    private static boolean dark = PREFS.getBoolean(DARK_KEY, false);

    private ThemeManager() {
        // utility class, no instances
    }

    public static boolean isDark() {
        return dark;
    }

    /** Applies the current theme to a screen's root layout. */
    public static void apply(Parent root) {
        if (dark) {
            if (!root.getStyleClass().contains("dark")) {
                root.getStyleClass().add("dark");
            }
        } else {
            root.getStyleClass().remove("dark");
        }
    }

    /** Switches light <-> dark and applies it to the given screen. */
    public static void toggle(Parent root) {
        dark = !dark;
        PREFS.putBoolean(DARK_KEY, dark);
        apply(root);
    }
}
