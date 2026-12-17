package com.textforge.ui.ink;

import com.textforge.controller.InkCanvasController;
import com.textforge.persistence.StorageManager;
import com.textforge.service.InkManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

import java.util.Objects;

/**
 * JavaFX view for Module M3 (Digital Ink & Handwriting Engine), providing a drawing
 * toolbar and a scrollable white-paper canvas backed by {@link InkCanvasController}.
 */
public class InkCanvasView {
    private final InkManager inkManager;
    private final InkCanvasController controller;
    private final BorderPane root;

    private ToggleButton penButton;
    private ToggleButton eraserButton;
    private Button undoButton;
    private Button redoButton;

    public InkCanvasView(StorageManager storageManager) {
        this(new InkManager(Objects.requireNonNull(storageManager, "storageManager must not be null")));
    }

    public InkCanvasView(InkManager inkManager) {
        this.inkManager = Objects.requireNonNull(inkManager, "inkManager must not be null");

        Canvas canvas = new Canvas(InkManager.DEFAULT_CANVAS_WIDTH, InkManager.DEFAULT_CANVAS_HEIGHT);
        this.controller = new InkCanvasController(this.inkManager, canvas);

        this.root = new BorderPane();
        this.root.getStyleClass().add("tf-surface");

        this.root.setTop(buildToolbar());
        this.root.setCenter(buildCanvasArea(canvas));

        this.controller.setOnDocumentChanged(this::updateHistoryButtons);
        updateHistoryButtons();
    }

    private HBox buildToolbar() {
        HBox toolbar = new HBox();
        toolbar.getStyleClass().addAll("tf-toolbar", "tf-surface", "tf-border");

        ToggleGroup toolGroup = new ToggleGroup();

        penButton = new ToggleButton("Pen");
        penButton.setToggleGroup(toolGroup);
        penButton.setSelected(true);
        penButton.getStyleClass().addAll("tf-button", "tf-accent");
        penButton.setOnAction(e -> {
            if (!penButton.isSelected()) {
                penButton.setSelected(true);
            }
            controller.setPenMode();
            updateToolStyles();
        });

        eraserButton = new ToggleButton("Eraser");
        eraserButton.setToggleGroup(toolGroup);
        eraserButton.getStyleClass().add("tf-button");
        eraserButton.setOnAction(e -> {
            if (!eraserButton.isSelected()) {
                eraserButton.setSelected(true);
            }
            controller.setEraserMode();
            updateToolStyles();
        });

        ColorPicker colorPicker = new ColorPicker(Color.web(InkManager.DEFAULT_INK_COLOR));
        colorPicker.getStyleClass().add("tf-button");
        colorPicker.setOnAction(e -> controller.setStrokeColor(colorPicker.getValue()));

        Label thicknessTitle = new Label("Size:");
        thicknessTitle.getStyleClass().add("tf-text-secondary");

        Slider thicknessSlider = new Slider(1.0, 20.0, controller.getStrokeWidth());
        thicknessSlider.setBlockIncrement(1.0);
        thicknessSlider.setMajorTickUnit(5.0);
        thicknessSlider.setMinorTickCount(4);
        thicknessSlider.setPrefWidth(120.0);

        Label thicknessValueLabel = new Label(Math.round(thicknessSlider.getValue()) + " px");
        thicknessValueLabel.getStyleClass().add("tf-text-secondary");
        thicknessValueLabel.setMinWidth(40.0);

        thicknessSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            double width = newVal.doubleValue();
            controller.setStrokeWidth(width);
            thicknessValueLabel.setText(Math.round(width) + " px");
        });

        undoButton = new Button("Undo");
        undoButton.getStyleClass().add("tf-button");
        undoButton.setOnAction(e -> controller.undo());

        redoButton = new Button("Redo");
        redoButton.getStyleClass().add("tf-button");
        redoButton.setOnAction(e -> controller.redo());

        Button clearButton = new Button("Clear");
        clearButton.getStyleClass().add("tf-button");
        clearButton.setOnAction(e -> controller.clear());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button saveButton = new Button("Save Ink");
        saveButton.getStyleClass().addAll("tf-button", "tf-accent");
        saveButton.setOnAction(e -> controller.save());

        toolbar.getChildren().addAll(
                penButton,
                eraserButton,
                colorPicker,
                thicknessTitle,
                thicknessSlider,
                thicknessValueLabel,
                undoButton,
                redoButton,
                clearButton,
                spacer,
                saveButton
        );
        return toolbar;
    }

    private ScrollPane buildCanvasArea(Canvas canvas) {
        StackPane paperPane = new StackPane(canvas);
        paperPane.setBackground(new Background(new BackgroundFill(Color.WHITE, CornerRadii.EMPTY, Insets.EMPTY)));
        paperPane.getStyleClass().add("tf-border");
        paperPane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        StackPane viewportWrapper = new StackPane(paperPane);
        viewportWrapper.getStyleClass().add("tf-surface");
        viewportWrapper.setAlignment(Pos.TOP_LEFT);
        viewportWrapper.setPadding(new Insets(12));

        ScrollPane scrollPane = new ScrollPane(viewportWrapper);
        scrollPane.getStyleClass().add("tf-surface");
        scrollPane.setPannable(false);
        scrollPane.setFitToWidth(false);
        scrollPane.setFitToHeight(false);
        return scrollPane;
    }

    private void updateToolStyles() {
        boolean penActive = InkManager.TOOL_PEN.equals(controller.getTool());
        if (penActive) {
            if (!penButton.getStyleClass().contains("tf-accent")) {
                penButton.getStyleClass().add("tf-accent");
            }
            eraserButton.getStyleClass().remove("tf-accent");
        } else {
            if (!eraserButton.getStyleClass().contains("tf-accent")) {
                eraserButton.getStyleClass().add("tf-accent");
            }
            penButton.getStyleClass().remove("tf-accent");
        }
    }

    private void updateHistoryButtons() {
        if (undoButton != null) {
            undoButton.setDisable(!inkManager.canUndo());
        }
        if (redoButton != null) {
            redoButton.setDisable(!inkManager.canRedo());
        }
    }

    public Node getView() {
        return root;
    }

    public InkCanvasController getController() {
        return controller;
    }

    public InkManager getInkManager() {
        return inkManager;
    }
}
