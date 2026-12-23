package com.textforge.service;

import com.textforge.model.AppSettings;
import com.textforge.persistence.StorageManager;

/**
 * Manages loading and persisting {@link AppSettings} (Module M1).
 */
public class SettingsManager {
    public static final String DEFAULT_THEME_MODE = "LIGHT";
    public static final String DEFAULT_WORKSPACE_PATH = "./data";

    private final StorageManager storageManager;
    private AppSettings currentSettings;

    public SettingsManager(StorageManager storageManager) {
        this.storageManager = storageManager;
        this.currentSettings = loadOrDefault();
    }

    private AppSettings loadOrDefault() {
        AppSettings loaded = storageManager.loadSettings();
        if (loaded == null) {
            AppSettings defaults = new AppSettings(DEFAULT_THEME_MODE, DEFAULT_WORKSPACE_PATH);
            storageManager.saveSettings(defaults);
            return defaults;
        }
        if (loaded.getThemeMode() == null || loaded.getThemeMode().isBlank()) {
            loaded.setThemeMode(DEFAULT_THEME_MODE);
        }
        if (loaded.getWorkspacePath() == null || loaded.getWorkspacePath().isBlank()) {
            loaded.setWorkspacePath(DEFAULT_WORKSPACE_PATH);
        }
        return loaded;
    }

    public AppSettings getSettings() {
        return currentSettings;
    }

    public void saveSettings(AppSettings settings) {
        if (settings == null) {
            return;
        }
        this.currentSettings = settings;
        storageManager.saveSettings(settings);
    }

    public String getThemeMode() {
        return currentSettings.getThemeMode();
    }

    public void setThemeMode(String themeMode) {
        if (themeMode == null || themeMode.isBlank()) {
            return;
        }
        currentSettings.setThemeMode(themeMode);
        storageManager.saveSettings(currentSettings);
    }
}
