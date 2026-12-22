package com.textforge.service;

import com.textforge.model.Note;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Builds the in-memory knowledge graph directly from live notes.
 */
public class GraphService {

    private static final double DEFAULT_CENTER_X = 320.0;
    private static final double DEFAULT_CENTER_Y = 240.0;
    private static final double DEFAULT_RADIUS = 170.0;

    /**
     * Positioned node representing a note in the knowledge graph.
     */
    public record GraphNode(String noteId, String title, double x, double y) {
    }

    /**
     * Directed edge representing a resolved [[Note Name]] link between two distinct live notes.
     */
    public record GraphEdge(String fromNoteId, String toNoteId) {
    }

    /**
     * Immutable graph snapshot containing positioned nodes and resolved edges.
     */
    public record GraphData(List<GraphNode> nodes, List<GraphEdge> edges) {
    }

    private final LinkService linkService;

    /**
     * Creates a GraphService with a default {@link LinkService}.
     */
    public GraphService() {
        this(new LinkService());
    }

    /**
     * Creates a GraphService using the provided {@link LinkService}.
     *
     * @param linkService link parser and resolver service
     */
    public GraphService(LinkService linkService) {
        this.linkService = Objects.requireNonNull(linkService, "linkService must not be null");
    }

    /**
     * Builds graph nodes arranged evenly in a circle and edges for resolved [[Note Name]] links,
     * using default viewport coordinates.
     *
     * @param allNotes live notes currently present in the workspace
     * @return graph snapshot with no orphan nodes or stale edges
     */
    public GraphData buildGraph(List<Note> allNotes) {
        return buildGraph(allNotes, DEFAULT_CENTER_X, DEFAULT_CENTER_Y, DEFAULT_RADIUS);
    }

    /**
     * Builds graph nodes arranged evenly in a circle around the specified center and radius,
     * and creates edges only for resolved [[Note Name]] links among live notes.
     * Real notes with no links still appear as nodes; unresolved links create no nodes or edges.
     *
     * @param allNotes live notes currently present in the workspace
     * @param centerX  horizontal center of the layout circle
     * @param centerY  vertical center of the layout circle
     * @param radius   circle radius in pixels
     * @return graph snapshot with no orphan nodes or stale edges
     */
    public GraphData buildGraph(List<Note> allNotes, double centerX, double centerY, double radius) {
        if (allNotes == null || allNotes.isEmpty()) {
            return new GraphData(List.of(), List.of());
        }

        List<Note> liveNotes = new ArrayList<>();
        Set<String> liveIds = new LinkedHashSet<>();
        for (Note note : allNotes) {
            if (note != null && note.getId() != null && !note.getId().isBlank() && liveIds.add(note.getId())) {
                liveNotes.add(note);
            }
        }

        if (liveNotes.isEmpty()) {
            return new GraphData(List.of(), List.of());
        }

        int count = liveNotes.size();
        List<GraphNode> nodes = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            Note note = liveNotes.get(i);
            String displayTitle = (note.getTitle() == null || note.getTitle().isBlank())
                    ? "Untitled Note"
                    : note.getTitle().trim();

            double x;
            double y;
            if (count == 1) {
                x = centerX;
                y = centerY;
            } else {
                double angle = (2.0 * Math.PI * i) / count - (Math.PI / 2.0);
                x = centerX + radius * Math.cos(angle);
                y = centerY + radius * Math.sin(angle);
            }

            nodes.add(new GraphNode(note.getId(), displayTitle, x, y));
        }

        Set<GraphEdge> edges = new LinkedHashSet<>();
        for (Note source : liveNotes) {
            List<String> linkTitles = linkService.extractLinkTitles(source.getTypedContent());
            for (String linkTitle : linkTitles) {
                Optional<Note> resolved = linkService.resolveNoteByTitle(linkTitle, liveNotes);
                if (resolved.isPresent()) {
                    String targetId = resolved.get().getId();
                    if (liveIds.contains(targetId) && !targetId.equals(source.getId())) {
                        edges.add(new GraphEdge(source.getId(), targetId));
                    }
                }
            }
        }

        return new GraphData(List.copyOf(nodes), List.copyOf(edges));
    }
}