package com.textforge.controller;

import com.textforge.model.Note;
import com.textforge.service.NoteManager;
import com.textforge.service.TagService;
import com.textforge.ui.editor.EditorView;
import java.util.List;
import java.util.Objects;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.util.Duration;

/**
 * Controls the typed note editor, tag chips, live word/reading-time metrics, and 3-second autosave (Module M2).
 */
public class EditorController {

    private static final double WORDS_PER_MINUTE = 200.0;

    private final NoteManager noteManager;
    private final TagService tagService;
    private final EditorView editorView;
    private final Timeline autosaveTimeline;

    private Note activeNote;
    private boolean syncingUi;
    private Runnable onNoteChanged;

    public EditorController(NoteManager noteManager, TagService tagService) {
        this(noteManager, tagService, new EditorView());
    }

    public EditorController(NoteManager noteManager, TagService tagService, EditorView editorView) {
        this.noteManager = Objects.requireNonNull(noteManager, "noteManager must not be null");
        this.tagService = Objects.requireNonNull(tagService, "tagService must not be null");
        this.editorView = Objects.requireNonNull(editorView, "editorView must not be null");

        this.autosaveTimeline = new Timeline(new KeyFrame(Duration.seconds(3), event -> saveCurrentNote()));
        this.autosaveTimeline.setCycleCount(1);

        wireEvents();
        openNote(null);
    }

    public void setOnNoteChanged(Runnable onNoteChanged) {
        this.onNoteChanged = onNoteChanged;
    }

    public Node getEditorView() {
        return editorView.getView();
    }

    public Note getActiveNote() {
        return activeNote;
    }

    public void clearActiveNote() {
        autosaveTimeline.stop();
        this.activeNote = null;
        openNote(null);
    }

    public void syncTitleFromModel() {
        if (activeNote == null) {
            return;
        }
        syncingUi = true;
        try {
            editorView.getTitleField().setText(activeNote.getTitle() != null ? activeNote.getTitle() : "");
        } finally {
            syncingUi = false;
        }
    }

    public void openNote(Note note) {
        if (this.activeNote != null && !syncingUi) {
            saveCurrentNote();
        }
        autosaveTimeline.stop();
        this.activeNote = note;

        syncingUi = true;
        try {
            if (note == null) {
                editorView.getTitleField().setText("");
                editorView.getTitleField().setDisable(true);
                editorView.getContentArea().setText("");
                editorView.getContentArea().setDisable(true);
                editorView.getTagInputField().setDisable(true);
                editorView.getAddTagButton().setDisable(true);
                editorView.getSaveButton().setDisable(true);
                editorView.getFavoriteButton().setDisable(true);
                editorView.getFavoriteButton().setText("Favorite");
                editorView.getTagChipsPane().getChildren().clear();
                updateMetrics("");
                editorView.getStatusLabel().setText("No note open");
                return;
            }

            editorView.getTitleField().setDisable(false);
            editorView.getContentArea().setDisable(false);
            editorView.getTagInputField().setDisable(false);
            editorView.getAddTagButton().setDisable(false);
            editorView.getSaveButton().setDisable(false);
            editorView.getFavoriteButton().setDisable(false);

            editorView.getTitleField().setText(note.getTitle() != null ? note.getTitle() : "");
            String body = note.getTypedContent() != null ? note.getTypedContent() : "";
            editorView.getContentArea().setText(body);
            syncFavoriteButton(note.isFavorite());
            refreshTagChips();
            updateMetrics(body);
            editorView.getStatusLabel().setText("Opened: " + (note.getTitle() != null ? note.getTitle() : "Untitled"));
        } finally {
            syncingUi = false;
        }
    }

    public void saveCurrentNote() {
        autosaveTimeline.stop();
        if (activeNote == null) {
            return;
        }

        String enteredTitle = editorView.getTitleField().getText();
        String currentTitle = activeNote.getTitle() != null ? activeNote.getTitle() : "";
        String normalizedTitle = (enteredTitle == null || enteredTitle.isBlank()) ? "Untitled Note" : enteredTitle.trim();

        activeNote.setTypedContent(editorView.getContentArea().getText() != null ? editorView.getContentArea().getText() : "");

        if (!currentTitle.equals(normalizedTitle)) {
            noteManager.renameNote(activeNote, normalizedTitle);
            syncingUi = true;
            try {
                editorView.getTitleField().setText(activeNote.getTitle());
            } finally {
                syncingUi = false;
            }
        } else {
            noteManager.saveNote(activeNote);
        }

        editorView.getStatusLabel().setText("Saved");
        if (onNoteChanged != null) {
            onNoteChanged.run();
        }
    }

