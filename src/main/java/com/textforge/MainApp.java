package com.textforge;

import com.textforge.controller.EditorController;
import com.textforge.controller.GraphController;
import com.textforge.controller.MainShellController;
import com.textforge.controller.QuickSwitcherOverlay;
import com.textforge.controller.QuickSwitcherOverlay.PaletteItem;
import com.textforge.controller.SidebarController;
import com.textforge.model.Note;
import com.textforge.persistence.JsonStorageManager;
import com.textforge.service.AppEventBus;
import com.textforge.service.FolderManager;
import com.textforge.service.InkManager;
import com.textforge.service.LinkService;
import com.textforge.service.NoteManager;
import com.textforge.service.SearchService;
import com.textforge.service.SettingsManager;
import com.textforge.service.TagService;
import com.textforge.service.ThemeManager;
import com.textforge.ui.graph.GraphView;
import com.textforge.ui.ink.InkCanvasView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.stage.Stage;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * JavaFX application entry point for TextForge (Module M1).
 * Initializes async JSON persistence, event bus, Quick Switcher overlay,
 * 5-zone shell, and wires M1-M4 views together.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        // 1. M1 — Async JSON Persistence, Event Bus, Settings, Theme & 5-Zone Shell
        JsonStorageManager storageManager = new JsonStorageManager();
        AppEventBus eventBus = new AppEventBus();
        SettingsManager settingsManager = new SettingsManager(storageManager);
        ThemeManager themeManager = new ThemeManager();
        MainShellController shellController = new MainShellController(settingsManager, themeManager);

        // 2. M2 — Notes, Folders, Tags, Search, Sidebar & Editor
        NoteManager noteManager = new NoteManager(storageManager);
        FolderManager folderManager = new FolderManager(storageManager);
        TagService tagService = new TagService();
        SearchService searchService = new SearchService();

        SidebarController sidebarController = new SidebarController(
                noteManager, folderManager, tagService, searchService
        );
        EditorController editorController = new EditorController(noteManager, tagService);

        // 3. M3 — Digital Ink Canvas
        InkManager inkManager = new InkManager(storageManager);
        InkCanvasView inkCanvasView = new InkCanvasView(inkManager);

        // 4. M4 — Knowledge Graph & Backlinks
        LinkService linkService = new LinkService(storageManager);
        GraphController graphController = new GraphController(storageManager);
        GraphView graphView = new GraphView(graphController);

        // Track active note so Graph/Backlinks, Ink, and Status Bar stay synchronized
        AtomicReference<Note> activeNoteRef = new AtomicReference<>(null);

        Runnable updateStatusMetrics = () -> {
            Note active = activeNoteRef.get();
            if (active == null) {
                shellController.updateBreadcrumb(null);
                shellController.updateMetrics(0, "< 1 min");
                return;
            }
            shellController.updateBreadcrumb(active.getTitle());
            String content = active.getTypedContent() == null ? "" : active.getTypedContent().trim();
            int words = content.isEmpty() ? 0 : content.split("\\s+").length;
            String readTime = words < 200 ? "< 1 min" : ((int) Math.ceil(words / 200.0)) + " min";
            shellController.updateMetrics(words, readTime);
        };

        Runnable refreshGraphAndBacklinks = () -> {
            List<Note> allNotes = noteManager.getAllNotes();
            graphView.refresh(activeNoteRef.get(), allNotes);
        };

        // 5. Subscribe UI sync handlers to the AppEventBus
        eventBus.onNoteSaved(saved -> {
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
        });
        eventBus.onNoteRenamed((oldTitle, newTitle) -> {
            linkService.rewriteLinksOnRename(noteManager.getAllNotes(), oldTitle, newTitle, storageManager);
            editorController.syncTitleFromModel();
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
        });
        eventBus.onNoteDeleted(deleted -> {
            if (activeNoteRef.get() != null && activeNoteRef.get().getId().equals(deleted.getId())) {
                activeNoteRef.set(null);
                shellController.setHasActiveNote(false);
                editorController.clearActiveNote();
            }
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
            shellController.showToast("Note deleted");
        });
        eventBus.onNoteSelected(note -> {
            if (note == null) {
                return;
            }
            activeNoteRef.set(note);
            shellController.setHasActiveNote(true);
            editorController.openNote(note);
            if (note.getInkDocumentId() == null || note.getInkDocumentId().isBlank()) {
                note.setInkDocumentId(java.util.UUID.randomUUID().toString());
                storageManager.saveNote(note);
            }
            inkCanvasView.getController().loadOrCreateDocument(note.getInkDocumentId());
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
        });
        eventBus.onThemeChanged(mode -> shellController.showToast("Theme switched to " + mode));

        // 6. Wire actions & lifecycle callbacks through the event bus
        sidebarController.setOnNoteSelected(eventBus::publishNoteSelected);

        Runnable createNewNoteAction = () -> {
            Note created = noteManager.createNote("Untitled", null);
            sidebarController.refresh();
            eventBus.publishNoteSelected(created);
            shellController.openWriteMode();
            shellController.showToast("New note created");
        };

        Runnable saveAction = shellController::triggerSaveAll;

        sidebarController.setOnNewNote(createNewNoteAction);
        shellController.setOnNewNote(createNewNoteAction);
        shellController.setOnNewFolder(sidebarController::triggerNewFolderDialog);
        shellController.setOnSave(() -> {
            editorController.saveCurrentNote();
            updateStatusMetrics.run();
        });
        shellController.setOnSaveInk(() -> {
            Note active = activeNoteRef.get();
            if (active != null && (active.getInkDocumentId() == null || active.getInkDocumentId().isBlank())) {
                active.setInkDocumentId(java.util.UUID.randomUUID().toString());
                storageManager.saveNote(active);
            }
            inkCanvasView.getController().save();
        });
        shellController.setOnThemeChanged(() -> eventBus.publishThemeChanged(settingsManager.getThemeMode()));

        shellController.setOnRenameNote(() -> {
            Note active = activeNoteRef.get();
            if (active == null) {
                return;
            }
            String currentTitle = active.getTitle() == null ? "" : active.getTitle();
            TextInputDialog dialog = new TextInputDialog(currentTitle);
            dialog.setTitle("Rename Note");
            dialog.setHeaderText("Rename current note");
            dialog.setContentText("New title:");
            dialog.showAndWait().ifPresent(newTitle -> {
                String trimmed = newTitle.trim();
                if (!trimmed.isEmpty() && !trimmed.equals(currentTitle)) {
                    noteManager.renameNote(active, trimmed);
                    shellController.showToast("Renamed to " + trimmed);
                }
            });
        });

        shellController.setOnDeleteNote(() -> {
            Note active = activeNoteRef.get();
            if (active == null) {
                return;
            }
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete Note");
            confirm.setHeaderText("Delete \"" + (active.getTitle() == null ? "Untitled Note" : active.getTitle()) + "\"?");
            confirm.setContentText("This will permanently delete the note from disk.");
            confirm.showAndWait().filter(btn -> btn == ButtonType.OK).ifPresent(btn ->
                    noteManager.deleteNote(active.getId())
            );
        });

        editorController.setOnNoteChanged(() -> {
            shellController.setSaveStatus("Saved");
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
        });

        graphView.setOnNodeClicked(noteId -> {
            Note target = noteManager.openNote(noteId);
            if (target != null) {
                eventBus.publishNoteSelected(target);
                shellController.openWriteMode();
            }
        });

        noteManager.setOnNoteSaved(eventBus::publishNoteSaved);
        noteManager.setOnNoteRenamed(eventBus::publishNoteRenamed);
        noteManager.setOnNoteDeleted(eventBus::publishNoteDeleted);

        // 7. Quick Switcher / Command Palette overlay (Ctrl+K / Ctrl+P)
        QuickSwitcherOverlay quickSwitcher = new QuickSwitcherOverlay();
        Runnable openQuickSwitcher = () -> {
            if (quickSwitcher.isVisible()) {
                quickSwitcher.hide();
                return;
            }
            List<PaletteItem> commands = List.of(
                    new PaletteItem("CMD", "New Note", "Ctrl+N", createNewNoteAction),
                    new PaletteItem("CMD", "Save Note", "Ctrl+S", saveAction),
                    new PaletteItem("CMD", "Toggle Dark Mode", "Theme", shellController::cycleTheme),
                    new PaletteItem("CMD", "Toggle Sidebar", "Ctrl+\\", shellController::toggleSidebar),
                    new PaletteItem("CMD", "Open Graph", "View", shellController::openGraphMode),
                    new PaletteItem("CMD", "Open Ink Mode", "View", shellController::openInkMode),
                    new PaletteItem("CMD", "Open Split View", "View", shellController::openSplitMode)
            );
            quickSwitcher.show(commands, noteManager.getAllNotes(), note -> {
                eventBus.publishNoteSelected(note);
                shellController.openWriteMode();
            });
        };
        shellController.setOnQuickSwitcher(openQuickSwitcher);
        shellController.mountOverlay(quickSwitcher.getView());

        // 8. Plug all views into the 5-zone MainShellController slots
        shellController.setSidebar(sidebarController.getView());
        shellController.setEditorView(editorController.getEditorView());
        shellController.setInkView(inkCanvasView.getView());
        shellController.setGraphView(graphView.getGraphView());
        shellController.setBacklinksView(graphView.getBacklinksView());

        // Load initial data into UI
        sidebarController.refresh();
        List<Note> initialNotes = noteManager.getAllNotes();
        if (!initialNotes.isEmpty()) {
            eventBus.publishNoteSelected(initialNotes.get(0));
        } else {
            refreshGraphAndBacklinks.run();
            updateStatusMetrics.run();
        }

        // 9. Configure Scene, keyboard shortcuts, and graceful shutdown
        Scene scene = new Scene(shellController.getSceneRoot(), 1280, 780);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                saveAction
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN),
                createNewNoteAction
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN),
                openQuickSwitcher
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.P, KeyCombination.SHORTCUT_DOWN),
                openQuickSwitcher
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.BACK_SLASH, KeyCombination.SHORTCUT_DOWN),
                shellController::toggleSidebar
        );

        themeManager.applyTheme(scene, settingsManager.getThemeMode());

        primaryStage.setTitle("TextForge");
        var iconStream = getClass().getResourceAsStream("/images/penguin-logo.png");
        if (iconStream != null) {
            primaryStage.getIcons().add(new Image(iconStream));
        }
        primaryStage.setOnCloseRequest(event -> storageManager.shutdown());
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
