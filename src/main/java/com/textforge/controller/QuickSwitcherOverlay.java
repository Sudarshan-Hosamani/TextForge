package com.textforge.controller;

import com.textforge.model.Note;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Floating Obsidian-style Quick Switcher & Command Palette overlay (Ctrl+K / Ctrl+P) (Module M1).
 * Supports fuzzy filtering over workspace commands and notes with full keyboard navigation.
 */
public class QuickSwitcherOverlay {

    public record PaletteItem(String badge, String title, String subtitle, Runnable action) {
    }

    private final StackPane backdrop;
    private final TextField searchField;
    private final ListView<PaletteItem> resultsList;

    private final List<PaletteItem> allItems = new ArrayList<>();

    public QuickSwitcherOverlay() {
        this.backdrop = new StackPane();
        this.backdrop.getStyleClass().add("tf-overlay-backdrop");
        this.backdrop.setVisible(false);
        this.backdrop.setManaged(false);

        VBox card = new VBox();
        card.getStyleClass().add("tf-palette-card");

        this.searchField = new TextField();
        this.searchField.setPromptText("Search notes or run a command...");
        this.searchField.getStyleClass().add("tf-palette-input");

        this.resultsList = new ListView<>();
        this.resultsList.getStyleClass().add("tf-palette-list");
        VBox.setVgrow(this.resultsList, Priority.ALWAYS);
        this.resultsList.setPrefHeight(280);
        this.resultsList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(PaletteItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(item.badge());
                    badge.getStyleClass().addAll("tf-tag-chip", "tf-mono");

                    Label title = new Label(item.title());
                    title.getStyleClass().add("tf-text-primary");

                    Region spacer = new Region();
                    HBox.setHgrow(spacer, Priority.ALWAYS);

                    Label subtitle = new Label(item.subtitle() == null ? "" : item.subtitle());
                    subtitle.getStyleClass().addAll("tf-text-secondary", "tf-mono");

                    HBox row = new HBox(10, badge, title, spacer, subtitle);
                    row.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(row);
                    setText(null);
                }
            }
        });

        Label hint = new Label("Enter to run  ·  ↑↓ to navigate  ·  Esc to close");
        hint.getStyleClass().addAll("tf-text-secondary", "tf-mono");

        card.getChildren().addAll(searchField, resultsList, hint);
        StackPane.setAlignment(card, Pos.TOP_CENTER);
        StackPane.setMargin(card, new javafx.geometry.Insets(72, 24, 24, 24));

        this.backdrop.getChildren().add(card);

        wireEvents();
    }

    private void wireEvents() {
        // Dismiss when clicking the dimmed backdrop outside the palette card.
        backdrop.setOnMouseClicked(event -> {
            if (event.getTarget() == backdrop) {
                hide();
            }
        });

        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        searchField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                hide();
                event.consume();
            } else if (event.getCode() == KeyCode.DOWN) {
                moveSelection(1);
                event.consume();
            } else if (event.getCode() == KeyCode.UP) {
                moveSelection(-1);
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                executeSelected();
                event.consume();
            }
        });

        resultsList.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                hide();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                executeSelected();
                event.consume();
            }
        });

        resultsList.setOnMouseClicked(event -> {
            if (event.getClickCount() >= 1 && resultsList.getSelectionModel().getSelectedItem() != null) {
                executeSelected();
            }
        });
    }

    public Node getView() {
        return backdrop;
    }

    public boolean isVisible() {
        return backdrop.isVisible();
    }

    public void show(List<PaletteItem> commands, List<Note> notes, Consumer<Note> onNoteSelected) {
        allItems.clear();
        if (commands != null) {
            allItems.addAll(commands);
        }
        if (notes != null) {
            for (Note note : notes) {
                if (note == null) {
                    continue;
                }
                String title = (note.getTitle() == null || note.getTitle().isBlank())
                        ? "Untitled Note" : note.getTitle();
                String subtitle = note.isFavorite() ? "Favorite" : "Note";
                allItems.add(new PaletteItem("NOTE", title, subtitle, () -> {
                    if (onNoteSelected != null) {
                        onNoteSelected.accept(note);
                    }
                }));
            }
        }

        searchField.clear();
        applyFilter("");
        backdrop.setManaged(true);
        backdrop.setVisible(true);
        backdrop.toFront();
        Platform.runLater(searchField::requestFocus);
    }

    public void hide() {
        backdrop.setVisible(false);
        backdrop.setManaged(false);
    }

    private void applyFilter(String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<PaletteItem> matched = new ArrayList<>();
        for (PaletteItem item : allItems) {
            if (normalized.isEmpty() || fuzzyMatches(item.title().toLowerCase(Locale.ROOT), normalized)
                    || item.badge().toLowerCase(Locale.ROOT).contains(normalized)) {
                matched.add(item);
            }
        }
        resultsList.getItems().setAll(matched);
        if (!matched.isEmpty()) {
            resultsList.getSelectionModel().select(0);
        }
    }

    private boolean fuzzyMatches(String text, String pattern) {
        int patternIndex = 0;
        for (int i = 0; i < text.length() && patternIndex < pattern.length(); i++) {
            if (text.charAt(i) == pattern.charAt(patternIndex)) {
                patternIndex++;
            }
        }
        return patternIndex == pattern.length();
    }

    private void moveSelection(int delta) {
        int size = resultsList.getItems().size();
        if (size == 0) {
            return;
        }
        int current = resultsList.getSelectionModel().getSelectedIndex();
        int next = Math.max(0, Math.min(size - 1, current + delta));
        resultsList.getSelectionModel().select(next);
        resultsList.scrollTo(next);
    }

    private void executeSelected() {
        PaletteItem selected = resultsList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            hide();
            if (selected.action() != null) {
                selected.action().run();
            }
        }
    }
}
