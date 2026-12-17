package com.textforge.ui.editor;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class EditorView {

    private final BorderPane root;
    private final TextField titleField;
    private final Button favoriteButton;
    private final Button undoButton;
    private final Button redoButton;
    private final Button saveButton;
    private final TextArea contentArea;
    private final TextField tagInputField;
    private final Button addTagButton;
    private final FlowPane tagChipsPane;
    private final Label wordCountLabel;
    private final Label charCountLabel;
    private final Label readingTimeLabel;
    private final Label statusLabel;

    public EditorView() {
        this.root = new BorderPane();
        this.root.getStyleClass().addAll("tf-editor", "tf-surface");

        this.titleField = new TextField();
        this.titleField.setPromptText("Note title...");
        this.titleField.getStyleClass().addAll("tf-surface", "tf-text-primary", "tf-border");
        HBox.setHgrow(this.titleField, Priority.ALWAYS);

        this.favoriteButton = new Button("Favorite");
        this.favoriteButton.getStyleClass().add("tf-button");

        this.undoButton = new Button("Undo");
        this.undoButton.getStyleClass().add("tf-button");

        this.redoButton = new Button("Redo");
        this.redoButton.getStyleClass().add("tf-button");

        this.saveButton = new Button("Save");
        this.saveButton.getStyleClass().addAll("tf-button", "tf-accent");

        HBox topBar = new HBox(8, titleField, favoriteButton, undoButton, redoButton, saveButton);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(10, 14, 10, 14));
        topBar.getStyleClass().addAll("tf-surface", "tf-border");

        this.contentArea = new TextArea();
        this.contentArea.setPromptText("Start writing... Use [[Note Name]] to link notes.");
        this.contentArea.setWrapText(true);
        this.contentArea.getStyleClass().addAll("tf-editor", "tf-text-primary");
        VBox.setVgrow(this.contentArea, Priority.ALWAYS);

        this.tagInputField = new TextField();
        this.tagInputField.setPromptText("Add tag...");
        this.tagInputField.setPrefWidth(150);
        this.tagInputField.getStyleClass().addAll("tf-surface", "tf-text-primary", "tf-border");

        this.addTagButton = new Button("Add Tag");
        this.addTagButton.getStyleClass().add("tf-button");

        this.tagChipsPane = new FlowPane(6, 6);
        this.tagChipsPane.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(this.tagChipsPane, Priority.ALWAYS);

        HBox tagBar = new HBox(8, tagInputField, addTagButton, tagChipsPane);
        tagBar.setAlignment(Pos.CENTER_LEFT);
        tagBar.setPadding(new Insets(8, 14, 8, 14));
        tagBar.getStyleClass().addAll("tf-surface", "tf-border");

        this.wordCountLabel = new Label("0 words");
        this.wordCountLabel.getStyleClass().add("tf-text-secondary");

        this.charCountLabel = new Label("0 chars");
        this.charCountLabel.getStyleClass().add("tf-text-secondary");

        this.readingTimeLabel = new Label("0 min read");
        this.readingTimeLabel.getStyleClass().add("tf-text-secondary");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        this.statusLabel = new Label("No note open");
        this.statusLabel.getStyleClass().add("tf-text-secondary");

        HBox metricsBar = new HBox(
                10,
                wordCountLabel,
                new Separator(),
                charCountLabel,
                new Separator(),
                readingTimeLabel,
                spacer,
                statusLabel
        );
        metricsBar.setAlignment(Pos.CENTER_LEFT);
        metricsBar.setPadding(new Insets(6, 14, 8, 14));
        metricsBar.getStyleClass().addAll("tf-surface", "tf-border");

        VBox bottomSection = new VBox(tagBar, metricsBar);

        this.root.setTop(topBar);
        this.root.setCenter(contentArea);
        this.root.setBottom(bottomSection);
    }

    public Node getView() {
        return root;
    }

    public TextField getTitleField() {
        return titleField;
    }

    public Button getFavoriteButton() {
        return favoriteButton;
    }

    public Button getUndoButton() {
        return undoButton;
    }

    public Button getRedoButton() {
        return redoButton;
    }

    public Button getSaveButton() {
        return saveButton;
    }

    public TextArea getContentArea() {
        return contentArea;
    }

    public TextField getTagInputField() {
        return tagInputField;
    }

    public Button getAddTagButton() {
        return addTagButton;
    }

    public FlowPane getTagChipsPane() {
        return tagChipsPane;
    }

    public Label getWordCountLabel() {
        return wordCountLabel;
    }

    public Label getCharCountLabel() {
        return charCountLabel;
    }

    public Label getReadingTimeLabel() {
        return readingTimeLabel;
    }

    public Label getStatusLabel() {
        return statusLabel;
    }
}