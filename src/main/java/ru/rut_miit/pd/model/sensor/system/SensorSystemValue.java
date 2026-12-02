package ru.rut_miit.pd.model.sensor.system;

import ru.rut_miit.pd.model.sensor.Sensor;

import java.time.Instant;

public class SensorSystemValue {
    private final Instant time;
    private final SensorSystem sensorSystem;
    private final double value;

    public SensorSystemValue(Instant time, SensorSystem sensorSystem, double value) {
        this.time = time;
        this.sensorSystem = sensorSystem;
        this.value = value;
    }

    public Instant getTime() {
        return time;
    }

    public SensorSystem getSensorSystem() {
        return sensorSystem;
    }

    public double getValue() {
        return value;
    }
}
