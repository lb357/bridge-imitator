package ru.rut_miit.pd.model;

import java.time.Instant;

public class TrendValue {
    private final Instant time;
    private final double value;

    public TrendValue(Instant time, double value) {
        this.time = time;
        this.value = value;
    }

    public Instant getTime() {
        return time;
    }

    public double getValue() {
        return value;
    }
}
