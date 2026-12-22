package com.textforge.controller;

import com.textforge.model.Note;
import com.textforge.persistence.StorageManager;
import com.textforge.service.BacklinkService;
import com.textforge.service.GraphService;
import com.textforge.service.GraphService.GraphData;
import com.textforge.service.GraphService.GraphNode;
import com.textforge.service.LinkService;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Controller coordinating graph refreshes, node hit-testing, backlink queries,
 * note lifecycle synchronization (saved/renamed/deleted), and node click callbacks.
 */
public class GraphController {

    private static final double DEFAULT_NODE_RADIUS = 22.0;

    private final LinkService linkService;
    private final GraphService graphService;
    private final BacklinkService backlinkService;
    private final StorageManager storageManager;

    private Consumer<String> onNodeClicked;
    private BiConsumer<Note, List<Note>> onGraphUpdated;
    private GraphData currentGraph = new GraphData(List.of(), List.of());
    private List<Note> cachedNotes = List.of();
    private Note activeNote;
    private double nodeRadius = DEFAULT_NODE_RADIUS;

    /**
     * Creates a GraphController with default in-memory service instances.
     */
    public GraphController() {
        this(new LinkService(), null);
    }

    /**
     * Creates a GraphController wired to the given {@link StorageManager}.
     *
     * @param storageManager persistence gateway used for loading notes and saving rename link updates
     */
    public GraphController(StorageManager storageManager) {
        this(new LinkService(Objects.requireNonNull(storageManager, "storageManager must not be null")), storageManager);
    }

    /**
     * Creates a GraphController with explicit services.
     *
     * @param graphService    service used to build graph nodes and edges
     * @param backlinkService service used to query incoming backlinks
     */
    public GraphController(GraphService graphService, BacklinkService backlinkService) {
        this(graphService, backlinkService, new LinkService(), null);
    }

    private GraphController(LinkService linkService, StorageManager storageManager) {
        this(new GraphService(linkService), new BacklinkService(linkService), linkService, storageManager);
    }

    /**
     * Creates a GraphController with explicit services and optional {@link StorageManager}.
     *
     * @param graphService    service used to build graph nodes and edges
     * @param backlinkService service used to query incoming backlinks
     * @param linkService     service used to parse and rewrite links
     * @param storageManager  optional persistence gateway (may be null for standalone usage)
     */
    public GraphController(
            GraphService graphService,
            BacklinkService backlinkService,
            LinkService linkService,
            StorageManager storageManager
    ) {
        this.graphService = Objects.requireNonNull(graphService, "graphService must not be null");
        this.backlinkService = Objects.requireNonNull(backlinkService, "backlinkService must not be null");
        this.linkService = Objects.requireNonNull(linkService, "linkService must not be null");
        this.storageManager = storageManager;
    }

    /**
     * Registers the callback invoked when a graph node or backlink item is clicked.
     *
     * @param onNodeClicked consumer receiving the clicked note's ID
     */
    public void setOnNodeClicked(Consumer<String> onNodeClicked) {
        this.onNodeClicked = onNodeClicked;
    }

    /**
     * Returns the current node click callback.
     *
     * @return configured callback or null
     */
    public Consumer<String> getOnNodeClicked() {
        return onNodeClicked;
    }

    /**
     * Registers a view-sync listener notified when controller lifecycle methods refresh state.
     *
     * @param onGraphUpdated listener receiving the active note and current live notes
     */
    public void setOnGraphUpdated(BiConsumer<Note, List<Note>> onGraphUpdated) {
        this.onGraphUpdated = onGraphUpdated;
    }

    /**
     * Sets the hit-test radius used when matching clicks against graph node positions.
     *
     * @param nodeRadius radius in pixels (must be positive)
     */
    public void setNodeRadius(double nodeRadius) {
        if (nodeRadius > 0) {
            this.nodeRadius = nodeRadius;
        }
    }

    /**
     * Returns the hit-test radius in pixels.
     *
     * @return node radius
     */
    public double getNodeRadius() {
        return nodeRadius;
    }

    /**
     * Rebuilds the graph from the supplied live notes using default layout bounds.
     *
     * @param allNotes all current notes
     * @return updated graph data
     */
    public GraphData refresh(List<Note> allNotes) {
        this.cachedNotes = copyNotes(allNotes);
        this.currentGraph = graphService.buildGraph(this.cachedNotes);
        return this.currentGraph;
    }

