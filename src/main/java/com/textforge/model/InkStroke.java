package com.textforge.model;

import java.util.ArrayList;
import java.util.List;

public class InkStroke {
    private String toolType;
    private String colorHex;
    private double strokeWidth;
    private List<InkPoint> points;

    public InkStroke() {
        this.points = new ArrayList<>();
    }

    public InkStroke(String toolType, String colorHex, double strokeWidth, List<InkPoint> points) {
        this.toolType = toolType;
        this.colorHex = colorHex;
        this.strokeWidth = strokeWidth;
        this.points = points != null ? points : new ArrayList<>();
    }

    public String getToolType() {
        return toolType;
    }

    public void setToolType(String toolType) {
        this.toolType = toolType;
    }

    public String getColorHex() {
        return colorHex;
    }

    public void setColorHex(String colorHex) {
        this.colorHex = colorHex;
    }

    public double getStrokeWidth() {
        return strokeWidth;
    }

    public void setStrokeWidth(double strokeWidth) {
        this.strokeWidth = strokeWidth;
    }

    public List<InkPoint> getPoints() {
        return points;
    }

    public void setPoints(List<InkPoint> points) {
        this.points = points != null ? points : new ArrayList<>();
    }
}
