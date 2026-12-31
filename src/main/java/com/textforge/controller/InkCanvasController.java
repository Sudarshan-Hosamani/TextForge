package com.textforge.controller;

import com.textforge.model.InkDocument;
import com.textforge.model.InkPoint;
import com.textforge.model.InkStroke;
import com.textforge.service.InkManager;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Connects JavaFX {@link Canvas} pointer events to {@link InkManager} and handles
 * smooth stroke rendering with rounded caps/joins and preserved point pressure.
 */
public class InkCanvasController {
    private static final double MIN_STROKE_WIDTH = 1.0;
    private static final double MAX_STROKE_WIDTH = 20.0;
    private static final double DEFAULT_MOUSE_PRESSURE = 1.0;

    private final InkManager inkManager;
    private final Canvas canvas;
    private final List<InkPoint> activeStrokePoints = new ArrayList<>();

    private String activeTool = InkManager.TOOL_PEN;
    private Color strokeColor = Color.web(InkManager.DEFAULT_INK_COLOR);
    private double strokeWidth = 3.0;

    private boolean drawing = false;
    private boolean erasing = false;
    private double lastEraseX;
    private double lastEraseY;

    private Runnable onDocumentChanged;

    public InkCanvasController(InkManager inkManager, Canvas canvas) {
        this.inkManager = Objects.requireNonNull(inkManager, "inkManager must not be null");
        this.canvas = Objects.requireNonNull(canvas, "canvas must not be null");
        attachCanvasHandlers();
        redraw();
    }

    private void attachCanvasHandlers() {
        canvas.setOnMousePressed(this::handleMousePressed);
        canvas.setOnMouseDragged(this::handleMouseDragged);
        canvas.setOnMouseReleased(this::handleMouseReleased);
    }

    private void handleMousePressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        double x = clampToCanvasX(event.getX());
        double y = clampToCanvasY(event.getY());

        if (InkManager.TOOL_ERASER.equals(activeTool)) {
            erasing = true;
            lastEraseX = x;
            lastEraseY = y;
            if (inkManager.eraseNear(x, y, getEraserRadius())) {
                redraw();
                notifyDocumentChanged();
            }
            return;
        }

