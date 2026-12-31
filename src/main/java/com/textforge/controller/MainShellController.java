package com.textforge.controller;

import com.textforge.service.SettingsManager;
import com.textforge.service.ThemeManager;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/**
 * 5-zone Obsidian-style main application shell controller (Module M1).
 * Zones: Activity Ribbon, Collapsible Left Drawer, Center Tabbed/Split Workspace,
 * Collapsible Right Inspector, and Bottom Status Bar with toast notifications.
 */
public class MainShellController {
    // Minimal 16-24px Lucide-style SVG icon paths.
    private static final String ICON_FILES = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z";
    private static final String ICON_SEARCH = "M11 4a7 7 0 1 0 4.9 11.9l4.1 4.1 1.4-1.4-4.1-4.1A7 7 0 0 0 11 4zm0 2a5 5 0 1 1 0 10 5 5 0 0 1 0-10z";
    private static final String ICON_INK = "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zm17.71-10.21a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z";
    private static final String ICON_GRAPH = "M12 2a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM5 14a3 3 0 1 0 0 6 3 3 0 0 0 0-6zm14 0a3 3 0 1 0 0 6 3 3 0 0 0 0-6zm-8.5-6.5l-4 6.5m7-6.5l4 6.5m-9 3h10";
    private static final String ICON_COMMAND = "M13 2L3 14h7l-1 8 10-12h-7l1-8z";
    private static final String ICON_THEME = "M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z";
    private static final String ICON_SETTINGS = "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zm8.94 3l-2.02-.34a6.9 6.9 0 0 0-.6-1.44l1.18-1.66-1.42-1.42-1.66 1.18c-.45-.26-.94-.46-1.44-.6L14.64 3h-2l-.34 2.02c-.5.14-.99.34-1.44.6L9.2 4.44 7.78 5.86l1.18 1.66c-.26.45-.46.94-.6 1.44L6.34 9.3v2l2.02.34c.14.5.34.99.6 1.44l-1.18 1.66 1.42 1.42 1.66-1.18c.45.26.94.46 1.44.6l.34 2.02h2l.34-2.02c.5-.14.99-.34 1.44-.6l1.66 1.18 1.42-1.42-1.18-1.66c.26-.45.46-.94.6-1.44l2.02-.34v-2z";
    private static final String ICON_INSPECTOR = "M4 4h16v16H4V4zm10 2v12h4V6h-4zM6 6v12h6V6H6z";

    private final BorderPane root;
    private final StackPane sceneRoot;
    private final SettingsManager settingsManager;
    private final ThemeManager themeManager;

    private final SplitPane splitPane;
    private final VBox centerWorkspace;
    private final TabPane centerTabs;
    private final Tab editorTab;
    private final Tab inkTab;
    private final Tab graphTab;
    private final SplitPane splitModePane;

    private Node sidebarNode;
    private Node backlinksNode;
    private Node editorNode;
    private Node inkNode;
    private Node graphNode;

    private boolean sidebarVisible = true;
    private boolean inspectorVisible = true;
    private boolean focusMode = false;
    private boolean splitMode = false;

    private Label breadcrumbLabel;
    private Label unsavedDotLabel;
    private Label saveStatusLabel;
    private Label wordCountLabel;
    private Label readingTimeLabel;
    private Label themeStatusLabel;
    private Label toastLabel;
    private SequentialTransition toastTransition;

    private ToggleButton filesRibbonBtn;
    private ToggleButton inkRibbonBtn;
    private ToggleButton graphRibbonBtn;
    private ToggleButton writeModeBtn;
    private ToggleButton inkModeBtn;
    private ToggleButton splitModeBtn;

    private Runnable onNewNote;
    private Runnable onSave;
    private Runnable onSaveInk;
    private Runnable onNewFolder;
    private Runnable onRenameNote;
    private Runnable onDeleteNote;
    private Runnable onQuickSwitcher;
    private Runnable onSearchRequested;
    private Runnable onSettingsRequested;
    private Runnable onThemeChanged;
    private Runnable onToggleTheme;

