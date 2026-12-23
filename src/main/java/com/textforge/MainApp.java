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
import com.textforge.service.NoteManager;
import com.textforge.service.SearchService;
import com.textforge.service.SettingsManager;
import com.textforge.service.TagService;
import com.textforge.service.ThemeManager;
import com.textforge.ui.graph.GraphView;
import com.textforge.ui.ink.InkCanvasView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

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

        sidebarController.setOnNewNote(createNewNoteAction);
        shellController.setOnNewNote(createNewNoteAction);
        shellController.setOnSave(() -> {
            editorController.saveCurrentNote();
            inkManager.save();
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });

        editorController.setOnNoteChanged(() -> {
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
            sidebarController.refresh();
            refreshGraphAndBacklinks.run();
        });
        noteManager.setOnNoteDeleted(deleted -> {
            if (activeNoteRef.get() != null && activeNoteRef.get().getId().equals(deleted.getId())) {
                activeNoteRef.set(null);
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
        themeManager.applyTheme(scene, settingsManager.getThemeMode());

        primaryStage.setTitle("TextForge");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}