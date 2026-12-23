package com.textforge.service;

import com.textforge.model.Folder;
import com.textforge.model.Note;
import com.textforge.persistence.StorageManager;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Manages folder creation, renaming, deletion, and folder-note queries (Module M2).
 */
public class FolderManager {
    private final StorageManager storageManager;

    public FolderManager(StorageManager storageManager) {
        this.storageManager = storageManager;
    }

    public Folder createFolder(String name, String parentFolderId) {
        String safeName = (name == null || name.isBlank()) ? "New Folder" : name.trim();
        Folder folder = new Folder(UUID.randomUUID().toString(), safeName, parentFolderId);
        storageManager.saveFolder(folder);
        return folder;
    }

    public Folder renameFolder(String id, String newName) {
        if (id == null || id.isBlank() || newName == null || newName.isBlank()) {
            return null;
        }
        String trimmed = newName.trim();
        for (Folder folder : storageManager.loadAllFolders()) {
            if (Objects.equals(folder.getId(), id)) {
                folder.setName(trimmed);
                storageManager.saveFolder(folder);
                return folder;
            }
        }
        return null;
    }

    public void deleteFolder(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        storageManager.deleteFolder(id);
    }

    public List<Folder> getAllFolders() {
        return storageManager.loadAllFolders();
    }

    public List<Note> getNotesInFolder(String folderId) {
        return storageManager.loadAllNotes().stream()
                .filter(note -> Objects.equals(folderId, note.getFolderId()))
                .toList();
    }
}
