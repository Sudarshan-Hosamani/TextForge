package com.textforge.service;

import com.textforge.model.Note;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Service responsible for finding incoming backlinks to a target note.
 */
public class BacklinkService {

    private final LinkService linkService;

    /**
     * Creates a BacklinkService with a default {@link LinkService}.
     */
    public BacklinkService() {
        this(new LinkService());
    }

    /**
     * Creates a BacklinkService using the provided {@link LinkService}.
     *
     * @param linkService link parser and resolver service
     */
    public BacklinkService(LinkService linkService) {
        this.linkService = Objects.requireNonNull(linkService, "linkService must not be null");
    }

    /**
     * Finds all distinct notes whose typedContent contains a [[targetNote.getTitle()]] link
     * (case-insensitive, trimmed). Excludes the target note itself.
     *
     * @param targetNote the active note receiving backlinks
     * @param allNotes   all available notes in the workspace
     * @return immutable list of notes linking to targetNote
     */
    public List<Note> getBacklinks(Note targetNote, List<Note> allNotes) {
        if (targetNote == null || targetNote.getTitle() == null || targetNote.getTitle().isBlank()
                || allNotes == null || allNotes.isEmpty()) {
            return List.of();
        }

        String targetTitle = targetNote.getTitle().trim();
        String targetId = targetNote.getId();
        Set<String> seenIds = new LinkedHashSet<>();
        List<Note> backlinks = new ArrayList<>();

        for (Note candidate : allNotes) {
            if (candidate == null || isSameNote(candidate, targetNote, targetId)) {
                continue;
            }
            String candidateId = candidate.getId();
            if (candidateId != null && !seenIds.add(candidateId)) {
                continue;
            }

            List<String> outgoingTitles = linkService.extractLinkTitles(candidate.getTypedContent());
            for (String linkedTitle : outgoingTitles) {
                if (linkedTitle.equalsIgnoreCase(targetTitle)) {
                    backlinks.add(candidate);
                    break;
                }
            }
        }

        return List.copyOf(backlinks);
    }

    private boolean isSameNote(Note candidate, Note targetNote, String targetId) {
        if (candidate == targetNote) {
            return true;
        }
        return targetId != null && targetId.equals(candidate.getId());
    }
}