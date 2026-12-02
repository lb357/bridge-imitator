package ru.rut_miit.pd.model.sensor;

import java.time.Instant;

public class SensorValue {
    private final Instant time;
    private final Sensor sensor;
    private final double value;
    private final boolean processed;

    public SensorValue(Instant time, Sensor sensor, double value, boolean processed) {
        this.time = time;
        this.sensor = sensor;
        this.value = value;
        this.processed = processed;
    }

    public Instant getTime() {
        return time;
    }

    public Sensor getSensor() {
        return sensor;
    }

    public double getValue() {
        return value;
    }

    public boolean isProcessed() {
        return processed;
    }
}
