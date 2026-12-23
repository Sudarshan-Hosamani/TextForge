package com.textforge.controller;

import com.textforge.model.Folder;
import com.textforge.model.Note;
import com.textforge.service.FolderManager;
import com.textforge.service.NoteManager;
import com.textforge.service.SearchService;
import com.textforge.service.TagService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Controls the left sidebar: search, favorites, folder tree, tag filter chips, and note list with context menus (Module M2).
 */
public class SidebarController {

    private static final String ALL_NOTES_FOLDER_ID = "__ALL_NOTES__";
    private static final String UNFILED_FOLDER_ID = "__UNFILED__";

    private final NoteManager noteManager;
    private final FolderManager folderManager;
    private final TagService tagService;
    private final SearchService searchService;

    private final VBox root;
    private final TextField searchField;
    private final Button newFolderButton;
    private final Button newNoteButton;
    private final VBox favoritesListBox;
    private final TreeView<FolderEntry> folderTreeView;
    private final FlowPane tagChipsPane;
    private final ListView<Note> notesListView;

    private Consumer<Note> onNoteSelected;
    private Runnable onNewNote;
    private String selectedFolderId = ALL_NOTES_FOLDER_ID;
    private String selectedTag;

    public SidebarController(
            NoteManager noteManager,
            FolderManager folderManager,
            TagService tagService,
            SearchService searchService
    ) {
        this.noteManager = Objects.requireNonNull(noteManager, "noteManager must not be null");
        this.folderManager = Objects.requireNonNull(folderManager, "folderManager must not be null");
        this.tagService = Objects.requireNonNull(tagService, "tagService must not be null");
        this.searchService = Objects.requireNonNull(searchService, "searchService must not be null");

        this.root = new VBox(10);
        this.root.setPadding(new Insets(10));
        this.root.setPrefWidth(270);
        this.root.getStyleClass().addAll("tf-sidebar", "tf-surface", "tf-border");

        this.searchField = new TextField();
        this.searchField.setPromptText("Search notes...");
        this.searchField.getStyleClass().addAll("tf-surface", "tf-text-primary", "tf-border");

        this.newFolderButton = new Button("+ Folder");
        this.newFolderButton.getStyleClass().add("tf-button");
        HBox.setHgrow(this.newFolderButton, Priority.ALWAYS);
        this.newFolderButton.setMaxWidth(Double.MAX_VALUE);

        this.newNoteButton = new Button("+ Note");
        this.newNoteButton.getStyleClass().addAll("tf-button", "tf-accent");
        HBox.setHgrow(this.newNoteButton, Priority.ALWAYS);
        this.newNoteButton.setMaxWidth(Double.MAX_VALUE);

        HBox actionRow = new HBox(8, newFolderButton, newNoteButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        Label favHeading = new Label("Favorites");
        favHeading.getStyleClass().add("tf-text-secondary");

        this.favoritesListBox = new VBox(4);
        this.favoritesListBox.getStyleClass().add("tf-sidebar");

        Label foldersHeading = new Label("Folders");
        foldersHeading.getStyleClass().add("tf-text-secondary");

        this.folderTreeView = new TreeView<>();
        this.folderTreeView.setPrefHeight(140);
        this.folderTreeView.setShowRoot(true);
        this.folderTreeView.getStyleClass().addAll("tf-sidebar", "tf-surface", "tf-border");
        this.folderTreeView.setCellFactory(tv -> new TreeCell<>() {
            @Override
            protected void updateItem(FolderEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setContextMenu(null);
                } else {
                    setText(item.toString());
                    if (!ALL_NOTES_FOLDER_ID.equals(item.id()) && !UNFILED_FOLDER_ID.equals(item.id())) {
                        setContextMenu(buildFolderContextMenu(item));
                    } else {
                        setContextMenu(null);
                    }
                }
            }
        });

        Label tagsHeading = new Label("Tags");
        tagsHeading.getStyleClass().add("tf-text-secondary");

        this.tagChipsPane = new FlowPane(6, 6);
        this.tagChipsPane.getStyleClass().add("tf-sidebar");

        ScrollPane tagScrollPane = new ScrollPane(tagChipsPane);
        tagScrollPane.setFitToWidth(true);
        tagScrollPane.setPrefHeight(72);
        tagScrollPane.getStyleClass().addAll("tf-surface", "tf-border");

        Label notesHeading = new Label("Notes");
        notesHeading.getStyleClass().add("tf-text-secondary");

        this.notesListView = new ListView<>();
        this.notesListView.getStyleClass().addAll("tf-sidebar", "tf-surface", "tf-border");
        VBox.setVgrow(this.notesListView, Priority.ALWAYS);
        this.notesListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Note item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("tf-text-primary", "tf-text-secondary");
                if (empty || item == null) {
                    setText(null);
                    setContextMenu(null);
                } else {
                    String prefix = item.isFavorite() ? "* " : "";
                    String title = (item.getTitle() == null || item.getTitle().isBlank()) ? "Untitled Note" : item.getTitle();
                    setText(prefix + title);
                    getStyleClass().add("tf-text-primary");
                    setContextMenu(buildNoteContextMenu(item));
                }
            }
        });

        this.root.getChildren().addAll(
                searchField,
                actionRow,
                favHeading,
                favoritesListBox,
                foldersHeading,
                folderTreeView,
                tagsHeading,
                tagScrollPane,
                notesHeading,
                notesListView
        );

        wireEvents();
        refresh();
    }

    public Node getView() {
        return root;
    }

    public void setOnNoteSelected(Consumer<Note> listener) {
        this.onNoteSelected = listener;
    }

    public void setOnNewNote(Runnable listener) {
        this.onNewNote = listener;
    }

    public String getSelectedFolderId() {
        return ALL_NOTES_FOLDER_ID.equals(selectedFolderId) ? null : selectedFolderId;
    }

    public void refresh() {
        List<Note> allNotes = noteManager.getAllNotes();
        List<Folder> allFolders = folderManager.getAllFolders();
        List<String> allTags = tagService.getAllTags(allNotes);

        rebuildFavorites(allNotes);
        rebuildFolderTree(allFolders, allNotes);
        rebuildTagChips(allTags);
        rebuildNotesList(allNotes);
    }

    private void wireEvents() {
        searchField.textProperty().addListener((obs, oldVal, newVal) -> rebuildNotesList(noteManager.getAllNotes()));

        newFolderButton.setOnAction(e -> triggerNewFolderDialog());

        newNoteButton.setOnAction(e -> {
            if (onNewNote != null) {
                onNewNote.run();
            } else {
                String targetFolder = ALL_NOTES_FOLDER_ID.equals(selectedFolderId) ? null : selectedFolderId;
                Note created = noteManager.createNote("Untitled Note", targetFolder);
                refresh();
                if (onNoteSelected != null) {
                    onNoteSelected.accept(created);
                }
            }
        });

        folderTreeView.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            if (newItem != null && newItem.getValue() != null) {
                selectedFolderId = newItem.getValue().id();
                rebuildNotesList(noteManager.getAllNotes());
            }
        });

        notesListView.getSelectionModel().selectedItemProperty().addListener((obs, oldNote, selected) -> {
            if (selected != null && onNoteSelected != null) {
                onNoteSelected.accept(selected);
            }
        });
    }

    private void rebuildFavorites(List<Note> allNotes) {
        favoritesListBox.getChildren().clear();
        List<Note> favorites = new ArrayList<>();
        for (Note note : allNotes) {
            if (note != null && note.isFavorite()) {
                favorites.add(note);
            }
        }
        if (favorites.isEmpty()) {
            Label empty = new Label("No favorites");
            empty.getStyleClass().add("tf-text-secondary");
            favoritesListBox.getChildren().add(empty);
            return;
        }
        for (Note fav : favorites) {
            String title = (fav.getTitle() == null || fav.getTitle().isBlank()) ? "Untitled Note" : fav.getTitle();
            Button btn = new Button(title);
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setAlignment(Pos.CENTER_LEFT);
            btn.getStyleClass().addAll("tf-button", "tf-text-primary");
            btn.setOnAction(e -> {
                if (onNoteSelected != null) {
                    onNoteSelected.accept(fav);
                }
            });
            favoritesListBox.getChildren().add(btn);
        }
    }

    private void rebuildFolderTree(List<Folder> allFolders, List<Note> allNotes) {
        TreeItem<FolderEntry> rootItem = new TreeItem<>(
                new FolderEntry(ALL_NOTES_FOLDER_ID, "All Notes (" + allNotes.size() + ")")
        );
        rootItem.setExpanded(true);

        long unfiledCount = allNotes.stream()
                .filter(n -> n != null && (n.getFolderId() == null || n.getFolderId().isBlank()))
                .count();
        rootItem.getChildren().add(new TreeItem<>(
                new FolderEntry(UNFILED_FOLDER_ID, "Unfiled (" + unfiledCount + ")")
        ));

        addFolderChildren(rootItem, null, allFolders, allNotes);
        folderTreeView.setRoot(rootItem);
    }

    private void addFolderChildren(
            TreeItem<FolderEntry> parentNode,
            String parentId,
            List<Folder> allFolders,
            List<Note> allNotes
    ) {
        for (Folder folder : allFolders) {
            if (folder != null && Objects.equals(parentId, folder.getParentFolderId())) {
                String baseName = (folder.getName() == null || folder.getName().isBlank())
                        ? "Untitled Folder" : folder.getName();
                long count = allNotes.stream()
                        .filter(n -> n != null && Objects.equals(folder.getId(), n.getFolderId()))
                        .count();
                TreeItem<FolderEntry> child = new TreeItem<>(
                        new FolderEntry(folder.getId(), baseName + " (" + count + ")")
                );
                child.setExpanded(true);
                addFolderChildren(child, folder.getId(), allFolders, allNotes);
                parentNode.getChildren().add(child);
            }
        }
    }

    private void rebuildTagChips(List<String> allTags) {
        tagChipsPane.getChildren().clear();

        Button allTagsBtn = new Button("All Tags");
        allTagsBtn.getStyleClass().add("tf-button");
        if (selectedTag == null) {
            allTagsBtn.getStyleClass().add("tf-accent");
        }
        allTagsBtn.setOnAction(e -> {
            selectedTag = null;
            rebuildTagChips(allTags);
            rebuildNotesList(noteManager.getAllNotes());
        });
        tagChipsPane.getChildren().add(allTagsBtn);

        for (String tag : allTags) {
            Button chip = new Button("#" + tag);
            chip.getStyleClass().add("tf-button");
            if (tag.equalsIgnoreCase(selectedTag)) {
                chip.getStyleClass().add("tf-accent");
            }
            chip.setOnAction(e -> {
                if (tag.equalsIgnoreCase(selectedTag)) {
                    selectedTag = null;
                } else {
                    selectedTag = tag;
                }
                rebuildTagChips(allTags);
                rebuildNotesList(noteManager.getAllNotes());
            });
            tagChipsPane.getChildren().add(chip);
        }
    }

    private void rebuildNotesList(List<Note> allNotes) {
        List<Note> working = new ArrayList<>(allNotes);

        if (UNFILED_FOLDER_ID.equals(selectedFolderId)) {
            working.removeIf(n -> n == null || (n.getFolderId() != null && !n.getFolderId().isBlank()));
        } else if (!ALL_NOTES_FOLDER_ID.equals(selectedFolderId)) {
            working.removeIf(n -> n == null || !Objects.equals(selectedFolderId, n.getFolderId()));
        }

        if (selectedTag != null && !selectedTag.isBlank()) {
            working = tagService.filterByTag(working, selectedTag);
        }

        String query = searchField.getText();
        if (query != null && !query.isBlank()) {
            working = searchService.search(working, query);
        }

        notesListView.getItems().setAll(working);
    }

    public void triggerNewFolderDialog() {
        TextInputDialog dialog = new TextInputDialog("New Folder");
        dialog.setTitle("Create Folder");
        dialog.setHeaderText("Create a new folder");
        dialog.setContentText("Folder name:");
        dialog.showAndWait().ifPresent(name -> {
            String trimmed = name.trim();
            if (!trimmed.isEmpty()) {
                String parentId = (ALL_NOTES_FOLDER_ID.equals(selectedFolderId)
                        || UNFILED_FOLDER_ID.equals(selectedFolderId)) ? null : selectedFolderId;
                folderManager.createFolder(trimmed, parentId);
                refresh();
            }
        });
    }

    private ContextMenu buildNoteContextMenu(Note note) {
        ContextMenu menu = new ContextMenu();

        MenuItem openItem = new MenuItem("Open");
        openItem.setOnAction(e -> {
            if (onNoteSelected != null) {
                onNoteSelected.accept(note);
            }
        });

        MenuItem renameItem = new MenuItem("Rename");
        renameItem.setOnAction(e -> {
            String currentTitle = note.getTitle() == null ? "" : note.getTitle();
            TextInputDialog dialog = new TextInputDialog(currentTitle);
            dialog.setTitle("Rename Note");
            dialog.setHeaderText("Rename note");
            dialog.setContentText("New title:");
            dialog.showAndWait().ifPresent(newTitle -> {
                String trimmed = newTitle.trim();
                if (!trimmed.isEmpty() && !trimmed.equals(currentTitle)) {
                    noteManager.renameNote(note, trimmed);
                    refresh();
                }
            });
        });

        Menu moveMenu = new Menu("Move to Folder");
        MenuItem unfiledItem = new MenuItem("Unfiled");
        unfiledItem.setOnAction(e -> {
            note.setFolderId(null);
            noteManager.saveNote(note);
            refresh();
        });
        moveMenu.getItems().add(unfiledItem);

        for (Folder folder : folderManager.getAllFolders()) {
            if (folder == null) {
                continue;
            }
            String folderName = (folder.getName() == null || folder.getName().isBlank())
                    ? "Untitled Folder" : folder.getName();
            MenuItem folderItem = new MenuItem(folderName);
            folderItem.setOnAction(e -> {
                note.setFolderId(folder.getId());
                noteManager.saveNote(note);
                refresh();
            });
            moveMenu.getItems().add(folderItem);
        }

        MenuItem favoriteItem = new MenuItem(note.isFavorite() ? "Unfavorite" : "Favorite");
        favoriteItem.setOnAction(e -> {
            noteManager.toggleFavorite(note);
            refresh();
        });

        MenuItem duplicateItem = new MenuItem("Duplicate");
        duplicateItem.setOnAction(e -> {
            String baseTitle = (note.getTitle() == null || note.getTitle().isBlank())
                    ? "Untitled Note" : note.getTitle();
            Note copy = noteManager.createNote(baseTitle + " (Copy)", note.getFolderId());
            copy.setTypedContent(note.getTypedContent());
            if (note.getTags() != null) {
                copy.setTags(new ArrayList<>(note.getTags()));
            }
            noteManager.saveNote(copy);
            refresh();
        });

        MenuItem deleteItem = new MenuItem("Delete");
        deleteItem.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete Note");
            confirm.setHeaderText("Delete \"" + (note.getTitle() == null ? "Untitled Note" : note.getTitle()) + "\"?");
            confirm.setContentText("This will permanently delete the note from disk.");
            confirm.showAndWait().filter(btn -> btn == ButtonType.OK).ifPresent(btn -> {
                noteManager.deleteNote(note.getId());
                refresh();
            });
        });

        menu.getItems().addAll(
                openItem,
                renameItem,
                moveMenu,
                favoriteItem,
                duplicateItem,
                new SeparatorMenuItem(),
                deleteItem
        );
        return menu;
    }

    private ContextMenu buildFolderContextMenu(FolderEntry entry) {
        ContextMenu menu = new ContextMenu();

        MenuItem newNoteInFolder = new MenuItem("New Note in Folder");
        newNoteInFolder.setOnAction(e -> {
            Note created = noteManager.createNote("Untitled Note", entry.id());
            refresh();
            if (onNoteSelected != null) {
                onNoteSelected.accept(created);
            }
        });

        MenuItem renameFolder = new MenuItem("Rename Folder");
        renameFolder.setOnAction(e -> {
            String currentName = entry.name().replaceFirst("\\s*\\(\\d+\\)$", "");
            TextInputDialog dialog = new TextInputDialog(currentName);
            dialog.setTitle("Rename Folder");
            dialog.setHeaderText("Rename folder");
            dialog.setContentText("Folder name:");
            dialog.showAndWait().ifPresent(newName -> {
                String trimmed = newName.trim();
                if (!trimmed.isEmpty()) {
                    folderManager.renameFolder(entry.id(), trimmed);
                    refresh();
                }
            });
        });

        MenuItem deleteFolder = new MenuItem("Delete Folder");
        deleteFolder.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete Folder");
            confirm.setHeaderText("Delete folder \"" + entry.name() + "\"?");
            confirm.setContentText("Notes inside will be moved to Unfiled.");
            confirm.showAndWait().filter(btn -> btn == ButtonType.OK).ifPresent(btn -> {
                for (Note note : folderManager.getNotesInFolder(entry.id())) {
                    note.setFolderId(null);
                    noteManager.saveNote(note);
                }
                folderManager.deleteFolder(entry.id());
                if (Objects.equals(selectedFolderId, entry.id())) {
                    selectedFolderId = ALL_NOTES_FOLDER_ID;
                }
                refresh();
            });
        });

        menu.getItems().addAll(newNoteInFolder, renameFolder, new SeparatorMenuItem(), deleteFolder);
        return menu;
    }

    private record FolderEntry(String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}