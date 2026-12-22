package com.textforge.ui.graph;

import com.textforge.controller.GraphController;
import com.textforge.model.Note;
import com.textforge.persistence.StorageManager;
import com.textforge.service.GraphService.GraphData;
import com.textforge.service.GraphService.GraphEdge;
import com.textforge.service.GraphService.GraphNode;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Provides the interactive Knowledge Graph pane (center Graph tab) and Backlinks panel (right side).
 * Uses only approved semantic TextForge CSS classes with no hardcoded colors.
 */
public class GraphView {

    private static final double NODE_RADIUS = 22.0;
    private static final double NODE_DIAMETER = NODE_RADIUS * 2.0;
    private static final double DEFAULT_WIDTH = 640.0;
    private static final double DEFAULT_HEIGHT = 480.0;

    private final GraphController controller;
    private final Pane graphPane;
    private final Label edgeThemeProbe;
    private final Label emptyGraphLabel;
    private final VBox backlinksContainer;
    private final ListView<Note> backlinksListView;

    private Note activeNote;
    private List<Note> cachedNotes = List.of();

    /**
     * Creates a GraphView backed by a default {@link GraphController}.
     */
    public GraphView() {
        this(new GraphController());
    }

    /**
     * Creates a GraphView wired to the provided {@link StorageManager}.
     *
     * @param storageManager persistence gateway for live note loading and rename link persistence
     */
    public GraphView(StorageManager storageManager) {
        this(new GraphController(storageManager));
    }

    /**
     * Creates a GraphView backed by the provided {@link GraphController}.
     *
     * @param controller controller handling graph state, hit-testing, and callbacks
     */
    public GraphView(GraphController controller) {
        this.controller = Objects.requireNonNull(controller, "controller must not be null");
        this.controller.setNodeRadius(NODE_RADIUS);

        this.graphPane = new Pane();
        this.graphPane.getStyleClass().addAll("tf-surface", "tf-border");
        this.graphPane.setMinSize(240.0, 200.0);

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(this.graphPane.widthProperty());
        clip.heightProperty().bind(this.graphPane.heightProperty());
        this.graphPane.setClip(clip);

        // Hidden themed label used to bind Line stroke color to the active theme's .tf-text-secondary color.
        this.edgeThemeProbe = new Label();
        this.edgeThemeProbe.getStyleClass().add("tf-text-secondary");
        this.edgeThemeProbe.setManaged(false);
        this.edgeThemeProbe.setOpacity(0.0);
        this.edgeThemeProbe.setMouseTransparent(true);

        this.emptyGraphLabel = new Label("No notes to visualize");
        this.emptyGraphLabel.getStyleClass().add("tf-text-secondary");
        this.emptyGraphLabel.layoutXProperty().bind(
                Bindings.createDoubleBinding(
                        () -> Math.max(0.0, (graphPane.getWidth() - emptyGraphLabel.getWidth()) / 2.0),
                        graphPane.widthProperty(),
                        emptyGraphLabel.widthProperty()
                )
        );
        this.emptyGraphLabel.layoutYProperty().bind(
                Bindings.createDoubleBinding(
                        () -> Math.max(0.0, (graphPane.getHeight() - emptyGraphLabel.getHeight()) / 2.0),
                        graphPane.heightProperty(),
                        emptyGraphLabel.heightProperty()
                )
        );

        this.graphPane.setOnMouseClicked(event -> controller.handleCanvasClick(event.getX(), event.getY()));
        this.graphPane.widthProperty().addListener((obs, oldVal, newVal) -> renderGraph());
        this.graphPane.heightProperty().addListener((obs, oldVal, newVal) -> renderGraph());

        this.backlinksListView = createBacklinksListView();
        this.backlinksContainer = createBacklinksContainer(this.backlinksListView);

        this.controller.setOnGraphUpdated(this::refresh);
    }

    /**
     * Returns the interactive graph {@link Node} for {@code MainShellController.setGraphView(Node)}.
     *
     * @return graph view node
     */
    public Node getGraphView() {
        return graphPane;
    }

    /**
     * Returns the backlinks panel {@link Node} for {@code MainShellController.setBacklinksView(Node)}.
     *
     * @return backlinks panel node
     */
    public Node getBacklinksView() {
        return backlinksContainer;
    }

    /**
     * Returns the underlying {@link ListView} displaying incoming backlinks to the active note.
     *
     * @return backlinks ListView
     */
    public ListView<Note> getBacklinksListView() {
        return backlinksListView;
    }

    /**
     * Returns the {@link GraphController} backing this view.
     *
     * @return graph controller
     */
    public GraphController getController() {
        return controller;
    }

    /**
     * Registers a callback invoked with the target noteId when a graph node or backlink is clicked.
     *
     * @param onNodeClicked callback receiving the selected noteId
     */
    public void setOnNodeClicked(Consumer<String> onNodeClicked) {
        controller.setOnNodeClicked(onNodeClicked);
    }

    /**
     * Refreshes both the Knowledge Graph and the Backlinks panel from the live notes
     * on the JavaFX Application Thread.
     *
     * @param activeNote currently selected note (may be null)
     * @param allNotes   all live notes in the workspace
     */
    public void refresh(Note activeNote, List<Note> allNotes) {
        List<Note> snapshot = (allNotes == null) ? List.of() : List.copyOf(allNotes);
        runOnFxThread(() -> applyRefresh(activeNote, snapshot));
    }

