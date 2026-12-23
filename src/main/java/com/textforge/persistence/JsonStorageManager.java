package com.textforge.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.textforge.model.AppSettings;
import com.textforge.model.Folder;
import com.textforge.model.InkDocument;
import com.textforge.model.Note;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * JSON-based {@link StorageManager} implementation using Jackson with {@link JavaTimeModule} (Module M1).
 * Persists notes, folders, ink documents, and settings under {@code ./data/}.
 */
public class JsonStorageManager implements StorageManager {
    private final Path baseDir;
    private final Path notesDir;
    private final Path foldersDir;
    private final Path inkDir;
    private final Path settingsFile;
    private final ObjectMapper objectMapper;

    public JsonStorageManager() {
        this("./data");
    }

    public JsonStorageManager(String basePath) {
        this.baseDir = Paths.get(basePath);
        this.notesDir = baseDir.resolve("notes");
        this.foldersDir = baseDir.resolve("folders");
        this.inkDir = baseDir.resolve("ink");
        this.settingsFile = baseDir.resolve("settings.json");

        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);

        ensureDirectories();
    }

    private void ensureDirectories() {
        try {
            Files.createDirectories(notesDir);
            Files.createDirectories(foldersDir);
            Files.createDirectories(inkDir);
        } catch (IOException e) {
            System.err.println("Failed to create storage directories: " + e.getMessage());
        }
    }

    private <T> void writeJson(Path file, T value) {
        try {
            Files.createDirectories(file.getParent());
            objectMapper.writeValue(file.toFile(), value);
        } catch (IOException e) {
            System.err.println("Failed to write JSON to " + file + ": " + e.getMessage());
        }
    }

    private <T> Optional<T> readJson(Path file, Class<T> type) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(file.toFile(), type));
        } catch (IOException e) {
            System.err.println("Failed to read JSON from " + file + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    private <T> List<T> readAllJson(Path dir, Class<T> type) {
        List<T> items = new ArrayList<>();
        if (!Files.exists(dir)) {
            return items;
        }
        try (Stream<Path> paths = Files.list(dir)) {
            paths.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json"))
                    .forEach(p -> readJson(p, type).ifPresent(items::add));
        } catch (IOException e) {
            System.err.println("Failed to list JSON files in " + dir + ": " + e.getMessage());
        }
        return items;
    }

    private void deleteJson(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            System.err.println("Failed to delete " + file + ": " + e.getMessage());
        }
    }

    @Override
    public void saveNote(Note note) {
        if (note == null || note.getId() == null || note.getId().isBlank()) {
            return;
        }
        writeJson(notesDir.resolve(note.getId() + ".json"), note);
    }

    @Override
    public Optional<Note> loadNote(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return readJson(notesDir.resolve(id + ".json"), Note.class);
    }

    @Override
    public List<Note> loadAllNotes() {
        return readAllJson(notesDir, Note.class);
    }

    @Override
    public void deleteNote(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        deleteJson(notesDir.resolve(id + ".json"));
    }

    @Override
    public void saveFolder(Folder folder) {
        if (folder == null || folder.getId() == null || folder.getId().isBlank()) {
            return;
        }
        writeJson(foldersDir.resolve(folder.getId() + ".json"), folder);
    }

    @Override
    public List<Folder> loadAllFolders() {
        return readAllJson(foldersDir, Folder.class);
    }

    @Override
    public void deleteFolder(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        deleteJson(foldersDir.resolve(id + ".json"));
    }

    @Override
    public void saveInkDocument(InkDocument document) {
        if (document == null || document.getId() == null || document.getId().isBlank()) {
            return;
        }
        writeJson(inkDir.resolve(document.getId() + ".json"), document);
    }

    @Override
    public Optional<InkDocument> loadInkDocument(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return readJson(inkDir.resolve(id + ".json"), InkDocument.class);
    }

    @Override
    public void saveSettings(AppSettings settings) {
        if (settings == null) {
            return;
        }
        writeJson(settingsFile, settings);
    }

    @Override
    public AppSettings loadSettings() {
        return readJson(settingsFile, AppSettings.class).orElse(null);
    }
}
