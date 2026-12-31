package com.textforge.service;

import com.textforge.model.Note;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Lightweight in-memory publish/subscribe event bus for keeping UI panels reactive and synchronized (Module M1).
 * Supports note saved, renamed, deleted, selected, and theme changed events.
 */
public class AppEventBus {
    private final List<Consumer<Note>> noteSavedListeners = new CopyOnWriteArrayList<>();
    private final List<BiConsumer<String, String>> noteRenamedListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<Note>> noteDeletedListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<Note>> noteSelectedListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> themeChangedListeners = new CopyOnWriteArrayList<>();

    public void onNoteSaved(Consumer<Note> listener) {
        if (listener != null) {
            noteSavedListeners.add(listener);
        }
    }

    public void publishNoteSaved(Note note) {
        for (Consumer<Note> listener : noteSavedListeners) {
            listener.accept(note);
        }
    }

    public void onNoteRenamed(BiConsumer<String, String> listener) {
        if (listener != null) {
            noteRenamedListeners.add(listener);
        }
    }

    public void publishNoteRenamed(String oldTitle, String newTitle) {
        for (BiConsumer<String, String> listener : noteRenamedListeners) {
            listener.accept(oldTitle, newTitle);
        }
    }

    public void onNoteDeleted(Consumer<Note> listener) {
        if (listener != null) {
            noteDeletedListeners.add(listener);
        }
    }

    public void publishNoteDeleted(Note note) {
        for (Consumer<Note> listener : noteDeletedListeners) {
            listener.accept(note);
        }
    }

    public void onNoteSelected(Consumer<Note> listener) {
        if (listener != null) {
            noteSelectedListeners.add(listener);
        }
    }

    public void publishNoteSelected(Note note) {
        for (Consumer<Note> listener : noteSelectedListeners) {
            listener.accept(note);
        }
    }

    public void onThemeChanged(Consumer<String> listener) {
        if (listener != null) {
            themeChangedListeners.add(listener);
        }
    }

    public void publishThemeChanged(String themeMode) {
        for (Consumer<String> listener : themeChangedListeners) {
            listener.accept(themeMode);
        }
    }
}