    private void applyRefresh(Note activeNote, List<Note> allNotes) {
        this.activeNote = activeNote;
        this.cachedNotes = allNotes;

        renderGraph();

        List<Note> backlinks = controller.getBacklinks(this.activeNote, this.cachedNotes);
        backlinksListView.setItems(FXCollections.observableArrayList(backlinks));
    }

    private VBox createBacklinksContainer(ListView<Note> listView) {
        Label heading = new Label("Backlinks");
        heading.getStyleClass().add("tf-text-secondary");

        VBox.setVgrow(listView, Priority.ALWAYS);

        VBox container = new VBox(8, heading, listView);
        container.setPadding(new Insets(10));
        container.setPrefWidth(240.0);
        container.getStyleClass().addAll("tf-sidebar", "tf-border");
        return container;
    }

    private ListView<Note> createBacklinksListView() {
        ListView<Note> listView = new ListView<>();
        listView.getStyleClass().addAll("tf-surface", "tf-border");

        Label placeholder = new Label("No incoming backlinks");
        placeholder.getStyleClass().add("tf-text-secondary");
        listView.setPlaceholder(placeholder);

        listView.setCellFactory(view -> {
            ListCell<Note> cell = new ListCell<>() {
                @Override
                protected void updateItem(Note item, boolean empty) {
                    super.updateItem(item, empty);
                    getStyleClass().removeAll("tf-text-primary", "tf-text-secondary");
                    if (empty || item == null) {
                        setText(null);
                        setCursor(Cursor.DEFAULT);
                    } else {
                        String title = (item.getTitle() == null || item.getTitle().isBlank())
                                ? "Untitled Note"
                                : item.getTitle().trim();
                        setText(title);
                        getStyleClass().add("tf-text-primary");
                        setCursor(Cursor.HAND);
                    }
                }
            };

            cell.setOnMouseClicked(event -> {
                Note item = cell.getItem();
                if (!cell.isEmpty() && item != null && item.getId() != null) {
                    controller.handleNodeClick(item.getId());
                }
            });

            return cell;
        });

        return listView;
    }

    private void renderGraph() {
        double width = graphPane.getWidth() > 0 ? graphPane.getWidth() : DEFAULT_WIDTH;
        double height = graphPane.getHeight() > 0 ? graphPane.getHeight() : DEFAULT_HEIGHT;
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        double radius = Math.max(48.0, Math.min(centerX, centerY) - 68.0);

        GraphData graphData = controller.refresh(cachedNotes, centerX, centerY, radius);
        graphPane.getChildren().clear();
        graphPane.getChildren().add(edgeThemeProbe);

        if (graphData.nodes().isEmpty()) {
            graphPane.getChildren().add(emptyGraphLabel);
            return;
        }

        Map<String, GraphNode> nodeMap = new HashMap<>();
        for (GraphNode node : graphData.nodes()) {
            nodeMap.put(node.noteId(), node);
        }

        for (GraphEdge edge : graphData.edges()) {
            GraphNode from = nodeMap.get(edge.fromNoteId());
            GraphNode to = nodeMap.get(edge.toNoteId());
            if (from == null || to == null) {
                continue;
            }

            Line line = new Line(from.x(), from.y(), to.x(), to.y());
            line.strokeProperty().bind(edgeThemeProbe.textFillProperty());
            line.setStrokeWidth(1.5);
            line.setOpacity(0.75);
            line.setMouseTransparent(true);
            graphPane.getChildren().add(line);
        }

        String activeId = (activeNote != null) ? activeNote.getId() : null;
        for (GraphNode node : graphData.nodes()) {
            boolean isActive = activeId != null && activeId.equals(node.noteId());
            addNodeVisual(node, isActive);
        }
    }

    private void addNodeVisual(GraphNode node, boolean isActive) {
        String initial = node.title().isEmpty()
                ? "?"
                : node.title().substring(0, 1).toUpperCase();

        Button circleButton = new Button(initial);
        circleButton.setShape(new Circle(NODE_RADIUS));
        circleButton.setMinSize(NODE_DIAMETER, NODE_DIAMETER);
        circleButton.setPrefSize(NODE_DIAMETER, NODE_DIAMETER);
        circleButton.setMaxSize(NODE_DIAMETER, NODE_DIAMETER);
        circleButton.setLayoutX(node.x() - NODE_RADIUS);
        circleButton.setLayoutY(node.y() - NODE_RADIUS);
        circleButton.setCursor(Cursor.HAND);
        circleButton.getStyleClass().add("tf-button");
        if (isActive) {
            circleButton.getStyleClass().add("tf-accent");
        }
        circleButton.setTooltip(new Tooltip(node.title()));

        Label titleLabel = new Label(node.title());
        titleLabel.getStyleClass().add("tf-text-primary");
        titleLabel.setCursor(Cursor.HAND);
        titleLabel.layoutXProperty().bind(
                Bindings.createDoubleBinding(
                        () -> node.x() - (titleLabel.getWidth() / 2.0),
                        titleLabel.widthProperty()
                )
        );
        titleLabel.setLayoutY(node.y() + NODE_RADIUS + 4.0);

        circleButton.setOnAction(event -> controller.handleNodeClick(node.noteId()));
        titleLabel.setOnMouseClicked(event -> {
            event.consume();
            controller.handleNodeClick(node.noteId());
        });

        graphPane.getChildren().addAll(circleButton, titleLabel);
    }

    private void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            try {
                Platform.runLater(action);
            } catch (IllegalStateException toolkitNotInitialized) {
                action.run();
            }
        }
    }
}