    /**
     * Rebuilds the graph from the supplied live notes centered within the given bounds.
     *
     * @param allNotes all current notes
     * @param centerX  horizontal center of the graph
     * @param centerY  vertical center of the graph
     * @param radius   layout circle radius
     * @return updated graph data
     */
    public GraphData refresh(List<Note> allNotes, double centerX, double centerY, double radius) {
        this.cachedNotes = copyNotes(allNotes);
        this.currentGraph = graphService.buildGraph(this.cachedNotes, centerX, centerY, radius);
        return this.currentGraph;
    }

    /**
     * Sets the active note and refreshes graph state and any attached view.
     *
     * @param activeNote currently opened note (may be null)
     * @param allNotes   all current live notes
     */
    public void refresh(Note activeNote, List<Note> allNotes) {
        this.activeNote = activeNote;
        this.cachedNotes = copyNotes(allNotes);
        this.currentGraph = graphService.buildGraph(this.cachedNotes);
        notifyGraphUpdated();
    }

    /**
     * Updates the active note and reloads live notes from {@link StorageManager} if configured.
     *
     * @param activeNote currently opened note (may be null)
     */
    public void setActiveNote(Note activeNote) {
        this.activeNote = activeNote;
        List<Note> liveNotes = loadLiveNotesOrCached();
        refresh(this.activeNote, liveNotes);
    }

    /**
     * Handles a note-saved event forwarded by {@code MainShellController} from {@code NoteManager.setOnNoteSaved}.
     *
     * @param savedNote the newly created or updated note
     */
    public void handleNoteSaved(Note savedNote) {
        List<Note> liveNotes = loadLiveNotesWithUpsert(savedNote);
        if (savedNote != null && activeNote != null && Objects.equals(savedNote.getId(), activeNote.getId())) {
            this.activeNote = savedNote;
        }
        refresh(this.activeNote, liveNotes);
    }

    /**
     * Handles a note-saved event using an explicitly supplied live notes list.
     *
     * @param savedNote the newly created or updated note
     * @param allNotes  all current live notes
     */
    public void handleNoteSaved(Note savedNote, List<Note> allNotes) {
        if (savedNote != null && activeNote != null && Objects.equals(savedNote.getId(), activeNote.getId())) {
            this.activeNote = savedNote;
        }
        refresh(this.activeNote, allNotes);
    }

    /**
     * Handles a note-renamed event forwarded by {@code MainShellController} from {@code NoteManager.setOnNoteRenamed}.
     * Rewrites [[oldTitle]] references across live notes, persists modified notes via {@link StorageManager},
     * refreshes the graph and backlinks, and returns the changed notes so an open editor can reload them.
     *
     * @param oldTitle previous note title
     * @param newTitle updated note title
     * @return immutable list of notes whose typedContent was modified and persisted
     */
    public List<Note> handleNoteRenamed(String oldTitle, String newTitle) {
        List<Note> liveNotes = loadLiveNotesOrCached();
        return handleNoteRenamed(oldTitle, newTitle, liveNotes, this.storageManager);
    }

    /**
     * Handles a note-renamed event using the supplied live notes and {@link StorageManager}.
     *
     * @param oldTitle      previous note title
     * @param newTitle      updated note title
     * @param allNotes      live notes to scan and update
     * @param targetStorage persistence gateway used to save changed notes (may be null in pure unit tests)
     * @return immutable list of notes whose typedContent was modified
     */
    public List<Note> handleNoteRenamed(
            String oldTitle,
            String newTitle,
            List<Note> allNotes,
            StorageManager targetStorage
    ) {
        List<Note> workingNotes = copyNotes(allNotes);
        List<Note> changedNotes = linkService.rewriteLinksOnRename(workingNotes, oldTitle, newTitle, targetStorage);

        if (activeNote != null) {
            for (Note candidate : workingNotes) {
                if (Objects.equals(candidate.getId(), activeNote.getId())) {
                    this.activeNote = candidate;
                    break;
                }
            }
        }

        refresh(this.activeNote, workingNotes);
        return changedNotes;
    }

    /**
     * Handles a note-deleted event forwarded by {@code MainShellController} from {@code NoteManager.setOnNoteDeleted}.
     * Removes the deleted note's backlinks, node, and edges without modifying any other note's text.
     *
     * @param deletedNote the note that was deleted
     */
    public void handleNoteDeleted(Note deletedNote) {
        List<Note> liveNotes = loadLiveNotesWithoutDeleted(deletedNote);
        handleNoteDeleted(deletedNote, liveNotes);
    }

