package ru.rut_miit.pd.model.sensor;

public class Sensor {
    private final int id;
    private final String label;
    private final SensorFunctionType sensorFunctionType;

    public Sensor(int id, String label, SensorFunctionType sensorFunctionType) {
        this.id = id;
        this.label = label;
        this.sensorFunctionType = sensorFunctionType;
    }

    public int getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public SensorFunctionType getSensorFunctionType() {
        return sensorFunctionType;
    }
}
