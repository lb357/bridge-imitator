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

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof Sensor) {
            return ((Sensor) obj).id == this.id;
        }
        return false;
    }

    @Override
    public int hashCode() {
        return id;
    }
}
