package ru.rut_miit.pd.model.sensor.system;

import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.sensor.Sensor;

import java.util.List;

public class SensorSystem {
    private final int id;
    private final String label;
    private final SensorSystemType sensorSystemType;
    private final List<Sensor> sensors;
    private final List<Constant<?>> constants;
    private final Double standardValue;

    public SensorSystem(int id, String label, SensorSystemType sensorSystemType, List<Sensor> sensors, List<Constant<?>> constants, Double standardValue) {
        this.id = id;
        this.label = label;
        this.sensorSystemType = sensorSystemType;
        this.sensors = sensors;
        this.constants = constants;
        this.standardValue = standardValue;
    }

    public int getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public SensorSystemType getSensorSystemType() {
        return sensorSystemType;
    }

    public List<Sensor> getSensors() {
        return sensors;
    }

    public List<Constant<?>> getConstants() {
        return constants;
    }

    public Double getStandardValue() {
        return standardValue;
    }
}