    private void wireEvents() {
        editorView.getTitleField().setOnAction(e -> {
            if (!syncingUi && activeNote != null) {
                saveCurrentNote();
            }
        });

        editorView.getTitleField().focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
            if (!syncingUi && activeNote != null && Boolean.TRUE.equals(wasFocused) && Boolean.FALSE.equals(isNowFocused)) {
                saveCurrentNote();
            }
        });

        editorView.getContentArea().textProperty().addListener((obs, oldText, newText) -> {
            String safeText = newText != null ? newText : "";
            updateMetrics(safeText);
            if (syncingUi || activeNote == null) {
                return;
            }
            activeNote.setTypedContent(safeText);
            editorView.getStatusLabel().setText("Editing (autosave in 3s)...");
            autosaveTimeline.playFromStart();
        });

        editorView.getUndoButton().setOnAction(e -> {
            if (editorView.getContentArea().isUndoable()) {
                editorView.getContentArea().undo();
            }
        });

        editorView.getRedoButton().setOnAction(e -> {
            if (editorView.getContentArea().isRedoable()) {
                editorView.getContentArea().redo();
            }
        });

        editorView.getSaveButton().setOnAction(e -> saveCurrentNote());

        editorView.getFavoriteButton().setOnAction(e -> {
            if (activeNote == null) {
                return;
            }
            noteManager.toggleFavorite(activeNote);
            syncFavoriteButton(activeNote.isFavorite());
            if (onNoteChanged != null) {
                onNoteChanged.run();
            }
        });

        Runnable addTagAction = () -> {
            if (activeNote == null) {
                return;
            }
            String rawTag = editorView.getTagInputField().getText();
            if (tagService.addTag(activeNote, rawTag)) {
                editorView.getTagInputField().clear();
                refreshTagChips();
                noteManager.saveNote(activeNote);
                if (onNoteChanged != null) {
                    onNoteChanged.run();
                }
            }
        };

        editorView.getAddTagButton().setOnAction(e -> addTagAction.run());
        editorView.getTagInputField().setOnAction(e -> addTagAction.run());
    }

    private void syncFavoriteButton(boolean favorite) {
        editorView.getFavoriteButton().setText(favorite ? "Favorited" : "Favorite");
        editorView.getFavoriteButton().getStyleClass().remove("tf-accent");
        if (favorite) {
            editorView.getFavoriteButton().getStyleClass().add("tf-accent");
        }
    }

    private void refreshTagChips() {
        editorView.getTagChipsPane().getChildren().clear();
        if (activeNote == null || activeNote.getTags() == null) {
            return;
        }
        List<String> tags = activeNote.getTags();
        for (String tag : tags) {
            Button chip = new Button("#" + tag + " x");
            chip.getStyleClass().addAll("tf-button", "tf-text-primary");
            chip.setOnAction(e -> {
                if (activeNote != null && tagService.removeTag(activeNote, tag)) {
                    refreshTagChips();
                    noteManager.saveNote(activeNote);
                    if (onNoteChanged != null) {
                        onNoteChanged.run();
                    }
                }
            });
            editorView.getTagChipsPane().getChildren().add(chip);
        }
    }

    private void updateMetrics(String text) {
        String safe = text != null ? text : "";
        int charCount = safe.length();
        String trimmed = safe.trim();
        int wordCount = trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
        int minutes = wordCount == 0 ? 0 : Math.max(1, (int) Math.ceil(wordCount / WORDS_PER_MINUTE));

        Label wordLabel = editorView.getWordCountLabel();
        Label charLabel = editorView.getCharCountLabel();
        Label readLabel = editorView.getReadingTimeLabel();

        wordLabel.setText(wordCount + (wordCount == 1 ? " word" : " words"));
        charLabel.setText(charCount + (charCount == 1 ? " char" : " chars"));
        readLabel.setText(minutes + " min read");
    }
}