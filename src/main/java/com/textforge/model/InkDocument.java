package com.textforge.model;

import java.util.ArrayList;
import java.util.List;

public class InkDocument {
    private String id;
    private double width;
    private double height;
    private List<InkStroke> strokes;

    public InkDocument() {
        this.strokes = new ArrayList<>();
    }

    public InkDocument(String id, double width, double height, List<InkStroke> strokes) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.strokes = strokes != null ? strokes : new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public double getWidth() {
        return width;
    }

    public void setWidth(double width) {
        this.width = width;
    }

    public double getHeight() {
        return height;
    }

    public void setHeight(double height) {
        this.height = height;
    }

    public List<InkStroke> getStrokes() {
        return strokes;
    }

    public void setStrokes(List<InkStroke> strokes) {
        this.strokes = strokes != null ? strokes : new ArrayList<>();
    }
}
