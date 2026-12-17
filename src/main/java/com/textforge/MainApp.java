package com.textforge;

import com.textforge.controller.MainShellController;
import com.textforge.persistence.JsonStorageManager;
import com.textforge.persistence.StorageManager;
import com.textforge.service.SettingsManager;
import com.textforge.service.ThemeManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        StorageManager storageManager = new JsonStorageManager();
        SettingsManager settingsManager = new SettingsManager(storageManager);
        ThemeManager themeManager = new ThemeManager();
        MainShellController shellController = new MainShellController(settingsManager, themeManager);

        Scene scene = new Scene(shellController.getRoot(), 1200, 750);
        themeManager.applyTheme(scene, settingsManager.getThemeMode());

        primaryStage.setTitle("TextForge");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
