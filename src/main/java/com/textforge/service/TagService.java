package com.textforge.service;

import com.textforge.model.Note;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Provides tag management and case-insensitive tag filtering for notes (Module M2).
 */
public class TagService {

public boolean addTag(Note note, String rawTag) {
    if (note == null || rawTag == null) {
        return false;
    }
    String normalized = rawTag.trim().toLowerCase();
    if (normalized.isEmpty()) {
        return false;
    }
    List<String> tags = note.getTags();
    if (tags == null) {
        tags = new ArrayList<>();
        note.setTags(tags);
    }
    if (tags.contains(normalized)) {
        return false;
    }
    tags.add(normalized);
    return true;
}

public boolean removeTag(Note note, String tag) {
    if (note == null || tag == null || note.getTags() == null) {
        return false;
    }
    return note.getTags().remove(tag.trim().toLowerCase());
}

    public List<String> getAllTags(List<Note> notes) {
        if (notes == null || notes.isEmpty()) {
            return Collections.emptyList();
        }
        return notes.stream()
                .filter(Objects::nonNull)
                .map(Note::getTags)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .filter(t -> t != null && !t.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public List<Note> filterByTag(List<Note> notes, String tag) {
        if (notes == null || notes.isEmpty() || tag == null || tag.isBlank()) {
            return Collections.emptyList();
        }
        String normalized = tag.trim();
        return notes.stream()
                .filter(Objects::nonNull)
                .filter(note -> note.getTags() != null &&
                        note.getTags().stream().anyMatch(t -> t != null && t.trim().equalsIgnoreCase(normalized)))
                .toList();
    }
}
