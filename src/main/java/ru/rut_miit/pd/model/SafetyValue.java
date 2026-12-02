package ru.rut_miit.pd.model;

import java.time.Instant;

public class SafetyValue {
    private final Instant time;
    private final double value;
    private final SystemStatus status;

    public SafetyValue(Instant time, double value, SystemStatus status) {
        this.time = time;
        this.value = value;
        this.status = status;
    }

    public Instant getTime() {
        return time;
    }

    public double getValue() {
        return value;
    }

    public SystemStatus getStatus() {
        return status;
    }
}
