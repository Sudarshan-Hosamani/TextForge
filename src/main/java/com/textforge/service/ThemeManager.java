package com.textforge.service;

import javafx.scene.Scene;

import java.net.URL;
import java.util.List;

/**
 * Manages application-wide Light, Dark, and System CSS themes on a JavaFX {@link Scene} (Module M1).
 */
public class ThemeManager {
    public static final String MODE_LIGHT = "LIGHT";
    public static final String MODE_DARK = "DARK";
    public static final String MODE_SYSTEM = "SYSTEM";

    private static final String BASE_CSS = "/css/base.css";
    private static final String LIGHT_CSS = "/css/light-theme.css";
    private static final String DARK_CSS = "/css/dark-theme.css";

    private String currentMode = MODE_LIGHT;

    public void applyTheme(Scene scene, String themeMode) {
        if (scene == null) {
            return;
        }
        String normalizedMode = normalizeMode(themeMode);
        this.currentMode = normalizedMode;

        String effectiveThemeCss = resolveThemeStylesheet(normalizedMode);
        List<String> stylesheets = scene.getStylesheets();
        stylesheets.clear();

        addStylesheetIfPresent(stylesheets, BASE_CSS);
        addStylesheetIfPresent(stylesheets, effectiveThemeCss);
    }

    public String cycleTheme(Scene scene) {
        String nextMode = switch (currentMode) {
            case MODE_LIGHT -> MODE_DARK;
            case MODE_DARK -> MODE_SYSTEM;
            default -> MODE_LIGHT;
        };
        applyTheme(scene, nextMode);
        return nextMode;
    }

    public String getCurrentMode() {
        return currentMode;
    }

    private String normalizeMode(String themeMode) {
        if (MODE_DARK.equalsIgnoreCase(themeMode)) {
            return MODE_DARK;
        }
        if (MODE_SYSTEM.equalsIgnoreCase(themeMode)) {
            return MODE_SYSTEM;
        }
        return MODE_LIGHT;
    }

    private String resolveThemeStylesheet(String mode) {
        if (MODE_DARK.equals(mode)) {
            return DARK_CSS;
        }
        if (MODE_SYSTEM.equals(mode)) {
            return isSystemDark() ? DARK_CSS : LIGHT_CSS;
        }
        return LIGHT_CSS;
    }

    private boolean isSystemDark() {
        String osTheme = System.getProperty("textforge.system.theme", "");
        return MODE_DARK.equalsIgnoreCase(osTheme);
    }

    private void addStylesheetIfPresent(List<String> stylesheets, String resourcePath) {
        URL url = getClass().getResource(resourcePath);
        if (url != null) {
            stylesheets.add(url.toExternalForm());
        }
    }
}
