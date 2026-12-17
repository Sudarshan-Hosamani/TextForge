package com.textforge.service;

import com.textforge.model.InkDocument;
import com.textforge.model.InkPoint;
import com.textforge.model.InkStroke;
import com.textforge.persistence.StorageManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages the active {@link InkDocument}, stroke editing, deep-copied undo/redo history,
 * and persistence via {@link StorageManager}.
 */
public class InkManager {
    public static final String TOOL_PEN = "PEN";
    public static final String TOOL_ERASER = "ERASER";
    public static final String DEFAULT_INK_COLOR = "#111111";
    public static final double DEFAULT_CANVAS_WIDTH = 1600.0;
    public static final double DEFAULT_CANVAS_HEIGHT = 1200.0;

    private final StorageManager storageManager;
    private final Deque<List<InkStroke>> undoStack = new ArrayDeque<>();
    private final Deque<List<InkStroke>> redoStack = new ArrayDeque<>();

    private InkDocument activeDocument;

    public InkManager(StorageManager storageManager) {
        this.storageManager = Objects.requireNonNull(storageManager, "storageManager must not be null");
        this.activeDocument = createEmptyDocument(UUID.randomUUID().toString(), DEFAULT_CANVAS_WIDTH, DEFAULT_CANVAS_HEIGHT);
    }

    /**
     * Loads an existing {@link InkDocument} by ID if present in storage, or creates a new one.
     * Clears undo and redo history for the newly active document.
     */
    public InkDocument loadOrCreate(String documentId) {
        return loadOrCreate(documentId, DEFAULT_CANVAS_WIDTH, DEFAULT_CANVAS_HEIGHT);
    }

    /**
     * Loads an existing {@link InkDocument} by ID if present in storage, or creates a new one
     * with the specified dimensions. Clears undo and redo history.
     */
    public InkDocument loadOrCreate(String documentId, double width, double height) {
        String resolvedId = (documentId == null || documentId.isBlank())
                ? UUID.randomUUID().toString()
                : documentId;
        double resolvedWidth = width > 0 ? width : DEFAULT_CANVAS_WIDTH;
        double resolvedHeight = height > 0 ? height : DEFAULT_CANVAS_HEIGHT;

        Optional<InkDocument> loaded = storageManager.loadInkDocument(resolvedId);
        if (loaded.isPresent()) {
            InkDocument doc = loaded.get();
            if (doc.getId() == null || doc.getId().isBlank()) {
                doc.setId(resolvedId);
            }
            if (doc.getWidth() <= 0) {
                doc.setWidth(resolvedWidth);
            }
            if (doc.getHeight() <= 0) {
                doc.setHeight(resolvedHeight);
            }
            doc.setStrokes(deepCopyStrokes(doc.getStrokes()));
            this.activeDocument = doc;
        } else {
            this.activeDocument = createEmptyDocument(resolvedId, resolvedWidth, resolvedHeight);
        }

        undoStack.clear();
        redoStack.clear();
        return activeDocument;
    }

    /**
     * Adds a deep copy of the given stroke to the active document and records undo history.
     */
    public void addStroke(InkStroke stroke) {
        if (stroke == null || stroke.getPoints() == null || stroke.getPoints().isEmpty()) {
            return;
        }
        pushUndoSnapshot();
        redoStack.clear();
        activeDocument.getStrokes().add(deepCopyStroke(stroke));
    }

    /**
     * Erases all strokes whose geometry passes within {@code radius} pixels of ({@code x}, {@code y}).
     *
     * @return {@code true} if at least one stroke was removed
     */
    public boolean eraseNear(double x, double y, double radius) {
        List<InkStroke> strokes = activeDocument.getStrokes();
        if (strokes.isEmpty()) {
            return false;
        }

        double effectiveRadius = Math.max(0.0, radius);
        List<InkStroke> remaining = new ArrayList<>(strokes.size());
        boolean removedAny = false;

        for (InkStroke stroke : strokes) {
            if (isStrokeNear(stroke, x, y, effectiveRadius)) {
                removedAny = true;
            } else {
                remaining.add(stroke);
            }
        }

        if (!removedAny) {
            return false;
        }

        pushUndoSnapshot();
        redoStack.clear();
        activeDocument.setStrokes(remaining);
        return true;
    }

