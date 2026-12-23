package com.textforge.controller;

import com.textforge.service.SettingsManager;
import com.textforge.service.ThemeManager;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Main application shell controller managing the menu bar, toolbar, focus mode, and pluggable M2-M4 view slots (Module M1).
 */
public class MainShellController {
    private final BorderPane root;
    private final SettingsManager settingsManager;
    private final ThemeManager themeManager;

    private final Tab editorTab;
    private final Tab inkTab;
    private final Tab graphTab;

    private Node sidebarNode;
    private Node backlinksNode;
    private Label saveStatusLabel;
    private boolean focusMode = false;

    private Runnable onNewNote;
    private Runnable onSave;
    private Runnable onNewFolder;
    private Runnable onRenameNote;
    private Runnable onDeleteNote;

    private MenuItem renameNoteMenuItem;
    private MenuItem deleteNoteMenuItem;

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

        VBox topContainer = new VBox(buildMenuBar(), buildToolbar());
        this.root.setTop(topContainer);
        this.root.setLeft(sidebarNode);
        this.root.setCenter(centerTabs);
        this.root.setRight(backlinksNode);
    }

    private MenuBar buildMenuBar() {
        Menu fileMenu = new Menu("File");

        MenuItem newNoteItem = new MenuItem("New Note (Ctrl+N)");
        newNoteItem.setOnAction(e -> {
            if (onNewNote != null) {
                onNewNote.run();
            }
        });

        MenuItem newFolderItem = new MenuItem("New Folder");
        newFolderItem.setOnAction(e -> {
            if (onNewFolder != null) {
                onNewFolder.run();
            }
        });

        MenuItem saveItem = new MenuItem("Save (Ctrl+S)");
        saveItem.setOnAction(e -> {
            if (onSave != null) {
                onSave.run();
            }
        });

        renameNoteMenuItem = new MenuItem("Rename Current Note");
        renameNoteMenuItem.setDisable(true);
        renameNoteMenuItem.setOnAction(e -> {
            if (onRenameNote != null) {
                onRenameNote.run();
            }
        });

        deleteNoteMenuItem = new MenuItem("Delete Current Note");
        deleteNoteMenuItem.setDisable(true);
        deleteNoteMenuItem.setOnAction(e -> {
            if (onDeleteNote != null) {
                onDeleteNote.run();
            }
        });

        MenuItem focusModeItem = new MenuItem("Toggle Focus Mode");
        focusModeItem.setOnAction(e -> setFocusMode(!focusMode));

        MenuItem exitItem = new MenuItem("Exit");
        exitItem.setOnAction(e -> Platform.exit());

        fileMenu.getItems().addAll(
                newNoteItem,
                newFolderItem,
                new SeparatorMenuItem(),
                saveItem,
                renameNoteMenuItem,
                deleteNoteMenuItem,
                new SeparatorMenuItem(),
                focusModeItem,
                exitItem
        );

        MenuBar menuBar = new MenuBar(fileMenu);
        menuBar.getStyleClass().addAll("tf-surface", "tf-border");
        return menuBar;
    }

    private HBox buildToolbar() {
        HBox toolbar = new HBox();
        toolbar.getStyleClass().addAll("tf-toolbar", "tf-surface", "tf-border");

        var logoStream = getClass().getResourceAsStream("/images/penguin-logo.png");
        if (logoStream != null) {
            ImageView logoView = new ImageView(new Image(logoStream));
            logoView.setFitWidth(28);
            logoView.setFitHeight(28);
            logoView.setPreserveRatio(true);
            toolbar.getChildren().add(logoView);
        }

        Label brandLabel = new Label("Penguin Script");
        brandLabel.getStyleClass().add("tf-text-primary");
        toolbar.getChildren().add(brandLabel);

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

        this.saveStatusLabel = new Label("Saved");
        this.saveStatusLabel.getStyleClass().add("tf-text-secondary");

        toolbar.getChildren().addAll(newNoteButton, saveButton, saveStatusLabel, spacer, focusButton, themeButton);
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

    public void setSaveStatus(String status) {
        if (saveStatusLabel != null && status != null) {
            saveStatusLabel.setText(status);
        }
    }

    public void setOnNewFolder(Runnable onNewFolder) {
        this.onNewFolder = onNewFolder;
    }

    public void setOnRenameNote(Runnable onRenameNote) {
        this.onRenameNote = onRenameNote;
    }

    public void setOnDeleteNote(Runnable onDeleteNote) {
        this.onDeleteNote = onDeleteNote;
    }

    public void setHasActiveNote(boolean hasActiveNote) {
        if (renameNoteMenuItem != null) {
            renameNoteMenuItem.setDisable(!hasActiveNote);
        }
        if (deleteNoteMenuItem != null) {
            deleteNoteMenuItem.setDisable(!hasActiveNote);
        }
    }

    public BorderPane getRoot() {
        return root;
    }
}