    private MenuItem renameNoteMenuItem;
    private MenuItem deleteNoteMenuItem;

    public MainShellController(SettingsManager settingsManager, ThemeManager themeManager) {
        this.settingsManager = settingsManager;
        this.themeManager = themeManager;

        this.root = new BorderPane();
        this.root.getStyleClass().add("tf-root");

        // Center tabs
        this.editorNode = createPlaceholder("Editor View (M2)");
        this.inkNode = createPlaceholder("Ink Canvas View (M3)");
        this.graphNode = createPlaceholder("Knowledge Graph View (M4)");

        this.editorTab = new Tab("Editor");
        this.editorTab.setClosable(false);
        this.editorTab.setContent(editorNode);

        this.inkTab = new Tab("Ink");
        this.inkTab.setClosable(false);
        this.inkTab.setContent(inkNode);

        this.graphTab = new Tab("Graph");
        this.graphTab.setClosable(false);
        this.graphTab.setContent(graphNode);

        this.centerTabs = new TabPane(editorTab, inkTab, graphTab);
        this.centerTabs.getStyleClass().addAll("tf-tab-pane", "tf-workspace-pane");
        VBox.setVgrow(this.centerTabs, Priority.ALWAYS);

        this.splitModePane = new SplitPane();
        this.splitModePane.getStyleClass().add("tf-split-pane");
        VBox.setVgrow(this.splitModePane, Priority.ALWAYS);

        // Center workspace = Breadcrumb bar + TabPane (or Split view)
        this.centerWorkspace = new VBox(buildBreadcrumbBar(), centerTabs);
        this.centerWorkspace.getStyleClass().add("tf-workspace-pane");

        this.sidebarNode = createSidebarPlaceholder("Sidebar (M2)");
        this.backlinksNode = createBacklinksPlaceholder("Backlinks & Inspector (M4)");

        // SplitPane hosting Left Drawer | Center Workspace | Right Inspector
        this.splitPane = new SplitPane(sidebarNode, centerWorkspace, backlinksNode);
        this.splitPane.getStyleClass().add("tf-split-pane");
        this.splitPane.setDividerPositions(0.21, 0.79);

        // Assemble 5 zones
        this.root.setTop(buildMenuBar());
        this.root.setLeft(buildActivityRibbon());
        this.root.setCenter(splitPane);
        this.root.setBottom(buildStatusBar());

        // Floating toast notification pill
        this.toastLabel = new Label();
        this.toastLabel.getStyleClass().add("tf-toast");
        this.toastLabel.setVisible(false);
        this.toastLabel.setManaged(false);
        this.toastLabel.setMouseTransparent(true);

        this.sceneRoot = new StackPane(this.root, this.toastLabel);
        StackPane.setAlignment(this.toastLabel, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(this.toastLabel, new Insets(0, 20, 38, 0));

        // Keep ribbon/mode toggles synced when tabs change
        this.centerTabs.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == editorTab && !splitMode) {
                writeModeBtn.setSelected(true);
            } else if (newTab == inkTab && !splitMode) {
                inkModeBtn.setSelected(true);
                inkRibbonBtn.setSelected(true);
            } else if (newTab == graphTab && !splitMode) {
                graphRibbonBtn.setSelected(true);
            }
        });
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

        MenuItem quickSwitcherItem = new MenuItem("Quick Switcher (Ctrl+K)");
        quickSwitcherItem.setOnAction(e -> {
            if (onQuickSwitcher != null) {
                onQuickSwitcher.run();
            }
        });

        MenuItem toggleSidebarItem = new MenuItem("Toggle Sidebar (Ctrl+\\)");
        toggleSidebarItem.setOnAction(e -> toggleSidebar());

        MenuItem focusModeItem = new MenuItem("Toggle Focus Mode");
        focusModeItem.setOnAction(e -> setFocusMode(!focusMode));

        MenuItem exitItem = new MenuItem("Exit");
        exitItem.setOnAction(e -> Platform.exit());

        fileMenu.getItems().addAll(
                newNoteItem,
                newFolderItem,
                quickSwitcherItem,
                new SeparatorMenuItem(),
                saveItem,
                renameNoteMenuItem,
                deleteNoteMenuItem,
                new SeparatorMenuItem(),
                toggleSidebarItem,
                focusModeItem,
                new SeparatorMenuItem(),
                exitItem
        );

        MenuBar menuBar = new MenuBar(fileMenu);
        menuBar.getStyleClass().addAll("tf-menu-bar", "tf-chrome");
        return menuBar;
    }

    private VBox buildActivityRibbon() {
        VBox ribbon = new VBox();
        ribbon.getStyleClass().add("tf-ribbon");

        // Optional mascot logo at the top of the ribbon
        var logoStream = getClass().getResourceAsStream("/images/penguin-logo.png");
        if (logoStream != null) {
            ImageView logoView = new ImageView(new Image(logoStream));
            logoView.setFitWidth(24);
            logoView.setFitHeight(24);
            logoView.setPreserveRatio(true);
            StackPane logoBox = new StackPane(logoView);
            logoBox.setPadding(new Insets(2, 0, 8, 0));
            ribbon.getChildren().add(logoBox);
        }

        filesRibbonBtn = createRibbonToggle(ICON_FILES, "Files / Explorer (Ctrl+\\)");
        filesRibbonBtn.setSelected(true);
        filesRibbonBtn.setOnAction(e -> toggleSidebar());

        Button searchBtn = createRibbonButton(ICON_SEARCH, "Search Notes");
        searchBtn.setOnAction(e -> {
            if (!sidebarVisible) {
                setSidebarVisible(true);
            }
            if (onSearchRequested != null) {
                onSearchRequested.run();
            }
        });

        inkRibbonBtn = createRibbonToggle(ICON_INK, "Ink Canvas");
        inkRibbonBtn.setOnAction(e -> openInkMode());

        graphRibbonBtn = createRibbonToggle(ICON_GRAPH, "Knowledge Graph");
        graphRibbonBtn.setOnAction(e -> openGraphMode());

        Button commandBtn = createRibbonButton(ICON_COMMAND, "Quick Switcher (Ctrl+K)");
        commandBtn.setOnAction(e -> {
            if (onQuickSwitcher != null) {
                onQuickSwitcher.run();
            }
        });

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        ToggleButton inspectorBtn = createRibbonToggle(ICON_INSPECTOR, "Toggle Right Inspector");
        inspectorBtn.setSelected(true);
        inspectorBtn.setOnAction(e -> toggleInspector());

        Button themeBtn = createRibbonButton(ICON_THEME, "Cycle Theme (Light / Dark / System)");
        themeBtn.setOnAction(e -> cycleTheme());

        Button settingsBtn = createRibbonButton(ICON_SETTINGS, "Settings");
        settingsBtn.setOnAction(e -> {
            if (onSettingsRequested != null) {
                onSettingsRequested.run();
            } else {
                showToast("Settings: " + settingsManager.getThemeMode() + " theme");
            }
        });

        ribbon.getChildren().addAll(
                filesRibbonBtn,
                searchBtn,
                inkRibbonBtn,
                graphRibbonBtn,
                commandBtn,
                spacer,
                inspectorBtn,
                themeBtn,
                settingsBtn
        );
        return ribbon;
    }

    private HBox buildBreadcrumbBar() {
        HBox bar = new HBox();
        bar.getStyleClass().add("tf-breadcrumb-bar");

        breadcrumbLabel = new Label("Workspace / No note open");
        breadcrumbLabel.getStyleClass().add("tf-text-secondary");

        unsavedDotLabel = new Label("●");
        unsavedDotLabel.getStyleClass().add("tf-unsaved-dot");
        unsavedDotLabel.setVisible(false);
        unsavedDotLabel.setManaged(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ToggleGroup modeGroup = new ToggleGroup();
        writeModeBtn = new ToggleButton("Write");
        writeModeBtn.getStyleClass().add("tf-mode-btn");
        writeModeBtn.setToggleGroup(modeGroup);
        writeModeBtn.setSelected(true);
        writeModeBtn.setOnAction(e -> openWriteMode());

        inkModeBtn = new ToggleButton("Ink");
        inkModeBtn.getStyleClass().add("tf-mode-btn");
        inkModeBtn.setToggleGroup(modeGroup);
        inkModeBtn.setOnAction(e -> openInkMode());

        splitModeBtn = new ToggleButton("Split");
        splitModeBtn.getStyleClass().add("tf-mode-btn");
        splitModeBtn.setToggleGroup(modeGroup);
        splitModeBtn.setOnAction(e -> openSplitMode());

        HBox modeBox = new HBox(writeModeBtn, inkModeBtn, splitModeBtn);
        modeBox.getStyleClass().add("tf-mode-group");

        bar.getChildren().addAll(breadcrumbLabel, unsavedDotLabel, spacer, modeBox);
        return bar;
    }

    private HBox buildStatusBar() {
        HBox statusBar = new HBox();
        statusBar.getStyleClass().add("tf-status-bar");

        saveStatusLabel = new Label("Saved");
        saveStatusLabel.getStyleClass().add("tf-text-secondary");

        wordCountLabel = new Label("0 words");
        wordCountLabel.getStyleClass().addAll("tf-text-secondary", "tf-mono");

        readingTimeLabel = new Label("< 1 min");
        readingTimeLabel.getStyleClass().addAll("tf-text-secondary", "tf-mono");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label shortcutHint = new Label("Ctrl+K Quick Switcher");
        shortcutHint.getStyleClass().addAll("tf-text-secondary", "tf-mono");

        themeStatusLabel = new Label(settingsManager.getThemeMode());
        themeStatusLabel.getStyleClass().addAll("tf-text-secondary", "tf-mono");

        statusBar.getChildren().addAll(
                saveStatusLabel,
                wordCountLabel,
                readingTimeLabel,
                spacer,
                shortcutHint,
                themeStatusLabel
        );
        return statusBar;
    }

    private Button createRibbonButton(String svgData, String tooltipText) {
        Button btn = new Button();
        btn.getStyleClass().add("tf-ribbon-btn");
        btn.setGraphic(createSvgIcon(svgData));
        btn.setTooltip(new Tooltip(tooltipText));
        return btn;
    }

    private ToggleButton createRibbonToggle(String svgData, String tooltipText) {
        ToggleButton btn = new ToggleButton();
        btn.getStyleClass().add("tf-ribbon-btn");
        btn.setGraphic(createSvgIcon(svgData));
        btn.setTooltip(new Tooltip(tooltipText));
        return btn;
    }

    private SVGPath createSvgIcon(String svgData) {
        SVGPath icon = new SVGPath();
        icon.setContent(svgData);
        icon.getStyleClass().add("tf-ribbon-icon");
        return icon;
    }

    private void rebuildSplitPaneItems() {
        splitPane.getItems().clear();
        if (sidebarVisible && sidebarNode != null) {
            splitPane.getItems().add(sidebarNode);
        }
        splitPane.getItems().add(centerWorkspace);
        if (inspectorVisible && backlinksNode != null) {
            splitPane.getItems().add(backlinksNode);
        }
        if (splitPane.getItems().size() == 3) {
            splitPane.setDividerPositions(0.21, 0.79);
        } else if (splitPane.getItems().size() == 2) {
            splitPane.setDividerPositions(sidebarVisible ? 0.22 : 0.78);
        }
    }

    public void openWriteMode() {
        splitMode = false;
        editorTab.setContent(editorNode);
        inkTab.setContent(inkNode);
        if (!centerWorkspace.getChildren().contains(centerTabs)) {
            centerWorkspace.getChildren().set(1, centerTabs);
        }
        centerTabs.getSelectionModel().select(editorTab);
        writeModeBtn.setSelected(true);
        inkRibbonBtn.setSelected(false);
        graphRibbonBtn.setSelected(false);
    }

    public void openInkMode() {
        splitMode = false;
        editorTab.setContent(editorNode);
        inkTab.setContent(inkNode);
        if (!centerWorkspace.getChildren().contains(centerTabs)) {
            centerWorkspace.getChildren().set(1, centerTabs);
        }
        centerTabs.getSelectionModel().select(inkTab);
        inkModeBtn.setSelected(true);
        inkRibbonBtn.setSelected(true);
        graphRibbonBtn.setSelected(false);
    }

    public void openGraphMode() {
        splitMode = false;
        if (!centerWorkspace.getChildren().contains(centerTabs)) {
            centerWorkspace.getChildren().set(1, centerTabs);
        }
        centerTabs.getSelectionModel().select(graphTab);
        inkRibbonBtn.setSelected(false);
        graphRibbonBtn.setSelected(true);
    }

    public void openSplitMode() {
        splitMode = true;
        // Detach from tabs before inserting into the SplitPane to avoid duplicate-parent errors.
        editorTab.setContent(null);
        inkTab.setContent(null);
        splitModePane.getItems().setAll(editorNode, inkNode);
        splitModePane.setDividerPositions(0.5);
        centerWorkspace.getChildren().set(1, splitModePane);
        splitModeBtn.setSelected(true);
        inkRibbonBtn.setSelected(true);
        graphRibbonBtn.setSelected(false);
    }

    public void toggleSidebar() {
        setSidebarVisible(!sidebarVisible);
    }

    public void setSidebarVisible(boolean visible) {
        this.sidebarVisible = visible;
        this.focusMode = !sidebarVisible && !inspectorVisible;
        if (filesRibbonBtn != null) {
            filesRibbonBtn.setSelected(visible);
        }
        rebuildSplitPaneItems();
    }

    public void toggleInspector() {
        this.inspectorVisible = !this.inspectorVisible;
        this.focusMode = !sidebarVisible && !inspectorVisible;
        rebuildSplitPaneItems();
    }

    public void cycleTheme() {
        if (onToggleTheme != null) {
            onToggleTheme.run();
            return;
        }
        Scene scene = sceneRoot.getScene();
        if (scene != null) {
            String nextMode = themeManager.cycleTheme(scene);
            settingsManager.setThemeMode(nextMode);
            if (themeStatusLabel != null) {
                themeStatusLabel.setText(nextMode);
            }
            if (onThemeChanged != null) {
                onThemeChanged.run();
            }
            showToast("Theme: " + nextMode);
        }
    }

    public void showToast(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        if (toastTransition != null) {
            toastTransition.stop();
        }
        toastLabel.setText(message);
        toastLabel.setOpacity(0);
        toastLabel.setManaged(true);
        toastLabel.setVisible(true);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(140), toastLabel);
        fadeIn.setToValue(1.0);
        PauseTransition hold = new PauseTransition(Duration.millis(1900));
        FadeTransition fadeOut = new FadeTransition(Duration.millis(260), toastLabel);
        fadeOut.setToValue(0.0);
        fadeOut.setOnFinished(e -> {
            toastLabel.setVisible(false);
            toastLabel.setManaged(false);
        });

        toastTransition = new SequentialTransition(fadeIn, hold, fadeOut);
        toastTransition.play();
    }

    public void mountOverlay(Node overlay) {
        if (overlay != null && !sceneRoot.getChildren().contains(overlay)) {
            sceneRoot.getChildren().add(overlay);
        }
    }

    public void updateBreadcrumb(String noteTitle) {
        if (breadcrumbLabel != null) {
            String safeTitle = (noteTitle == null || noteTitle.isBlank()) ? "No note open" : noteTitle;
            breadcrumbLabel.setText("Workspace  /  " + safeTitle);
        }
    }

    public void updateMetrics(int wordCount, String readingTime) {
        if (wordCountLabel != null) {
            wordCountLabel.setText(wordCount + (wordCount == 1 ? " word" : " words"));
        }
        if (readingTimeLabel != null && readingTime != null) {
            readingTimeLabel.setText(readingTime);
        }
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
        box.getStyleClass().addAll("tf-inspector", "tf-border");
        Label label = new Label(text);
        label.getStyleClass().add("tf-text-secondary");
        box.getChildren().add(label);
        return box;
    }

    public void setFocusMode(boolean enabled) {
        this.focusMode = enabled;
        this.sidebarVisible = !enabled;
        this.inspectorVisible = !enabled;
        if (filesRibbonBtn != null) {
            filesRibbonBtn.setSelected(sidebarVisible);
        }
        rebuildSplitPaneItems();
    }

    public boolean isFocusMode() {
        return focusMode;
    }

    public void setSidebar(Node node) {
        this.sidebarNode = node;
        rebuildSplitPaneItems();
    }

    public void setEditorView(Node node) {
        this.editorNode = node;
        if (!splitMode) {
            editorTab.setContent(node);
        } else {
            splitModePane.getItems().setAll(editorNode, inkNode);
        }
    }

    public void setInkView(Node node) {
        this.inkNode = node;
        if (!splitMode) {
            inkTab.setContent(node);
        } else {
            splitModePane.getItems().setAll(editorNode, inkNode);
        }
    }

    public void setGraphView(Node node) {
        this.graphNode = node;
        graphTab.setContent(node);
    }

    public void setBacklinksView(Node node) {
        this.backlinksNode = node;
        rebuildSplitPaneItems();
    }

    public void setOnNewNote(Runnable onNewNote) {
        this.onNewNote = onNewNote;
    }

    public void setOnSave(Runnable onSave) {
        this.onSave = onSave;
    }

    public void setOnSaveInk(Runnable onSaveInk) {
        this.onSaveInk = onSaveInk;
    }

    public void setOnToggleTheme(Runnable onToggleTheme) {
        this.onToggleTheme = onToggleTheme;
    }

    public void setOnOpenQuickSwitcher(Runnable onOpenQuickSwitcher) {
        this.onQuickSwitcher = onOpenQuickSwitcher;
    }

    public void triggerSaveAll() {
        setSaveStatus("Saving...");
        if (onSave != null) {
            onSave.run();
        }
        if (onSaveInk != null) {
            onSaveInk.run();
        }
        setSaveStatus("Saved");
        showToast("Note & ink saved");
    }

    public void setBreadcrumb(String noteTitle) {
        updateBreadcrumb(noteTitle);
    }

    public void setWordStats(int words, int readMinutes) {
        String readText = readMinutes <= 0 ? "< 1 min" : (readMinutes + " min");
        updateMetrics(words, readText);
    }

    public void setThemeLabel(String themeLabel) {
        if (themeStatusLabel != null && themeLabel != null) {
            themeStatusLabel.setText(themeLabel);
        }
    }

    public void setSaveStatus(String status) {
        if (saveStatusLabel != null && status != null) {
            saveStatusLabel.setText(status);
            boolean unsaved = status.toLowerCase().contains("unsaved") || status.toLowerCase().contains("saving");
            if (unsavedDotLabel != null) {
                unsavedDotLabel.setVisible(unsaved);
                unsavedDotLabel.setManaged(unsaved);
            }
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

    public void setOnQuickSwitcher(Runnable onQuickSwitcher) {
        this.onQuickSwitcher = onQuickSwitcher;
    }

    public void setOnSearchRequested(Runnable onSearchRequested) {
        this.onSearchRequested = onSearchRequested;
    }

    public void setOnSettingsRequested(Runnable onSettingsRequested) {
        this.onSettingsRequested = onSettingsRequested;
    }

    public void setOnThemeChanged(Runnable onThemeChanged) {
        this.onThemeChanged = onThemeChanged;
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

    public StackPane getSceneRoot() {
        return sceneRoot;
    }
}
