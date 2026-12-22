package com.textforge.service;

import com.textforge.model.Note;
import com.textforge.persistence.StorageManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service responsible for parsing [[Note Name]] internal links from note content,
 * resolving target notes, detecting unresolved links, and rewriting links on rename.
 */
public class LinkService {

    private static final Pattern LINK_PATTERN = Pattern.compile("\\[\\[([^\\[\\]\\r\\n]+?)\\]\\]");

    private final StorageManager storageManager;

    /**
     * Creates a LinkService without a bound {@link StorageManager}.
     */
    public LinkService() {
        this.storageManager = null;
    }

    /**
     * Creates a LinkService that can persist renamed-link updates through {@link StorageManager}.
     *
     * @param storageManager persistence gateway used to load and save notes
     */
    public LinkService(StorageManager storageManager) {
        this.storageManager = Objects.requireNonNull(storageManager, "storageManager must not be null");
    }

    /**
     * Extracts unique non-blank [[Note Name]] link titles from typed content in order of appearance.
     * Trims surrounding whitespace and deduplicates case-insensitively.
     *
     * @param content the typed note content to scan
     * @return immutable ordered list of unique linked note titles
     */
    public List<String> extractLinkTitles(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        Set<String> seenNormalized = new LinkedHashSet<>();
        List<String> titles = new ArrayList<>();
        Matcher matcher = LINK_PATTERN.matcher(content);

        while (matcher.find()) {
            String rawTitle = matcher.group(1).trim();
            if (!rawTitle.isEmpty()) {
                String normalized = rawTitle.toLowerCase();
                if (seenNormalized.add(normalized)) {
                    titles.add(rawTitle);
                }
            }
        }

        return List.copyOf(titles);
    }

    /**
     * Resolves a note by its title (case-insensitive, trimmed).
     * If duplicate titles exist, returns the first matching note deterministically.
     *
     * @param title    the target note title
     * @param allNotes all available notes in the workspace
     * @return matching note if found
     */
    public Optional<Note> resolveNoteByTitle(String title, List<Note> allNotes) {
        if (title == null || title.isBlank() || allNotes == null || allNotes.isEmpty()) {
            return Optional.empty();
        }

        String target = title.trim();
        for (Note note : allNotes) {
            if (note != null && note.getTitle() != null && note.getTitle().trim().equalsIgnoreCase(target)) {
                return Optional.of(note);
            }
        }

        return Optional.empty();
    }

    /**
     * Returns all [[Note Name]] link titles in the given note that do not resolve to any live note.
     *
     * @param note     the note whose links are checked
     * @param allNotes all available notes in the workspace
     * @return immutable list of unresolved link titles
     */
    public List<String> getUnresolvedLinks(Note note, List<Note> allNotes) {
        if (note == null) {
            return List.of();
        }

        List<String> linkTitles = extractLinkTitles(note.getTypedContent());
        if (linkTitles.isEmpty()) {
            return List.of();
        }

        List<String> unresolved = new ArrayList<>();
        for (String linkTitle : linkTitles) {
            if (resolveNoteByTitle(linkTitle, allNotes).isEmpty()) {
                unresolved.add(linkTitle);
            }
        }

        return List.copyOf(unresolved);
    }

    /**
     * Loads all notes from the configured {@link StorageManager}, rewrites [[oldTitle]] links
     * to [[newTitle]], persists each modified note, and returns the changed notes.
     *
     * @param oldTitle previous note title
     * @param newTitle updated note title
     * @return immutable list of notes whose typedContent was modified and persisted
     */
    public List<Note> rewriteLinksOnRename(String oldTitle, String newTitle) {
        if (storageManager == null) {
            throw new IllegalStateException("StorageManager is required when calling rewriteLinksOnRename without notes");
        }
        List<Note> allNotes = storageManager.loadAllNotes();
        return rewriteLinksOnRename(allNotes, oldTitle, newTitle, storageManager);
    }

    /**
     * Rewrites all [[oldTitle]] references across the given notes to [[newTitle]].
     * If this service was constructed with a {@link StorageManager}, modified notes are persisted.
     *
     * @param allNotes notes to scan and update in-place
     * @param oldTitle previous note title
     * @param newTitle updated note title
     * @return immutable list of notes whose typedContent was modified
     */
    public List<Note> rewriteLinksOnRename(List<Note> allNotes, String oldTitle, String newTitle) {
        return rewriteLinksOnRename(allNotes, oldTitle, newTitle, this.storageManager);
    }

    /**
     * Rewrites all [[oldTitle]] references across the given notes to [[newTitle]],
     * persists every changed note via the provided {@link StorageManager} (if non-null),
     * and returns the changed notes.
     *
     * @param allNotes       notes to scan and update in-place
     * @param oldTitle       previous note title
     * @param newTitle       updated note title
     * @param targetStorage  optional persistence gateway for saving modified notes
     * @return immutable list of notes whose typedContent was modified
     */
    public List<Note> rewriteLinksOnRename(
            List<Note> allNotes,
            String oldTitle,
            String newTitle,
            StorageManager targetStorage
    ) {
        if (allNotes == null || allNotes.isEmpty()
                || oldTitle == null || oldTitle.isBlank()
                || newTitle == null || newTitle.isBlank()) {
            return List.of();
        }

        String normalizedOld = oldTitle.trim();
        String trimmedNew = newTitle.trim();
        String targetBracketed = "[[" + trimmedNew + "]]";
        String replacementLiteral = Matcher.quoteReplacement(targetBracketed);
        List<Note> modifiedNotes = new ArrayList<>();

        for (Note note : allNotes) {
            if (note == null || note.getTypedContent() == null || note.getTypedContent().isEmpty()) {
                continue;
            }

            String content = note.getTypedContent();
            Matcher matcher = LINK_PATTERN.matcher(content);
            StringBuilder updated = new StringBuilder();
            boolean changed = false;

            while (matcher.find()) {
                String foundTitle = matcher.group(1).trim();
                if (foundTitle.equalsIgnoreCase(normalizedOld) && !matcher.group(0).equals(targetBracketed)) {
                    matcher.appendReplacement(updated, replacementLiteral);
                    changed = true;
                }
            }

            if (changed) {
                matcher.appendTail(updated);
                note.setTypedContent(updated.toString());
                note.setUpdatedAt(LocalDateTime.now());
                if (targetStorage != null) {
                    targetStorage.saveNote(note);
                }
                modifiedNotes.add(note);
            }
        }

        return List.copyOf(modifiedNotes);
    }
}