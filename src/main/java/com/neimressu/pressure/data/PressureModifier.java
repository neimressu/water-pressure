package com.neimressu.pressure.data;

public class PressureModifier {
    private final double add;
    private final double multiply;

    public PressureModifier(double add, double multiply) {
        this.add = add;
        this.multiply = multiply;
    }

    public double getAdd() {
        return add;
    }

    public double getMultiply() {
        return multiply;
    }
    public double apply(double baseValue) {
        return (baseValue + this.add) * this.multiply;
    }
}