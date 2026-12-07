package ru.rut_miit.pd.model.sensor.group;

import ru.rut_miit.pd.model.SystemStatus;
import java.time.Instant;

public class SensorGroupValue {
    private final Instant time;
    private final SensorGroup sensorGroup;
    private final double value;
    private final SystemStatus status;

    public SensorGroupValue(Instant time, SensorGroup sensorGroup, double value, SystemStatus status) {
        this.time = time;
        this.sensorGroup = sensorGroup;
        this.value = value;
        this.status = status;
    }

    public Instant getTime() {
        return time;
    }

    public SensorGroup getSensorGroup() {
        return sensorGroup;
    }

    public double getValue() {
        return value;
    }

    public SystemStatus getStatus() {
        return status;
    }
}
