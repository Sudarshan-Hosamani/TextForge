package com.textforge;

import com.textforge.controller.EditorController;
import com.textforge.controller.GraphController;
import com.textforge.controller.MainShellController;
import com.textforge.controller.SidebarController;
import com.textforge.model.Note;
import com.textforge.persistence.JsonStorageManager;
import com.textforge.persistence.StorageManager;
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
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * JavaFX application entry point for TextForge (Module M1).
 * Initializes persistence, services, controllers, and wires M1-M4 views into the main shell.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        // 1. M1 — Persistence, Settings, Theme & Shell
        StorageManager storageManager = new JsonStorageManager();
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

        // Track active note so Graph/Backlinks & Ink stay in sync
        AtomicReference<Note> activeNoteRef = new AtomicReference<>(null);

        Runnable refreshGraphAndBacklinks = () -> {
            List<Note> allNotes = noteManager.getAllNotes();
            graphView.refresh(activeNoteRef.get(), allNotes);
        };

        // Helper to open a note in Editor + sync Graph/Backlinks + load its Ink doc
        java.util.function.Consumer<Note> openNote = note -> {
            if (note == null) {
                return;
            }
            activeNoteRef.set(note);
            shellController.setHasActiveNote(true);
            editorController.openNote(note);
            inkManager.loadOrCreate(note.getInkDocumentId());
            refreshGraphAndBacklinks.run();
        };

        // 5. Wire sidebar, editor, shell buttons, and graph clicks
        sidebarController.setOnNoteSelected(openNote);

        Runnable createNewNoteAction = () -> {
            Note created = noteManager.createNote("Untitled", null);
            sidebarController.refresh();
            openNote.accept(created);
        };

        Runnable saveAction = () -> {
            editorController.saveCurrentNote();
            inkManager.save();
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
            shellController.setSaveStatus("Saved");
        };

        sidebarController.setOnNewNote(createNewNoteAction);
        shellController.setOnNewNote(createNewNoteAction);
        shellController.setOnNewFolder(sidebarController::triggerNewFolderDialog);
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
                    editorController.openNote(active);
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
            confirm.showAndWait().filter(btn -> btn == ButtonType.OK).ifPresent(btn -> {
                noteManager.deleteNote(active.getId());
            });
        });
        shellController.setOnSave(saveAction);

        editorController.setOnNoteChanged(() -> {
            shellController.setSaveStatus("Saved");
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });

        graphView.setOnNodeClicked(noteId -> {
            Note target = noteManager.openNote(noteId);
            if (target != null) {
                openNote.accept(target);
            }
        });

        // 6. Wire M2 lifecycle callbacks so M4 stays synchronized
        noteManager.setOnNoteSaved(saved -> {
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });
        noteManager.setOnNoteRenamed((oldTitle, newTitle) -> {
            linkService.rewriteLinksOnRename(noteManager.getAllNotes(), oldTitle, newTitle, storageManager);
            editorController.syncTitleFromModel();
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });
        noteManager.setOnNoteDeleted(deleted -> {
            if (activeNoteRef.get() != null && activeNoteRef.get().getId().equals(deleted.getId())) {
                activeNoteRef.set(null);
                shellController.setHasActiveNote(false);
                editorController.clearActiveNote();
            }
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });

        // 7. Plug all views into the MainShellController slots
        shellController.setSidebar(sidebarController.getView());
        shellController.setEditorView(editorController.getEditorView());
        shellController.setInkView(inkCanvasView.getView());
        shellController.setGraphView(graphView.getGraphView());
        shellController.setBacklinksView(graphView.getBacklinksView());

        // Load initial data into UI
        sidebarController.refresh();
        List<Note> initialNotes = noteManager.getAllNotes();
        if (!initialNotes.isEmpty()) {
            openNote.accept(initialNotes.get(0));
        } else {
            refreshGraphAndBacklinks.run();
        }

        // 8. Show window
        Scene scene = new Scene(shellController.getRoot(), 1200, 750);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                saveAction
        );
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN),
                createNewNoteAction
        );
        themeManager.applyTheme(scene, settingsManager.getThemeMode());

        primaryStage.setTitle("TextForge");
        var iconStream = getClass().getResourceAsStream("/images/penguin-logo.png");
        if (iconStream != null) {
            primaryStage.getIcons().add(new Image(iconStream));
        }
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}