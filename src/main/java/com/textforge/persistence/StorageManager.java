package com.textforge.persistence;

import com.textforge.model.AppSettings;
import com.textforge.model.Folder;
import com.textforge.model.InkDocument;
import com.textforge.model.Note;

import java.util.List;
import java.util.Optional;

public interface StorageManager {
    void saveNote(Note note);

    Optional<Note> loadNote(String id);

    List<Note> loadAllNotes();

    void deleteNote(String id);

    void saveFolder(Folder folder);

    List<Folder> loadAllFolders();

    void deleteFolder(String id);

    void saveInkDocument(InkDocument document);

    Optional<InkDocument> loadInkDocument(String id);

    void saveSettings(AppSettings settings);

    AppSettings loadSettings();
}
