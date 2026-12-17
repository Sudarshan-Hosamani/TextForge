package com.textforge.service;

import com.textforge.model.Note;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchService {

    public List<Note> search(List<Note> notes, String query) {
        if (notes == null) {
            return new ArrayList<>();
        }
        if (query == null || query.isBlank()) {
            return new ArrayList<>(notes);
        }
        String lowerQuery = query.trim().toLowerCase(Locale.ROOT);
        List<Note> matches = new ArrayList<>();
        for (Note note : notes) {
            if (note == null) {
                continue;
            }
            String title = note.getTitle() != null ? note.getTitle().toLowerCase(Locale.ROOT) : "";
            String content = note.getTypedContent() != null ? note.getTypedContent().toLowerCase(Locale.ROOT) : "";
            if (title.contains(lowerQuery) || content.contains(lowerQuery)) {
                matches.add(note);
            }
        }
        return matches;
    }
}