        drawing = true;
        activeStrokePoints.clear();
        activeStrokePoints.add(new InkPoint(x, y, DEFAULT_MOUSE_PRESSURE));
        redraw();
    }

    private void handleMouseDragged(MouseEvent event) {
        if (!event.isPrimaryButtonDown()) {
            return;
        }
        double x = clampToCanvasX(event.getX());
        double y = clampToCanvasY(event.getY());

        if (erasing && InkManager.TOOL_ERASER.equals(activeTool)) {
            eraseAlongDrag(lastEraseX, lastEraseY, x, y);
            lastEraseX = x;
            lastEraseY = y;
            return;
        }

        if (drawing && InkManager.TOOL_PEN.equals(activeTool)) {
            InkPoint last = activeStrokePoints.isEmpty()
                    ? null
                    : activeStrokePoints.get(activeStrokePoints.size() - 1);
            if (last == null || Math.hypot(x - last.getX(), y - last.getY()) >= 0.5) {
                activeStrokePoints.add(new InkPoint(x, y, DEFAULT_MOUSE_PRESSURE));
                redraw();
            }
        }
    }

    private void handleMouseReleased(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }

        if (erasing) {
            erasing = false;
            inkManager.save();
            return;
        }

        if (!drawing) {
            return;
        }
        drawing = false;

        double x = clampToCanvasX(event.getX());
        double y = clampToCanvasY(event.getY());
        if (activeStrokePoints.isEmpty()) {
            activeStrokePoints.add(new InkPoint(x, y, DEFAULT_MOUSE_PRESSURE));
        } else {
            InkPoint last = activeStrokePoints.get(activeStrokePoints.size() - 1);
            if (Math.hypot(x - last.getX(), y - last.getY()) >= 0.5) {
                activeStrokePoints.add(new InkPoint(x, y, DEFAULT_MOUSE_PRESSURE));
            }
        }

        InkStroke completedStroke = new InkStroke(
                InkManager.TOOL_PEN,
                toHex(strokeColor),
                strokeWidth,
                new ArrayList<>(activeStrokePoints)
        );
        activeStrokePoints.clear();

        inkManager.addStroke(completedStroke);
        inkManager.save();
        redraw();
        notifyDocumentChanged();
    }

    private void eraseAlongDrag(double x1, double y1, double x2, double y2) {
        double radius = getEraserRadius();
        double distance = Math.hypot(x2 - x1, y2 - y1);
        double step = Math.max(2.0, radius * 0.5);
        int steps = Math.max(1, (int) Math.ceil(distance / step));

        boolean changed = false;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double sx = x1 + (x2 - x1) * t;
            double sy = y1 + (y2 - y1) * t;
            if (inkManager.eraseNear(sx, sy, radius)) {
                changed = true;
            }
        }
        if (changed) {
            redraw();
            notifyDocumentChanged();
        }
    }

    /**
     * Redraws the clean white drawing-paper background, all persisted strokes, and any active preview stroke.
     */
    public void redraw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double width = canvas.getWidth();
        double height = canvas.getHeight();

        // Drawing paper remains clean white regardless of the application UI theme.
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, width, height);

        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);

        for (InkStroke stroke : inkManager.getStrokes()) {
            renderStroke(gc, stroke);
        }

        if (drawing && !activeStrokePoints.isEmpty()) {
            InkStroke preview = new InkStroke(
                    InkManager.TOOL_PEN,
                    toHex(strokeColor),
                    strokeWidth,
                    activeStrokePoints
            );
            renderStroke(gc, preview);
        }
    }

    private void renderStroke(GraphicsContext gc, InkStroke stroke) {
        if (stroke == null || stroke.getPoints() == null || stroke.getPoints().isEmpty()) {
            return;
        }

        Color color = InkManager.TOOL_ERASER.equalsIgnoreCase(stroke.getToolType())
                ? Color.WHITE
                : parseColor(stroke.getColorHex());
        double baseWidth = stroke.getStrokeWidth() > 0 ? stroke.getStrokeWidth() : 1.0;
        List<InkPoint> points = stroke.getPoints();

        gc.setStroke(color);
        gc.setFill(color);
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);

        if (points.size() == 1) {
            InkPoint p = points.get(0);
            double diameter = effectiveWidth(baseWidth, p.getPressure());
            gc.fillOval(p.getX() - diameter * 0.5, p.getY() - diameter * 0.5, diameter, diameter);
            return;
        }

        if (hasUniformPressure(points)) {
            gc.setLineWidth(effectiveWidth(baseWidth, points.get(0).getPressure()));
            gc.beginPath();
            InkPoint first = points.get(0);
            gc.moveTo(first.getX(), first.getY());
            for (int i = 1; i < points.size() - 1; i++) {
                InkPoint current = points.get(i);
                InkPoint next = points.get(i + 1);
                double midX = (current.getX() + next.getX()) * 0.5;
                double midY = (current.getY() + next.getY()) * 0.5;
                gc.quadraticCurveTo(current.getX(), current.getY(), midX, midY);
            }
            InkPoint last = points.get(points.size() - 1);
            gc.lineTo(last.getX(), last.getY());
            gc.stroke();
            return;
        }

        // Variable-pressure rendering: smooth midpoint curve segments with per-segment width.
        InkPoint first = points.get(0);
        double prevX = first.getX();
        double prevY = first.getY();
        for (int i = 1; i < points.size() - 1; i++) {
            InkPoint current = points.get(i);
            InkPoint next = points.get(i + 1);
            double midX = (current.getX() + next.getX()) * 0.5;
            double midY = (current.getY() + next.getY()) * 0.5;
            gc.setLineWidth(effectiveWidth(baseWidth, current.getPressure()));
            gc.beginPath();
            gc.moveTo(prevX, prevY);
            gc.quadraticCurveTo(current.getX(), current.getY(), midX, midY);
            gc.stroke();
            prevX = midX;
            prevY = midY;
        }
        InkPoint last = points.get(points.size() - 1);
        gc.setLineWidth(effectiveWidth(baseWidth, last.getPressure()));
        gc.beginPath();
        gc.moveTo(prevX, prevY);
        gc.lineTo(last.getX(), last.getY());
        gc.stroke();
    }

    private boolean hasUniformPressure(List<InkPoint> points) {
        double firstFactor = pressureFactor(points.get(0).getPressure());
        for (int i = 1; i < points.size(); i++) {
            if (Math.abs(pressureFactor(points.get(i).getPressure()) - firstFactor) > 0.01) {
                return false;
            }
        }
        return true;
    }

    private double effectiveWidth(double baseWidth, double pressure) {
        return Math.max(0.5, baseWidth * pressureFactor(pressure));
    }

    private double pressureFactor(double pressure) {
        if (pressure <= 0.0) {
            return 1.0;
        }
        return Math.max(0.2, Math.min(1.5, pressure));
    }

    private double getEraserRadius() {
        return Math.max(6.0, strokeWidth);
    }

    private double clampToCanvasX(double x) {
        return Math.max(0.0, Math.min(canvas.getWidth(), x));
    }

    private double clampToCanvasY(double y) {
        return Math.max(0.0, Math.min(canvas.getHeight(), y));
    }

    public void setTool(String toolType) {
        this.activeTool = InkManager.normalizeToolType(toolType);
    }

    public String getTool() {
        return activeTool;
    }

    public void setPenMode() {
        setTool(InkManager.TOOL_PEN);
    }

    public void setEraserMode() {
        setTool(InkManager.TOOL_ERASER);
    }

    public void setStrokeColor(Color color) {
        if (color != null) {
            this.strokeColor = color;
        }
    }

    public Color getStrokeColor() {
        return strokeColor;
    }

    public void setStrokeColorHex(String colorHex) {
        this.strokeColor = parseColor(colorHex);
    }

    public void setStrokeWidth(double width) {
        this.strokeWidth = Math.max(MIN_STROKE_WIDTH, Math.min(MAX_STROKE_WIDTH, width));
    }

    public double getStrokeWidth() {
        return strokeWidth;
    }

    public void undo() {
        if (inkManager.undo()) {
            redraw();
            notifyDocumentChanged();
        }
    }

    public void redo() {
        if (inkManager.redo()) {
            redraw();
            notifyDocumentChanged();
        }
    }

    public void clear() {
        inkManager.clear();
        redraw();
        notifyDocumentChanged();
    }

    public void save() {
        inkManager.save();
    }

    public void loadOrCreateDocument(String documentId) {
        InkDocument document = inkManager.loadOrCreate(documentId, canvas.getWidth(), canvas.getHeight());
        if (document.getWidth() > 0) {
            canvas.setWidth(document.getWidth());
        }
        if (document.getHeight() > 0) {
            canvas.setHeight(document.getHeight());
        }
        activeStrokePoints.clear();
        drawing = false;
        erasing = false;
        redraw();
        notifyDocumentChanged();
    }

    public void setOnDocumentChanged(Runnable onDocumentChanged) {
        this.onDocumentChanged = onDocumentChanged;
    }

    public InkManager getInkManager() {
        return inkManager;
    }

    public Canvas getCanvas() {
        return canvas;
    }

    private void notifyDocumentChanged() {
        if (onDocumentChanged != null) {
            onDocumentChanged.run();
        }
    }

    private static Color parseColor(String colorHex) {
        if (colorHex == null || colorHex.isBlank()) {
            return Color.web(InkManager.DEFAULT_INK_COLOR);
        }
        try {
            return Color.web(colorHex.trim());
        } catch (IllegalArgumentException ex) {
            return Color.web(InkManager.DEFAULT_INK_COLOR);
        }
    }

    public static String toHex(Color color) {
        if (color == null) {
            return InkManager.DEFAULT_INK_COLOR;
        }
        int r = (int) Math.round(color.getRed() * 255.0);
        int g = (int) Math.round(color.getGreen() * 255.0);
        int b = (int) Math.round(color.getBlue() * 255.0);
        if (color.getOpacity() < 1.0) {
            int a = (int) Math.round(color.getOpacity() * 255.0);
            return String.format("#%02X%02X%02X%02X", r, g, b, a);
        }
        return String.format("#%02X%02X%02X", r, g, b);
    }
}
