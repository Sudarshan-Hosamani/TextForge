package com.textforge.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.textforge.model.AppSettings;
import com.textforge.model.Folder;
import com.textforge.model.InkDocument;
import com.textforge.model.Note;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * JSON-based {@link StorageManager} implementation using Jackson with {@link JavaTimeModule} (Module M1).
 * Uses in-memory {@link ConcurrentHashMap} caches for instant reads, a single-thread background
 * {@link ExecutorService} for non-blocking writes, and atomic temp-file swaps for crash safety.
 */
public class JsonStorageManager implements StorageManager {
    private final Path baseDir;
    private final Path notesDir;
    private final Path foldersDir;
    private final Path inkDir;
    private final Path settingsFile;
    private final ObjectMapper objectMapper;

    private final Map<String, Note> noteCache = new ConcurrentHashMap<>();
    private final Map<String, Folder> folderCache = new ConcurrentHashMap<>();
    private final Map<String, InkDocument> inkCache = new ConcurrentHashMap<>();
    private final AtomicReference<AppSettings> settingsCache = new AtomicReference<>(null);

    private final ExecutorService writeExecutor;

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

        this.writeExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "textforge-storage-writer");
            thread.setDaemon(false);
            return thread;
        });

        ensureDirectories();
        warmCaches();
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

    private void warmCaches() {
        for (Note note : readAllJson(notesDir, Note.class)) {
            if (note != null && note.getId() != null && !note.getId().isBlank()) {
                noteCache.put(note.getId(), note);
            }
        }
        for (Folder folder : readAllJson(foldersDir, Folder.class)) {
            if (folder != null && folder.getId() != null && !folder.getId().isBlank()) {
                folderCache.put(folder.getId(), folder);
            }
        }
        for (InkDocument doc : readAllJson(inkDir, InkDocument.class)) {
            if (doc != null && doc.getId() != null && !doc.getId().isBlank()) {
                inkCache.put(doc.getId(), doc);
            }
        }
        readJson(settingsFile, AppSettings.class).ifPresent(settingsCache::set);
    }

    private void submitWrite(Runnable task) {
        if (writeExecutor.isShutdown()) {
            task.run();
            return;
        }
        writeExecutor.submit(task);
    }

    private <T> void writeJsonAtomic(Path file, T value) {
        try {
            Files.createDirectories(file.getParent());
            Path tmpFile = file.resolveSibling(file.getFileName().toString() + ".tmp");
            byte[] payload = objectMapper.writeValueAsBytes(value);
            Files.write(tmpFile, payload);
            try {
                Files.move(tmpFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmpFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("Failed to write JSON atomically to " + file + ": " + e.getMessage());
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
            paths.filter(path -> Files.isRegularFile(path) && path.toString().endsWith(".json"))
                    .forEach(path -> readJson(path, type).ifPresent(items::add));
        } catch (IOException e) {
            System.err.println("Failed to list JSON files in " + dir + ": " + e.getMessage());
        }
        return items;
    }

    private void deleteJson(Path file) {
        try {
            Files.deleteIfExists(file);
            Path tmpFile = file.resolveSibling(file.getFileName().toString() + ".tmp");
            Files.deleteIfExists(tmpFile);
        } catch (IOException e) {
            System.err.println("Failed to delete " + file + ": " + e.getMessage());
        }
    }

    /**
     * Gracefully drains pending async writes and terminates the background writer executor.
     */
    public void shutdown() {
        writeExecutor.shutdown();
        try {
            if (!writeExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                writeExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            writeExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void saveNote(Note note) {
        if (note == null || note.getId() == null || note.getId().isBlank()) {
            return;
        }
        noteCache.put(note.getId(), note);
        // Serialize snapshot on the writer thread; capture path & note reference cleanly.
        Path target = notesDir.resolve(note.getId() + ".json");
        submitWrite(() -> writeJsonAtomic(target, note));
    }

    @Override
    public Optional<Note> loadNote(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        Note cached = noteCache.get(id);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<Note> loaded = readJson(notesDir.resolve(id + ".json"), Note.class);
        loaded.ifPresent(note -> noteCache.put(id, note));
        return loaded;
    }

    @Override
    public List<Note> loadAllNotes() {
        return new ArrayList<>(noteCache.values());
    }

    @Override
    public void deleteNote(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        noteCache.remove(id);
        Path target = notesDir.resolve(id + ".json");
        submitWrite(() -> deleteJson(target));
    }

    @Override
    public void saveFolder(Folder folder) {
        if (folder == null || folder.getId() == null || folder.getId().isBlank()) {
            return;
        }
        folderCache.put(folder.getId(), folder);
        Path target = foldersDir.resolve(folder.getId() + ".json");
        submitWrite(() -> writeJsonAtomic(target, folder));
    }

    @Override
    public List<Folder> loadAllFolders() {
        return new ArrayList<>(folderCache.values());
    }

    @Override
    public void deleteFolder(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        folderCache.remove(id);
        Path target = foldersDir.resolve(id + ".json");
        submitWrite(() -> deleteJson(target));
    }

    @Override
    public void saveInkDocument(InkDocument document) {
        if (document == null || document.getId() == null || document.getId().isBlank()) {
            return;
        }
        inkCache.put(document.getId(), document);
        Path target = inkDir.resolve(document.getId() + ".json");
        submitWrite(() -> writeJsonAtomic(target, document));
    }

    @Override
    public Optional<InkDocument> loadInkDocument(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        InkDocument cached = inkCache.get(id);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<InkDocument> loaded = readJson(inkDir.resolve(id + ".json"), InkDocument.class);
        loaded.ifPresent(doc -> inkCache.put(id, doc));
        return loaded;
    }

    @Override
    public void saveSettings(AppSettings settings) {
        if (settings == null) {
            return;
        }
        settingsCache.set(settings);
        submitWrite(() -> writeJsonAtomic(settingsFile, settings));
    }

    @Override
    public AppSettings loadSettings() {
        AppSettings cached = settingsCache.get();
        if (cached != null) {
            return cached;
        }
        AppSettings loaded = readJson(settingsFile, AppSettings.class).orElse(null);
        if (loaded != null) {
            settingsCache.set(loaded);
        }
        return loaded;
    }
}
