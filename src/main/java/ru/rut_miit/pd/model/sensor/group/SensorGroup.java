package ru.rut_miit.pd.model.sensor.group;

import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;

import java.util.List;
import java.util.Map;

public class SensorGroup {
    private final int id;
    private final String label;
    private final List<SensorSystem> sensorSystems;
    private final Map<SystemStatus, String> instructions;
    private final double warningValue;

    public SensorGroup(int id, String label, List<SensorSystem> sensorSystems, Map<SystemStatus, String> instructions, double warningValue) {
        this.id = id;
        this.label = label;
        this.sensorSystems = sensorSystems;
        this.instructions = instructions;
        this.warningValue = warningValue;
    }

    public int getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public List<SensorSystem> getSensorSystems() {
        return sensorSystems;
    }

    public Map<SystemStatus, String> getInstructions() {
        return instructions;
    }

    public double getWarningValue() {
        return warningValue;
    }
}