    /**
     * Reverts the most recent stroke addition, erase, or clear operation.
     *
     * @return {@code true} if an undo state was restored
     */
    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        redoStack.push(deepCopyStrokes(activeDocument.getStrokes()));
        activeDocument.setStrokes(undoStack.pop());
        return true;
    }

    /**
     * Re-applies the most recently undone operation.
     *
     * @return {@code true} if a redo state was restored
     */
    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        undoStack.push(deepCopyStrokes(activeDocument.getStrokes()));
        activeDocument.setStrokes(redoStack.pop());
        return true;
    }

    /**
     * Removes all strokes from the active document, recording an undo snapshot if non-empty.
     */
    public void clear() {
        if (activeDocument.getStrokes().isEmpty()) {
            return;
        }
        pushUndoSnapshot();
        redoStack.clear();
        activeDocument.setStrokes(new ArrayList<>());
    }

    /**
     * Persists the active {@link InkDocument} via {@link StorageManager}.
     */
    public void save() {
        if (activeDocument.getId() == null || activeDocument.getId().isBlank()) {
            activeDocument.setId(UUID.randomUUID().toString());
        }
        storageManager.saveInkDocument(activeDocument);
    }

    /**
     * Returns an unmodifiable list containing deep copies of the active document's strokes.
     */
    public List<InkStroke> getStrokes() {
        return Collections.unmodifiableList(deepCopyStrokes(activeDocument.getStrokes()));
    }

    public InkDocument getActiveDocument() {
        return activeDocument;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    private InkDocument createEmptyDocument(String id, double width, double height) {
        return new InkDocument(id, width, height, new ArrayList<>());
    }

    private void pushUndoSnapshot() {
        undoStack.push(deepCopyStrokes(activeDocument.getStrokes()));
    }

    private List<InkStroke> deepCopyStrokes(List<InkStroke> strokes) {
        if (strokes == null || strokes.isEmpty()) {
            return new ArrayList<>();
        }
        List<InkStroke> copy = new ArrayList<>(strokes.size());
        for (InkStroke stroke : strokes) {
            if (stroke != null) {
                copy.add(deepCopyStroke(stroke));
            }
        }
        return copy;
    }

    private InkStroke deepCopyStroke(InkStroke stroke) {
        List<InkPoint> sourcePoints = stroke.getPoints();
        List<InkPoint> copiedPoints = new ArrayList<>(sourcePoints != null ? sourcePoints.size() : 0);
        if (sourcePoints != null) {
            for (InkPoint point : sourcePoints) {
                if (point != null) {
                    copiedPoints.add(deepCopyPoint(point));
                }
            }
        }

        String normalizedTool = normalizeToolType(stroke.getToolType());
        // Keep ink colors independent of the active UI theme; only fall back to neutral ink if missing.
        String colorHex = (stroke.getColorHex() == null || stroke.getColorHex().isBlank())
                ? DEFAULT_INK_COLOR
                : stroke.getColorHex();
        double width = stroke.getStrokeWidth() > 0 ? stroke.getStrokeWidth() : 1.0;

        return new InkStroke(normalizedTool, colorHex, width, copiedPoints);
    }

    private InkPoint deepCopyPoint(InkPoint point) {
        return new InkPoint(point.getX(), point.getY(), point.getPressure());
    }

    public static String normalizeToolType(String toolType) {
        if (TOOL_ERASER.equalsIgnoreCase(toolType)) {
            return TOOL_ERASER;
        }
        return TOOL_PEN;
    }

    private boolean isStrokeNear(InkStroke stroke, double x, double y, double radius) {
        List<InkPoint> points = stroke.getPoints();
        if (points == null || points.isEmpty()) {
            return false;
        }
        double radiusSq = radius * radius;
        if (points.size() == 1) {
            InkPoint p = points.get(0);
            return distanceSquared(x, y, p.getX(), p.getY()) <= radiusSq;
        }
        for (int i = 0; i < points.size() - 1; i++) {
            InkPoint a = points.get(i);
            InkPoint b = points.get(i + 1);
            if (distanceToSegmentSquared(x, y, a.getX(), a.getY(), b.getX(), b.getY()) <= radiusSq) {
                return true;
            }
        }
        return false;
    }

    private static double distanceSquared(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static double distanceToSegmentSquared(
            double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSq = dx * dx + dy * dy;
        if (lengthSq == 0.0) {
            return distanceSquared(px, py, x1, y1);
        }
        double t = ((px - x1) * dx + (py - y1) * dy) / lengthSq;
        t = Math.max(0.0, Math.min(1.0, t));
        double projX = x1 + t * dx;
        double projY = y1 + t * dy;
        return distanceSquared(px, py, projX, projY);
    }
}
