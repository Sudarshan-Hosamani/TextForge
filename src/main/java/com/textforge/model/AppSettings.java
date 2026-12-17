package com.textforge.model;

public class AppSettings {
    private String themeMode;
    private String workspacePath;

    public AppSettings() {
    }

    public AppSettings(String themeMode, String workspacePath) {
        this.themeMode = themeMode;
        this.workspacePath = workspacePath;
    }

    public String getThemeMode() {
        return themeMode;
    }

    public void setThemeMode(String themeMode) {
        this.themeMode = themeMode;
    }

    public String getWorkspacePath() {
        return workspacePath;
    }

    public void setWorkspacePath(String workspacePath) {
        this.workspacePath = workspacePath;
    }
}