    /**
     * Handles a note-deleted event using an explicitly supplied live notes list.
     *
     * @param deletedNote the note that was deleted
     * @param allNotes    remaining live notes
     */
    public void handleNoteDeleted(Note deletedNote, List<Note> allNotes) {
        List<Note> remaining = new ArrayList<>();
        String deletedId = deletedNote != null ? deletedNote.getId() : null;
        if (allNotes != null) {
            for (Note note : allNotes) {
                if (note != null && (deletedId == null || !deletedId.equals(note.getId()))) {
                    remaining.add(note);
                }
            }
        }

        if (activeNote != null && deletedId != null && deletedId.equals(activeNote.getId())) {
            this.activeNote = null;
        }

        refresh(this.activeNote, remaining);
    }

    /**
     * Returns incoming backlink notes for the given active note.
     *
     * @param activeNote currently opened note
     * @param allNotes   all current notes
     * @return immutable list of notes linking to activeNote
     */
    public List<Note> getBacklinks(Note activeNote, List<Note> allNotes) {
        return backlinkService.getBacklinks(activeNote, allNotes);
    }

    /**
     * Finds the graph node located at the given coordinates using the configured node radius.
     *
     * @param x click X coordinate
     * @param y click Y coordinate
     * @return matching node if hit
     */
    public Optional<GraphNode> findNodeAt(double x, double y) {
        List<GraphNode> nodes = currentGraph.nodes();
        double radiusSquared = nodeRadius * nodeRadius;

        for (int i = nodes.size() - 1; i >= 0; i--) {
            GraphNode node = nodes.get(i);
            double dx = x - node.x();
            double dy = y - node.y();
            if (dx * dx + dy * dy <= radiusSquared) {
                return Optional.of(node);
            }
        }

        return Optional.empty();
    }

    /**
     * Performs hit-testing at (x, y) and fires {@code onNodeClicked} if a node was clicked.
     *
     * @param x click X coordinate
     * @param y click Y coordinate
     * @return true if a node was hit
     */
    public boolean handleCanvasClick(double x, double y) {
        Optional<GraphNode> hit = findNodeAt(x, y);
        hit.ifPresent(node -> handleNodeClick(node.noteId()));
        return hit.isPresent();
    }

    /**
     * Dispatches a node selection event for the given note ID.
     *
     * @param noteId target note ID
     */
    public void handleNodeClick(String noteId) {
        if (onNodeClicked != null && noteId != null && !noteId.isBlank()) {
            onNodeClicked.accept(noteId);
        }
    }

    /**
     * Returns the most recently built graph snapshot.
     *
     * @return current graph data
     */
    public GraphData getCurrentGraph() {
        return currentGraph;
    }

    /**
     * Returns the currently tracked active note.
     *
     * @return active note or null
     */
    public Note getActiveNote() {
        return activeNote;
    }

    /**
     * Returns the last cached list of live notes.
     *
     * @return immutable list of cached notes
     */
    public List<Note> getCachedNotes() {
        return cachedNotes;
    }

    private List<Note> loadLiveNotesOrCached() {
        if (storageManager != null) {
            return copyNotes(storageManager.loadAllNotes());
        }
        return cachedNotes;
    }

    private List<Note> loadLiveNotesWithUpsert(Note savedNote) {
        if (storageManager != null) {
            return copyNotes(storageManager.loadAllNotes());
        }
        List<Note> updated = new ArrayList<>(cachedNotes);
        if (savedNote != null && savedNote.getId() != null) {
            updated.removeIf(n -> Objects.equals(n.getId(), savedNote.getId()));
            updated.add(savedNote);
        }
        return List.copyOf(updated);
    }

    private List<Note> loadLiveNotesWithoutDeleted(Note deletedNote) {
        if (storageManager != null) {
            return copyNotes(storageManager.loadAllNotes());
        }
        if (deletedNote == null || deletedNote.getId() == null) {
            return cachedNotes;
        }
        List<Note> remaining = new ArrayList<>(cachedNotes);
        remaining.removeIf(n -> Objects.equals(n.getId(), deletedNote.getId()));
        return List.copyOf(remaining);
    }

    private List<Note> copyNotes(List<Note> notes) {
        if (notes == null || notes.isEmpty()) {
            return List.of();
        }
        List<Note> safe = new ArrayList<>(notes.size());
        for (Note note : notes) {
            if (note != null) {
                safe.add(note);
            }
        }
        return List.copyOf(safe);
    }

    private void notifyGraphUpdated() {
        if (onGraphUpdated != null) {
            onGraphUpdated.accept(this.activeNote, this.cachedNotes);
        }
    }
}