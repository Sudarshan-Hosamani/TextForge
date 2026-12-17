package com.textforge.controller;

import com.textforge.service.SettingsManager;
import com.textforge.service.ThemeManager;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class MainShellController {
    private final BorderPane root;
    private final SettingsManager settingsManager;
    private final ThemeManager themeManager;

    private final Tab editorTab;
    private final Tab inkTab;
    private final Tab graphTab;

    private Node sidebarNode;
    private Node backlinksNode;
    private boolean focusMode = false;

    private Runnable onNewNote;
    private Runnable onSave;

    public MainShellController(SettingsManager settingsManager, ThemeManager themeManager) {
        this.settingsManager = settingsManager;
        this.themeManager = themeManager;

        this.root = new BorderPane();
        this.root.getStyleClass().add("tf-root");

        this.editorTab = new Tab("Editor");
        this.editorTab.setClosable(false);
        this.editorTab.setContent(createPlaceholder("Editor View (M2)"));

        this.inkTab = new Tab("Ink");
        this.inkTab.setClosable(false);
        this.inkTab.setContent(createPlaceholder("Ink Canvas View (M3)"));

        this.graphTab = new Tab("Graph");
        this.graphTab.setClosable(false);
        this.graphTab.setContent(createPlaceholder("Knowledge Graph View (M4)"));

        TabPane centerTabs = new TabPane(editorTab, inkTab, graphTab);
        centerTabs.getStyleClass().add("tf-surface");

        this.sidebarNode = createSidebarPlaceholder("Sidebar (M2)");
        this.backlinksNode = createBacklinksPlaceholder("Backlinks (M4)");

        this.root.setTop(buildToolbar());
        this.root.setLeft(sidebarNode);
        this.root.setCenter(centerTabs);
        this.root.setRight(backlinksNode);
    }

    private HBox buildToolbar() {
        HBox toolbar = new HBox();
        toolbar.getStyleClass().addAll("tf-toolbar", "tf-surface", "tf-border");

        Button newNoteButton = new Button("New Note");
        newNoteButton.getStyleClass().addAll("tf-button", "tf-accent");
        newNoteButton.setOnAction(e -> {
            if (onNewNote != null) {
                onNewNote.run();
            }
        });

        Button saveButton = new Button("Save");
        saveButton.getStyleClass().add("tf-button");
        saveButton.setOnAction(e -> {
            if (onSave != null) {
                onSave.run();
            }
        });

        ToggleButton focusButton = new ToggleButton("Focus Mode");
        focusButton.getStyleClass().add("tf-button");
        focusButton.setOnAction(e -> setFocusMode(focusButton.isSelected()));

        Button themeButton = new Button("Theme: " + settingsManager.getThemeMode());
        themeButton.getStyleClass().add("tf-button");
        themeButton.setOnAction(e -> {
            Scene scene = root.getScene();
            if (scene != null) {
                String nextMode = themeManager.cycleTheme(scene);
                settingsManager.setThemeMode(nextMode);
                themeButton.setText("Theme: " + nextMode);
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        toolbar.getChildren().addAll(newNoteButton, saveButton, spacer, focusButton, themeButton);
        return toolbar;
    }

    private Node createPlaceholder(String text) {
        VBox box = new VBox();
        box.getStyleClass().add("tf-surface");
        Label label = new Label(text);
        label.getStyleClass().add("tf-text-secondary");
        box.getChildren().add(label);
        return box;
    }

    private Node createSidebarPlaceholder(String text) {
        VBox box = new VBox();
        box.getStyleClass().addAll("tf-sidebar", "tf-border");
        Label label = new Label(text);
        label.getStyleClass().add("tf-text-secondary");
        box.getChildren().add(label);
        return box;
    }

    private Node createBacklinksPlaceholder(String text) {
        VBox box = new VBox();
        box.getStyleClass().addAll("tf-sidebar", "tf-backlinks", "tf-border");
        Label label = new Label(text);
        label.getStyleClass().add("tf-text-secondary");
        box.getChildren().add(label);
        return box;
    }

    public void setFocusMode(boolean enabled) {
        this.focusMode = enabled;
        if (enabled) {
            root.setLeft(null);
            root.setRight(null);
        } else {
            root.setLeft(sidebarNode);
            root.setRight(backlinksNode);
        }
    }

    public boolean isFocusMode() {
        return focusMode;
    }

    public void setSidebar(Node node) {
        this.sidebarNode = node;
        if (!focusMode) {
            root.setLeft(node);
        }
    }

    public void setEditorView(Node node) {
        editorTab.setContent(node);
    }

    public void setInkView(Node node) {
        inkTab.setContent(node);
    }

    public void setGraphView(Node node) {
        graphTab.setContent(node);
    }

    public void setBacklinksView(Node node) {
        this.backlinksNode = node;
        if (!focusMode) {
            root.setRight(node);
        }
    }

    public void setOnNewNote(Runnable onNewNote) {
        this.onNewNote = onNewNote;
    }

    public void setOnSave(Runnable onSave) {
        this.onSave = onSave;
    }

    public BorderPane getRoot() {
        return root;
    }
}
