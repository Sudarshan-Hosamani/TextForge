package com.textforge.service;

import com.textforge.model.Note;
import com.textforge.persistence.StorageManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class NoteManager {

    private final StorageManager storageManager;

    private Consumer<Note> onNoteSaved;
    private BiConsumer<String, String> onNoteRenamed;
    private Consumer<Note> onNoteDeleted;

    public NoteManager(StorageManager storageManager) {
        this.storageManager = Objects.requireNonNull(storageManager, "storageManager must not be null");
    }

    public void setOnNoteSaved(Consumer<Note> callback) {
        this.onNoteSaved = callback;
    }

    public void setOnNoteRenamed(BiConsumer<String, String> callback) {
        this.onNoteRenamed = callback;
    }

    public void setOnNoteDeleted(Consumer<Note> callback) {
        this.onNoteDeleted = callback;
    }

    public Note createNote(String title, String folderId) {
        LocalDateTime now = LocalDateTime.now();
        String normalizedTitle = (title == null || title.isBlank()) ? "Untitled Note" : title.trim();
        String id = UUID.randomUUID().toString();
        Note note = new Note(
                id,
                normalizedTitle,
                folderId,
                "",
                null,
                new ArrayList<>(),
                false,
                now,
                now
        );
        storageManager.saveNote(note);
        if (onNoteSaved != null) {
            onNoteSaved.accept(note);
        }
        return note;
    }

    public Note openNote(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return storageManager.loadNote(id).orElse(null);
    }

    public void saveNote(Note note) {
        Objects.requireNonNull(note, "note must not be null");
        if (note.getTags() == null) {
            note.setTags(new ArrayList<>());
        }
        note.setUpdatedAt(LocalDateTime.now());
        storageManager.saveNote(note);
        if (onNoteSaved != null) {
            onNoteSaved.accept(note);
        }
    }

    public void renameNote(Note note, String newTitle) {
        Objects.requireNonNull(note, "note must not be null");
        String oldTitle = note.getTitle() != null ? note.getTitle() : "";
        String resolvedTitle = (newTitle == null || newTitle.isBlank()) ? "Untitled Note" : newTitle.trim();
        if (oldTitle.equals(resolvedTitle)) {
            return;
        }
        note.setTitle(resolvedTitle);
        note.setUpdatedAt(LocalDateTime.now());
        storageManager.saveNote(note);
        if (onNoteRenamed != null) {
            onNoteRenamed.accept(oldTitle, resolvedTitle);
        }
        if (onNoteSaved != null) {
            onNoteSaved.accept(note);
        }
    }

    public void deleteNote(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        Note existing = storageManager.loadNote(id).orElse(null);
        storageManager.deleteNote(id);
        if (existing != null && onNoteDeleted != null) {
            onNoteDeleted.accept(existing);
        }
    }

    public void toggleFavorite(Note note) {
        Objects.requireNonNull(note, "note must not be null");
        note.setFavorite(!note.isFavorite());
        note.setUpdatedAt(LocalDateTime.now());
        storageManager.saveNote(note);
        if (onNoteSaved != null) {
            onNoteSaved.accept(note);
        }
    }

    public List<Note> getAllNotes() {
        List<Note> loaded = storageManager.loadAllNotes();
        return loaded != null ? new ArrayList<>(loaded) : new ArrayList<>();
    }
}
