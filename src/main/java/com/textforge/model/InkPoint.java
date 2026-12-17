package com.textforge.model;

public class InkPoint {
    private double x;
    private double y;
    private double pressure;

    public InkPoint() {
    }

    public InkPoint(double x, double y, double pressure) {
        this.x = x;
        this.y = y;
        this.pressure = pressure;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getPressure() {
        return pressure;
    }

    public void setPressure(double pressure) {
        this.pressure = pressure;
    }
}
